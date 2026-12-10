import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { getTodayJalali, toPersianDigits } from "../utils/jalali";

export const economyRouter = Router();

economyRouter.get("/wallet", requireAuth, async (req, res) => {
  const ledgerRes = await query(
    `SELECT id, delta, balance_after, category, description_fa, jalali_date, created_at
     FROM fc_token_ledger
     WHERE user_id = $1
     ORDER BY created_at DESC LIMIT 60`,
    [req.user!.id]
  );
  const cfgRes = await query(`SELECT key, value_num, description_fa FROM economy_config ORDER BY key ASC`);
  res.json({
    fcTokenBalance: req.user!.fcTokenBalance,
    ledger: ledgerRes.rows,
    economyConfig: cfgRes.rows,
  });
});

// Only daily free pack is active; no login streak reward, no luck wheel, no cosmetic shop
economyRouter.post("/daily-free-pack", requireAuth, async (req, res) => {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const uRes = await client.query<{ fc_token_balance: string; last_daily_pack_at: Date | null }>(
      `SELECT fc_token_balance, last_daily_pack_at FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const u = uRes.rows[0];
    if (u.last_daily_pack_at && Date.now() - new Date(u.last_daily_pack_at).getTime() < 24 * 60 * 60 * 1000) {
      await client.query("ROLLBACK");
      res.status(429).json({ error: "بسته رایگان روزانه خود را امروز دریافت کرده‌اید." });
      return;
    }

    const cfgRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = 'daily_free_pack_tokens'`
    );
    const grant = Number(cfgRes.rows[0]?.value_num || 250);
    const nextBal = Number(u.fc_token_balance) + grant;

    await client.query(
      `UPDATE users SET fc_token_balance = $2, last_daily_pack_at = NOW(), updated_at = NOW() WHERE id = $1`,
      [req.user!.id, nextBal]
    );
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'daily_free_pack', 'دریافت بسته رایگان روزانه FC Token', $4)`,
      [req.user!.id, grant, nextBal, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.json({
      message: `${toPersianDigits(grant)} FC Token از بسته رایگان روزانه دریافت شد.`,
      fcTokenBalance: nextBal,
    });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در دریافت بسته رایگان روزانه." });
  } finally {
    client.release();
  }
});

// Modular payment intent: records pending payment intent cleanly WITHOUT crediting tokens until real gateway verification
economyRouter.post("/shop/payment-intent", requireAuth, async (req, res) => {
  const schema = z.object({
    packCode: z.enum(["pack_small", "pack_medium", "pack_pro"]),
    gatewayName: z.string().min(2).max(40),
    idempotencyKey: z.string().min(8).max(128),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "مشخصات تراکنش نامعتبر است." });
    return;
  }

  const packMap: Record<string, number> = {
    pack_small: 2500,
    pack_medium: 7500,
    pack_pro: 20000,
  };
  const tokens = packMap[parsed.data.packCode];

  const existing = await query(`SELECT status FROM payment_transactions WHERE idempotency_key = $1`, [
    parsed.data.idempotencyKey,
  ]);
  if (existing.rows.length > 0) {
    res.json({
      status: existing.rows[0].status,
      message: "این شناسه تراکنش قبلاً ثبت شده و در انتظار تأیید درگاه بانکی است.",
    });
    return;
  }

  await query(
    `INSERT INTO payment_transactions (idempotency_key, user_id, pack_code, fc_tokens, gateway_name, status)
     VALUES ($1, $2, $3, $4, $5, 'pending')`,
    [parsed.data.idempotencyKey, req.user!.id, parsed.data.packCode, tokens, parsed.data.gatewayName]
  );

  res.status(202).json({
    status: "pending",
    message: "بسته در وضعیت آماده اتصال درگاه است؛ تا تأیید واقعی درگاه هیچ توکنی واریز نمی‌شود.",
  });
});
