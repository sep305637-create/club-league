import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { getTodayJalali } from "../utils/jalali";

export const transfersRouter = Router();

// Hidden offers: returns ONLY offers involving the authenticated user's club
transfersRouter.get("/offers", requireAuth, async (req, res) => {
  const clubRes = await query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
  const myClub = clubRes.rows[0];
  if (!myClub) {
    res.json({ offers: [] });
    return;
  }

  const rows = await query(
    `SELECT t.*, p.name_fa AS player_name, p.primary_position, p.ovr,
            fc.name_fa AS from_club_name, tc.name_fa AS to_club_name,
            sp.name_fa AS swap_player_name
     FROM transfer_offers t
     JOIN players p ON p.id = t.player_id
     LEFT JOIN players sp ON sp.id = t.swap_player_id
     LEFT JOIN clubs fc ON fc.id = t.from_club_id
     JOIN clubs tc ON tc.id = t.to_club_id
     WHERE t.from_club_id = $1 OR t.to_club_id = $1
     ORDER BY t.created_at DESC LIMIT 80`,
    [myClub.id]
  );

  res.json({ offers: rows.rows });
});

transfersRouter.post("/offers", requireAuth, async (req, res) => {
  const schema = z.object({
    offerType: z.enum(["buy", "swap", "free_transfer", "loan"]),
    playerId: z.string().uuid(),
    swapPlayerId: z.string().uuid().optional(),
    offeredAmount: z.number().int().min(0).default(0),
    loanDurationDays: z.number().int().min(3).max(28).optional(),
    loanBuyoutAmount: z.number().int().min(0).optional(),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "اطلاعات پیشنهاد انتقال نامعتبر است." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const seasonRes = await client.query<{ id: number; transfer_window: string }>(
      `SELECT id, transfer_window FROM seasons ORDER BY season_number DESC LIMIT 1`
    );
    const season = seasonRes.rows[0];
    if (!season || !["opening", "midseason"].includes(season.transfer_window)) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "پنجره نقل‌وانتقالات در حال حاضر بسته است." });
      return;
    }

    const clubRes = await client.query<{ id: number; name_fa: string }>(
      `SELECT id, name_fa FROM clubs WHERE owner_user_id = $1`,
      [req.user!.id]
    );
    const myClub = clubRes.rows[0];
    if (!myClub) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعالی ندارید." });
      return;
    }

    const squadCntRes = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM players WHERE club_id = $1 AND is_retired = FALSE`,
      [myClub.id]
    );
    if (Number(squadCntRes.rows[0]?.cnt || 0) >= 20 && parsed.data.offerType !== "swap") {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "ظرفیت ترکیب (حداکثر ۲۰ بازیکن) تکمیل شده است." });
      return;
    }

    const buysRes = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM transfer_offers
       WHERE season_id = $1 AND window_code = $2 AND to_club_id = $3 AND status = 'accepted'`,
      [season.id, season.transfer_window, myClub.id]
    );
    if (Number(buysRes.rows[0]?.cnt || 0) >= 6) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "سقف ۶ خرید در این پنجره نقل‌وانتقالات پر شده است." });
      return;
    }

    const playerRes = await client.query<{
      id: string;
      name_fa: string;
      club_id: number | null;
      market_value_min: string;
      market_value_max: string;
      resale_locked_until_window: string | null;
    }>(`SELECT * FROM players WHERE id = $1 FOR UPDATE`, [parsed.data.playerId]);

    const player = playerRes.rows[0];
    if (!player || !player.club_id) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "بازیکن متعلق به باشگاه دیگری یافت نشد (برای بازیکن آزاد از بخش بازیکنان آزاد اقدام کنید)." });
      return;
    }
    if (player.club_id === myClub.id) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "امکان ارسال پیشنهاد برای بازیکن خودتان وجود ندارد." });
      return;
    }
    if (player.resale_locked_until_window === season.transfer_window) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "بازیکن تازه‌خریده‌شده تا پنجره نقل‌وانتقالات بعدی قابل فروش یا انتقال نیست." });
      return;
    }

    if (parsed.data.offerType === "buy") {
      const minV = Number(player.market_value_min);
      const maxV = Number(player.market_value_max);
      if (parsed.data.offeredAmount < minV || parsed.data.offeredAmount > maxV) {
        await client.query("ROLLBACK");
        res.status(400).json({ error: `مبلغ پیشنهادی باید در بازه ارزش واقعی (${minV} تا ${maxV}) باشد.` });
        return;
      }
    }

    // 5% non-refundable commission from buyer upfront
    const feeBuyer =
      parsed.data.offerType === "buy" || parsed.data.offerType === "loan"
        ? Math.round(parsed.data.offeredAmount * 0.05)
        : 0;

    if (feeBuyer > 0) {
      const uRes = await client.query<{ fc_token_balance: string }>(
        `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
        [req.user!.id]
      );
      const bal = Number(uRes.rows[0]?.fc_token_balance || 0);
      if (bal < feeBuyer + parsed.data.offeredAmount) {
        await client.query("ROLLBACK");
        res.status(402).json({ error: "موجودی FC Token برای مبلغ پیشنهاد و کارمزد ۵٪ کافی نیست." });
        return;
      }
      const nextBal = bal - feeBuyer;
      await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
        req.user!.id,
        nextBal,
      ]);
      await client.query(
        `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, description_fa, jalali_date)
         VALUES ($1, $2, $3, 'transfer_fee_5pct', $4, $5)`,
        [req.user!.id, -feeBuyer, nextBal, `کارمزد ۵٪ غیرقابل استرداد انتقال ${player.name_fa}`, getTodayJalali()]
      );
    }

    const inserted = await client.query<{ id: string }>(
      `INSERT INTO transfer_offers (
         season_id, window_code, offer_type, player_id, swap_player_id,
         from_club_id, to_club_id, offered_amount, loan_duration_days, loan_buyout_amount, buyer_fee_paid
       ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11)
       RETURNING id`,
      [
        season.id,
        season.transfer_window,
        parsed.data.offerType,
        player.id,
        parsed.data.swapPlayerId || null,
        player.club_id,
        myClub.id,
        parsed.data.offeredAmount,
        parsed.data.loanDurationDays || null,
        parsed.data.loanBuyoutAmount || null,
        feeBuyer,
      ]
    );

    await client.query("COMMIT");
    res.status(201).json({
      message: "پیشنهاد مخفی شما با موفقیت ثبت شد (در صورت لغو، کارمزد ۵٪ بازگردانده نمی‌شود).",
      offerId: inserted.rows[0].id,
      buyerFeePaid: feeBuyer,
    });
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[TransferOffer] Error:", err);
    res.status(500).json({ error: "خطا در ثبت پیشنهاد انتقال." });
  } finally {
    client.release();
  }
});

transfersRouter.post("/offers/:offerId/respond", requireAuth, async (req, res) => {
  const schema = z.object({ action: z.enum(["accept", "reject", "cancel"]) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "عملیات نامعتبر است." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const clubRes = await client.query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
    const myClub = clubRes.rows[0];
    if (!myClub) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعالی ندارید." });
      return;
    }

    const offerRes = await client.query<{
      id: string;
      season_id: number;
      window_code: string;
      offer_type: "buy" | "swap" | "free_transfer" | "loan";
      player_id: string;
      swap_player_id: string | null;
      from_club_id: number;
      to_club_id: number;
      offered_amount: string;
      loan_duration_days: number | null;
      loan_buyout_amount: string | null;
      status: string;
    }>(`SELECT * FROM transfer_offers WHERE id = $1 FOR UPDATE`, [req.params.offerId]);

    const offer = offerRes.rows[0];
    if (!offer || offer.status !== "pending") {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "پیشنهاد فعال یافت نشد." });
      return;
    }

    if (parsed.data.action === "cancel") {
      if (offer.to_club_id !== myClub.id) {
        await client.query("ROLLBACK");
        res.status(403).json({ error: "فقط ارسال‌کننده می‌تواند پیشنهاد را لغو کند." });
        return;
      }
      await client.query(`UPDATE transfer_offers SET status = 'cancelled', updated_at = NOW() WHERE id = $1`, [
        offer.id,
      ]);
      await client.query("COMMIT");
      // 5% commission intentionally NOT refunded per Section 15
      res.json({ message: "پیشنهاد لغو شد (کارمزد ۵٪ غیرقابل استرداد است)." });
      return;
    }

    if (offer.from_club_id !== myClub.id) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "فقط باشگاه مالک بازیکن می‌تواند پاسخ دهد." });
      return;
    }

    if (parsed.data.action === "reject") {
      await client.query(`UPDATE transfer_offers SET status = 'rejected', updated_at = NOW() WHERE id = $1`, [
        offer.id,
      ]);
      await client.query("COMMIT");
      res.json({ message: "پیشنهاد رد شد." });
      return;
    }

    // Check max 6 sells per window
    const sellsRes = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM transfer_offers
       WHERE season_id = $1 AND window_code = $2 AND from_club_id = $3 AND status = 'accepted'`,
      [offer.season_id, offer.window_code, offer.from_club_id]
    );
    if (Number(sellsRes.rows[0]?.cnt || 0) >= 6) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "سقف ۶ فروش در این پنجره نقل‌وانتقالات تکمیل شده است." });
      return;
    }

    const amount = Number(offer.offered_amount);
    const sellerFee = offer.offer_type === "buy" || offer.offer_type === "loan" ? Math.round(amount * 0.05) : 0;

    const buyerClub = await client.query<{ owner_user_id: string | null }>(
      `SELECT owner_user_id FROM clubs WHERE id = $1`,
      [offer.to_club_id]
    );
    const sellerOwnerId = req.user!.id;
    const buyerOwnerId = buyerClub.rows[0]?.owner_user_id;

    if (amount > 0 && buyerOwnerId) {
      const bUser = await client.query<{ fc_token_balance: string }>(
        `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
        [buyerOwnerId]
      );
      const bBal = Number(bUser.rows[0]?.fc_token_balance || 0);
      if (bBal < amount) {
        await client.query("ROLLBACK");
        res.status(402).json({ error: "موجودی باشگاه خریدار در حال حاضر کافی نیست." });
        return;
      }
      const nextBuyerBal = bBal - amount;
      await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
        buyerOwnerId,
        nextBuyerBal,
      ]);
      await client.query(
        `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
         VALUES ($1, $2, $3, 'transfer_payment', $4, 'پرداخت هزینه انتقال بازیکن', $5)`,
        [buyerOwnerId, -amount, nextBuyerBal, offer.id, getTodayJalali()]
      );

      const sUser = await client.query<{ fc_token_balance: string }>(
        `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
        [sellerOwnerId]
      );
      const netProceeds = Math.max(0, amount - sellerFee);
      const nextSellerBal = Number(sUser.rows[0]?.fc_token_balance || 0) + netProceeds;
      await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
        sellerOwnerId,
        nextSellerBal,
      ]);
      await client.query(
        `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
         VALUES ($1, $2, $3, 'transfer_sale', $4, 'درآمد فروش بازیکن پس از کسر کارمزد ۵٪', $5)`,
        [sellerOwnerId, netProceeds, nextSellerBal, offer.id, getTodayJalali()]
      );
    }

    if (offer.offer_type === "loan") {
      const days = offer.loan_duration_days || 7;
      await client.query(
        `INSERT INTO loans (player_id, owner_club_id, borrower_club_id, loan_fee, buyout_amount, ends_at)
         VALUES ($1, $2, $3, $4, $5, NOW() + ($6 || ' days')::interval)`,
        [
          offer.player_id,
          offer.from_club_id,
          offer.to_club_id,
          amount,
          offer.loan_buyout_amount,
          String(days),
        ]
      );
    }

    await client.query(
      `UPDATE players SET club_id = $2, is_free_agent = FALSE, on_transfer_list = FALSE,
                          resale_locked_until_window = $3, updated_at = NOW()
       WHERE id = $1`,
      [offer.player_id, offer.to_club_id, offer.window_code]
    );

    if (offer.offer_type === "swap" && offer.swap_player_id) {
      await client.query(
        `UPDATE players SET club_id = $2, is_free_agent = FALSE, on_transfer_list = FALSE,
                            resale_locked_until_window = $3, updated_at = NOW()
         WHERE id = $1`,
        [offer.swap_player_id, offer.from_club_id, offer.window_code]
      );
    }

    await client.query(
      `UPDATE transfer_offers SET status = 'accepted', seller_fee_paid = $2, updated_at = NOW() WHERE id = $1`,
      [offer.id, sellerFee]
    );
    await client.query(
      `INSERT INTO transfer_history (player_id, from_club_id, to_club_id, transfer_type, amount, jalali_date)
       VALUES ($1, $2, $3, $4, $5, $6)`,
      [offer.player_id, offer.from_club_id, offer.to_club_id, offer.offer_type, amount, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.json({ message: "انتقال بازیکن با موفقیت انجام و نهایی شد." });
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[RespondOffer] Error:", err);
    res.status(500).json({ error: "خطا در نهایی‌سازی انتقال." });
  } finally {
    client.release();
  }
});

// Sign free agent competitively with 1..5y contract cost
transfersRouter.post("/free-agent/:playerId/sign", requireAuth, async (req, res) => {
  const schema = z.object({ contractYears: z.number().int().min(1).max(5).default(2) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "مدت قرارداد نامعتبر است." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعالی ندارید." });
      return;
    }

    const cntRes = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM players WHERE club_id = $1 AND is_retired = FALSE`,
      [club.id]
    );
    if (Number(cntRes.rows[0]?.cnt || 0) >= 20) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "سقف ۲۰ بازیکن ترکیب تکمیل است." });
      return;
    }

    const pRes = await client.query<{ id: string; name_fa: string; is_free_agent: boolean }>(
      `SELECT id, name_fa, is_free_agent FROM players WHERE id = $1 FOR UPDATE`,
      [req.params.playerId]
    );
    const p = pRes.rows[0];
    if (!p || !p.is_free_agent) {
      await client.query("ROLLBACK");
      res.status(409).json({ error: "این بازیکن دیگر در لیست بازیکنان آزاد نیست." });
      return;
    }

    const cfgRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = $1`,
      [`contract_${parsed.data.contractYears}y`]
    );
    const cost = Number(cfgRes.rows[0]?.value_num || 2000);

    const uRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(uRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token برای عقد قرارداد بازیکن آزاد کافی نیست." });
      return;
    }

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `UPDATE players
       SET club_id = $2, is_free_agent = FALSE, contract_years = $3,
           contract_expires_at = NOW() + ($4 || ' days')::interval, updated_at = NOW()
       WHERE id = $1`,
      [p.id, club.id, parsed.data.contractYears, String(parsed.data.contractYears * 14)]
    );
    await client.query(
      `INSERT INTO transfer_history (player_id, from_club_id, to_club_id, transfer_type, amount, jalali_date)
       VALUES ($1, NULL, $2, 'free_agent', $3, $4)`,
      [p.id, club.id, cost, getTodayJalali()]
    );
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'free_agent_sign', $4, $5, $6)`,
      [req.user!.id, -cost, nextBal, p.id, `جذب بازیکن آزاد: ${p.name_fa}`, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.json({ message: `${p.name_fa} به ترکیب باشگاه شما پیوست.`, fcTokenBalance: nextBal });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در جذب بازیکن آزاد." });
  } finally {
    client.release();
  }
});

// Active loans & early recall with configurable fee (Section 18)
transfersRouter.get("/loans", requireAuth, async (req, res) => {
  const clubRes = await query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
  const club = clubRes.rows[0];
  if (!club) {
    res.json({ loans: [] });
    return;
  }
  const rows = await query(
    `SELECT l.*, p.name_fa AS player_name, oc.name_fa AS owner_club_name, bc.name_fa AS borrower_club_name
     FROM loans l
     JOIN players p ON p.id = l.player_id
     JOIN clubs oc ON oc.id = l.owner_club_id
     JOIN clubs bc ON bc.id = l.borrower_club_id
     WHERE (l.owner_club_id = $1 OR l.borrower_club_id = $1) AND l.status = 'active'`,
    [club.id]
  );
  res.json({ loans: rows.rows });
});

transfersRouter.post("/loans/:loanId/recall", requireAuth, async (req, res) => {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعالی ندارید." });
      return;
    }

    const loanRes = await client.query<{
      id: string;
      player_id: string;
      owner_club_id: number;
      loan_fee: string;
      early_recall_fee_percent: number;
      status: string;
    }>(`SELECT * FROM loans WHERE id = $1 AND owner_club_id = $2 AND status = 'active' FOR UPDATE`, [
      req.params.loanId,
      club.id,
    ]);
    const loan = loanRes.rows[0];
    if (!loan) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "قرارداد قرضی فعال یافت نشد." });
      return;
    }

    const cfgRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = 'early_loan_recall_fee_pct'`
    );
    const pct = Number(cfgRes.rows[0]?.value_num || loan.early_recall_fee_percent || 25);
    const recallCost = Math.max(200, Math.round((Number(loan.loan_fee) * pct) / 100));

    const uRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(uRes.rows[0]?.fc_token_balance || 0);
    if (bal < recallCost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token برای پرداخت کارمزد بازگشت زودهنگام کافی نیست." });
      return;
    }

    const nextBal = bal - recallCost;
    await client.query(`UPDATE users SET fc_token_balance = $2 WHERE id = $1`, [req.user!.id, nextBal]);
    await client.query(`UPDATE loans SET status = 'recalled' WHERE id = $1`, [loan.id]);
    await client.query(`UPDATE players SET club_id = $2, updated_at = NOW() WHERE id = $1`, [
      loan.player_id,
      loan.owner_club_id,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'loan_early_recall', $4, 'کارمزد بازگشت زودهنگام بازیکن قرضی', $5)`,
      [req.user!.id, -recallCost, nextBal, loan.id, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.json({ message: "بازیکن قرضی به باشگاه بازگردانده شد.", fcTokenBalance: nextBal });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در بازگرداندن بازیکن قرضی." });
  } finally {
    client.release();
  }
});

// Transfer history strictly omits price-change history per Section 15
transfersRouter.get("/history/:playerId", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT th.id, th.transfer_type, th.jalali_date,
            fc.name_fa AS from_club_name, tc.name_fa AS to_club_name
     FROM transfer_history th
     LEFT JOIN clubs fc ON fc.id = th.from_club_id
     LEFT JOIN clubs tc ON tc.id = th.to_club_id
     WHERE th.player_id = $1
     ORDER BY th.created_at DESC`,
    [req.params.playerId]
  );
  res.json({ history: rows.rows });
});
