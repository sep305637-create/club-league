import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { createClubNews } from "../services/newsAndChat";
import { getTodayJalali, toPersianDigits } from "../utils/jalali";

export const stadiumRouter = Router();

stadiumRouter.get("/my", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT id, name_fa, stadium_name, stadium_level, stadium_capacity,
            facility_level, academy_level, fans_count, fans_mood
     FROM clubs WHERE owner_user_id = $1 LIMIT 1`,
    [req.user!.id]
  );
  res.json({ club: rows.rows[0] || null });
});

stadiumRouter.patch("/rename", requireAuth, async (req, res) => {
  const schema = z.object({ stadiumName: z.string().min(3).max(80) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "نام ورزشگاه باید بین ۳ تا ۸۰ کاراکتر باشد." });
    return;
  }

  const upd = await query<{ id: number }>(
    `UPDATE clubs SET stadium_name = $2, updated_at = NOW() WHERE owner_user_id = $1 RETURNING id`,
    [req.user!.id, parsed.data.stadiumName.trim()]
  );
  if (upd.rows.length === 0) {
    res.status(403).json({ error: "شما مالک باشگاهی نیستید." });
    return;
  }
  res.json({ message: "نام ورزشگاه با موفقیت تغییر کرد.", stadiumName: parsed.data.stadiumName.trim() });
});

stadiumRouter.post("/upgrade", requireAuth, async (req, res) => {
  const schema = z.object({ target: z.enum(["stadium", "facility", "academy"]) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "بخش انتخاب‌شده برای ارتقا معتبر نیست." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const clubRes = await client.query<{
      id: number;
      name_fa: string;
      stadium_level: number;
      facility_level: number;
      academy_level: number;
    }>(`SELECT id, name_fa, stadium_level, facility_level, academy_level FROM clubs WHERE owner_user_id = $1 FOR UPDATE`, [
      req.user!.id,
    ]);
    const club = clubRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(403).json({ error: "باشگاه فعالی ندارید." });
      return;
    }

    const curLvl =
      parsed.data.target === "stadium"
        ? club.stadium_level
        : parsed.data.target === "facility"
          ? club.facility_level
          : club.academy_level;

    if (curLvl >= 10) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "این بخش به حداکثر سطح ممکن (سطح ۱۰) رسیده است." });
      return;
    }

    const baseKey =
      parsed.data.target === "stadium"
        ? "stadium_upgrade_base"
        : parsed.data.target === "facility"
          ? "facility_upgrade_base"
          : "academy_upgrade_base";
    const cfgRes = await client.query<{ value_num: string }>(`SELECT value_num FROM economy_config WHERE key = $1`, [
      baseKey,
    ]);
    const cost = Number(cfgRes.rows[0]?.value_num || 5000) * curLvl;

    const uRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(uRes.rows[0]?.fc_token_balance || 0);
    if (bal < cost) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: `موجودی FC Token برای ارتقا کافی نیست (نیاز: ${toPersianDigits(cost)}).` });
      return;
    }

    const nextLvl = curLvl + 1;
    if (parsed.data.target === "stadium") {
      await client.query(
        `UPDATE clubs SET stadium_level = $2, stadium_capacity = stadium_capacity + 5000, updated_at = NOW() WHERE id = $1`,
        [club.id, nextLvl]
      );
    } else if (parsed.data.target === "facility") {
      await client.query(`UPDATE clubs SET facility_level = $2, updated_at = NOW() WHERE id = $1`, [
        club.id,
        nextLvl,
      ]);
    } else {
      await client.query(`UPDATE clubs SET academy_level = $2, updated_at = NOW() WHERE id = $1`, [club.id, nextLvl]);
    }

    const nextBal = bal - cost;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'infrastructure_upgrade', $4, $5)`,
      [req.user!.id, -cost, nextBal, `ارتقای ${parsed.data.target} به سطح ${toPersianDigits(nextLvl)}`, getTodayJalali()]
    );

    await client.query("COMMIT");

    await createClubNews(
      club.id,
      `ارتقای زیرساخت ${club.name_fa} به سطح ${toPersianDigits(nextLvl)}`,
      `بخش ${parsed.data.target} باشگاه با سرمایه‌گذاری جدید ارتقا یافت.`
    );

    res.json({
      message: `ارتقا به سطح ${toPersianDigits(nextLvl)} با موفقیت انجام شد.`,
      newLevel: nextLvl,
      fcTokenBalance: nextBal,
    });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در ارتقای زیرساخت باشگاه." });
  } finally {
    client.release();
  }
});
