import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { syncRealPlayersForClub } from "../services/externalFootballApi";
import { canGrowByTraining } from "../services/powerModel";
import { getTodayJalali, toPersianDigits } from "../utils/jalali";

export const playersRouter = Router();

playersRouter.get("/", requireAuth, async (req, res) => {
  const { search, position, minAge, maxAge, minOvr, maxOvr, nationality, clubId, freeAgentsOnly } = req.query;
  const conditions: string[] = ["p.is_retired = FALSE"];
  const params: unknown[] = [];

  if (typeof search === "string" && search.trim()) {
    params.push(`%${search.trim()}%`);
    conditions.push(`(p.name_fa ILIKE $${params.length} OR p.name_original ILIKE $${params.length})`);
  }
  if (typeof position === "string" && ["GK", "DF", "MF", "FW"].includes(position)) {
    params.push(position);
    conditions.push(`p.primary_position = $${params.length}`);
  }
  if (minAge && Number(minAge) > 0) {
    params.push(Number(minAge));
    conditions.push(`p.age >= $${params.length}`);
  }
  if (maxAge && Number(maxAge) > 0) {
    params.push(Number(maxAge));
    conditions.push(`p.age <= $${params.length}`);
  }
  if (minOvr && Number(minOvr) > 0) {
    params.push(Number(minOvr));
    conditions.push(`p.ovr >= $${params.length}`);
  }
  if (maxOvr && Number(maxOvr) > 0) {
    params.push(Number(maxOvr));
    conditions.push(`p.ovr <= $${params.length}`);
  }
  if (typeof nationality === "string" && nationality.trim()) {
    params.push(`%${nationality.trim()}%`);
    conditions.push(`p.nationality_fa ILIKE $${params.length}`);
  }
  if (clubId && Number(clubId) > 0) {
    params.push(Number(clubId));
    conditions.push(`p.club_id = $${params.length}`);
  }
  if (freeAgentsOnly === "true") {
    conditions.push(`p.is_free_agent = TRUE`);
  }

  const sql = `
    SELECT p.*, c.name_fa AS club_name_fa
    FROM players p
    LEFT JOIN clubs c ON c.id = p.club_id
    WHERE ${conditions.join(" AND ")}
    ORDER BY p.ovr DESC, p.age ASC
    LIMIT 200`;

  const rows = await query(sql, params);
  res.json({ players: rows.rows });
});

playersRouter.post("/club/:clubId/sync-real", requireAuth, async (req, res) => {
  const clubId = Number(req.params.clubId);
  const owned = await query(`SELECT id FROM clubs WHERE id = $1 AND owner_user_id = $2`, [clubId, req.user!.id]);
  if (owned.rows.length === 0 && req.user!.role !== "admin") {
    res.status(403).json({ error: "شما مجاز به همگام‌سازی بازیکنان این باشگاه نیستید." });
    return;
  }
  const syncRes = await syncRealPlayersForClub(clubId);
  res.json(syncRes);
});

playersRouter.post("/:playerId/train", requireAuth, async (req, res) => {
  const schema = z.object({
    attribute: z.enum(["pace", "shooting", "passing", "defending", "physical", "dribbling", "goalkeeping"]),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "ویژگی انتخابی برای تمرین معتبر نیست." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const clubRes = await client.query<{ id: number; facility_level: number }>(
      `SELECT id, facility_level FROM clubs WHERE owner_user_id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "شما باید مالک یک باشگاه باشید." });
      return;
    }

    const playerRes = await client.query<{
      id: string;
      name_fa: string;
      club_id: number;
      age: number;
      ovr: number;
      training_growth_used: number;
      training_growth_cap: number;
      injury_status: string;
    }>(`SELECT * FROM players WHERE id = $1 AND club_id = $2 FOR UPDATE`, [req.params.playerId, club.id]);

    const player = playerRes.rows[0];
    if (!player) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "بازیکن در ترکیب باشگاه شما یافت نشد." });
      return;
    }

    if (player.injury_status !== "healthy") {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "بازیکن مصدوم اجازه شرکت در تمرین ندارد." });
      return;
    }

    const effectiveCap = player.training_growth_cap + Math.floor((club.facility_level - 1) / 2);
    if (!canGrowByTraining(player.age, player.training_growth_used, effectiveCap)) {
      await client.query("ROLLBACK");
      res.status(400).json({
        error:
          player.age > 30
            ? "بازیکنان بالای ۳۰ سال از طریق تمرین رشد نمی‌کنند (۳۱–۳۲ ثابت، ۳۳+ افت تدریجی)."
            : "سقف رشد تمرینی این بازیکن تکمیل شده است. برای افزایش سقف، امکانات تمرینی باشگاه را ارتقا دهید.",
      });
      return;
    }

    const assistantRes = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM coaches WHERE club_id = $1 AND is_assistant = TRUE AND is_active = TRUE`,
      [club.id]
    );
    const dailySlots = Number(assistantRes.rows[0]?.cnt || 0) > 0 ? 6 : 4;

    const todayJalali = getTodayJalali();
    const todayLogs = await client.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM training_logs WHERE club_id = $1 AND jalali_date = $2`,
      [club.id, todayJalali]
    );
    if (Number(todayLogs.rows[0]?.cnt || 0) >= dailySlots) {
      await client.query("ROLLBACK");
      res.status(400).json({
        error: `ظرفیت تمرین روزانه (${toPersianDigits(dailySlots)} بازیکن) تکمیل شده است.`,
      });
      return;
    }

    const cfgRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = 'training_cost'`
    );
    const cost = Number(cfgRes.rows[0]?.value_num || 250);

    const userRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(userRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token برای تمرین کافی نیست." });
      return;
    }

    const col = parsed.data.attribute;
    await client.query(
      `UPDATE players
       SET ${col} = LEAST(99, ${col} + 1),
           ovr = LEAST(99, ovr + 1),
           training_growth_used = training_growth_used + 1,
           updated_at = NOW()
       WHERE id = $1`,
      [player.id]
    );

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'training', $4, $5, $6)`,
      [req.user!.id, -cost, nextBal, player.id, `تمرین ${player.name_fa}`, todayJalali]
    );

    await client.query(
      `INSERT INTO training_logs (club_id, player_id, attribute_trained, delta, cost_fc_token, jalali_date)
       VALUES ($1, $2, $3, 1, $4, $5)`,
      [club.id, player.id, col, cost, todayJalali]
    );

    await client.query("COMMIT");
    res.json({ message: `تمرین ${player.name_fa} با موفقیت ثبت شد (+۱).`, fcTokenBalance: nextBal });
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[Train] Error:", err);
    res.status(500).json({ error: "خطا در اجرای تمرین." });
  } finally {
    client.release();
  }
});

playersRouter.post("/:playerId/energy-drink", requireAuth, async (req, res) => {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{ id: number }>(
      `SELECT id FROM clubs WHERE owner_user_id = $1`,
      [req.user!.id]
    );
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعال ندارید." });
      return;
    }

    const cfgRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = 'energy_drink_cost'`
    );
    const cost = Number(cfgRes.rows[0]?.value_num || 300);

    const userRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(userRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token برای نوشیدنی انرژی‌زا کافی نیست." });
      return;
    }

    const pRes = await client.query<{ name_fa: string }>(
      `UPDATE players
       SET energy = LEAST(100, energy + 30), updated_at = NOW()
       WHERE id = $1 AND club_id = $2
       RETURNING name_fa`,
      [req.params.playerId, club.id]
    );
    if (pRes.rows.length === 0) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "بازیکن در باشگاه شما نیست." });
      return;
    }

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'energy_drink', $4, $5, $6)`,
      [req.user!.id, -cost, nextBal, req.params.playerId, `انرژی‌زا برای ${pRes.rows[0].name_fa}`, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.json({ message: `انرژی ${pRes.rows[0].name_fa} بازیابی شد (+۳۰٪).`, fcTokenBalance: nextBal });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در مصرف نوشیدنی انرژی‌زا." });
  } finally {
    client.release();
  }
});

playersRouter.post("/:playerId/renew-contract", requireAuth, async (req, res) => {
  const schema = z.object({ years: z.number().int().min(1).max(5) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "مدت تمدید قرارداد باید بین ۱ تا ۵ سال باشد." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعال ندارید." });
      return;
    }

    const cfgKey = `contract_${parsed.data.years}y`;
    const cfgRes = await client.query<{ value_num: string }>(`SELECT value_num FROM economy_config WHERE key = $1`, [
      cfgKey,
    ]);
    const cost = Number(cfgRes.rows[0]?.value_num || parsed.data.years * 2000);

    const userRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(userRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token برای تمدید قرارداد کافی نیست." });
      return;
    }

    // 1 game year corresponds to 14-day season cycle in server time
    const days = parsed.data.years * 14;
    const pRes = await client.query<{ name_fa: string }>(
      `UPDATE players
       SET contract_years = $3,
           contract_expires_at = COALESCE(contract_expires_at, NOW()) + ($4 || ' days')::interval,
           updated_at = NOW()
       WHERE id = $1 AND club_id = $2
       RETURNING name_fa`,
      [req.params.playerId, club.id, parsed.data.years, String(days)]
    );
    if (pRes.rows.length === 0) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "بازیکن یافت نشد." });
      return;
    }

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'contract_renewal', $4, $5, $6)`,
      [
        req.user!.id,
        -cost,
        nextBal,
        req.params.playerId,
        `تمدید ${toPersianDigits(parsed.data.years)} ساله ${pRes.rows[0].name_fa}`,
        getTodayJalali(),
      ]
    );

    await client.query("COMMIT");
    res.json({ message: `قرارداد ${pRes.rows[0].name_fa} تمدید شد.`, fcTokenBalance: nextBal });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در تمدید قرارداد." });
  } finally {
    client.release();
  }
});

// Free release / firing moves player to Free Agents at zero FC Token cost (Section 17)
playersRouter.post("/:playerId/release", requireAuth, async (req, res) => {
  const clubRes = await query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
  const club = clubRes.rows[0];
  if (!club) {
    res.status(403).json({ error: "باشگاه فعال ندارید." });
    return;
  }

  const upd = await query<{ name_fa: string }>(
    `UPDATE players
     SET club_id = NULL, is_free_agent = TRUE, contract_years = 0, contract_expires_at = NULL,
         on_transfer_list = FALSE, listed_price = NULL, updated_at = NOW()
     WHERE id = $1 AND club_id = $2
     RETURNING name_fa`,
    [req.params.playerId, club.id]
  );
  if (upd.rows.length === 0) {
    res.status(404).json({ error: "بازیکن در باشگاه شما نیست." });
    return;
  }

  res.json({ message: `${upd.rows[0].name_fa} به‌صورت رایگان آزاد و به لیست بازیکنان آزاد منتقل شد.` });
});

playersRouter.get("/coaches/my", requireAuth, async (req, res) => {
  const clubRes = await query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
  const club = clubRes.rows[0];
  if (!club) {
    res.json({ coaches: [], logs: [], dailySlots: 4 });
    return;
  }
  const coaches = await query(`SELECT * FROM coaches WHERE club_id = $1 ORDER BY created_at ASC`, [club.id]);
  const logs = await query(
    `SELECT tl.*, p.name_fa AS player_name
     FROM training_logs tl JOIN players p ON p.id = tl.player_id
     WHERE tl.club_id = $1 ORDER BY tl.created_at DESC LIMIT 30`,
    [club.id]
  );
  const hasAssistant = coaches.rows.some((c: { is_assistant?: boolean; is_active?: boolean }) => c.is_assistant && c.is_active);
  res.json({ coaches: coaches.rows, logs: logs.rows, dailySlots: hasAssistant ? 6 : 4 });
});

playersRouter.post("/coaches/hire", requireAuth, async (req, res) => {
  const schema = z.object({
    nameFa: z.string().min(2).max(80),
    nationalityType: z.enum(["iranian", "foreign"]),
    qualityTier: z.enum(["low", "basic", "standard", "high", "elite"]),
    isAssistant: z.boolean().default(false),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "مشخصات مربی معتبر نیست." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعال ندارید." });
      return;
    }

    const key = parsed.data.isAssistant ? "assistant_hire_cost" : "coach_hire_cost";
    const cfgRes = await client.query<{ value_num: string }>(`SELECT value_num FROM economy_config WHERE key = $1`, [key]);
    const cost = Number(cfgRes.rows[0]?.value_num || 3000);

    const userRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(userRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token کافی نیست." });
      return;
    }

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO coaches (club_id, name_fa, nationality_type, quality_tier, is_assistant)
       VALUES ($1, $2, $3, $4, $5)`,
      [club.id, parsed.data.nameFa.trim(), parsed.data.nationalityType, parsed.data.qualityTier, parsed.data.isAssistant]
    );
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'coach_hire', $4, $5)`,
      [
        req.user!.id,
        -cost,
        nextBal,
        parsed.data.isAssistant ? "استخدام دستیار مربی (افزایش ظرفیت به ۶)" : `استخدام ${parsed.data.nameFa}`,
        getTodayJalali(),
      ]
    );

    await client.query("COMMIT");
    res.status(201).json({ message: "مربی با موفقیت استخدام شد.", fcTokenBalance: nextBal });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در استخدام مربی." });
  } finally {
    client.release();
  }
});
