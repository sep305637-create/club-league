import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { getTodayJalali } from "../utils/jalali";

export const matchesRouter = Router();

function maskMatchIfLocked(row: Record<string, unknown>) {
  const status = row.status as string;
  const revealAt = row.reveal_at ? new Date(row.reveal_at as string) : null;
  const locked = status === "in_progress" && revealAt !== null && revealAt.getTime() > Date.now();
  if (locked) {
    return {
      ...row,
      home_score: null,
      away_score: null,
      report_json: null,
      revealLocked: true,
      remainingRevealSeconds: Math.max(0, Math.ceil((revealAt.getTime() - Date.now()) / 1000)),
    };
  }
  return {
    ...row,
    revealLocked: false,
    remainingRevealSeconds: 0,
  };
}

matchesRouter.get("/", requireAuth, async (req, res) => {
  const clubRes = await query<{ id: number; league_id: number }>(
    `SELECT id, league_id FROM clubs WHERE owner_user_id = $1`,
    [req.user!.id]
  );
  const myClub = clubRes.rows[0];
  const leagueFilter = req.query.leagueId ? Number(req.query.leagueId) : myClub?.league_id;

  const rows = myClub
    ? await query(
        `SELECT m.*, hc.name_fa AS home_name_fa, ac.name_fa AS away_name_fa,
                hc.short_code AS home_short, ac.short_code AS away_short
         FROM matches m
         JOIN clubs hc ON hc.id = m.home_club_id
         JOIN clubs ac ON ac.id = m.away_club_id
         WHERE m.home_club_id = $1 OR m.away_club_id = $1 OR ($2::int IS NOT NULL AND m.league_id = $2)
         ORDER BY m.scheduled_at ASC LIMIT 120`,
        [myClub.id, leagueFilter || null]
      )
    : await query(
        `SELECT m.*, hc.name_fa AS home_name_fa, ac.name_fa AS away_name_fa,
                hc.short_code AS home_short, ac.short_code AS away_short
         FROM matches m
         JOIN clubs hc ON hc.id = m.home_club_id
         JOIN clubs ac ON ac.id = m.away_club_id
         WHERE ($1::int IS NOT NULL AND m.league_id = $1) OR $1::int IS NULL
         ORDER BY m.scheduled_at ASC LIMIT 100`,
        [leagueFilter || null]
      );

  res.json({ matches: rows.rows.map(maskMatchIfLocked) });
});

// Set per-match lineup & formation & 5 allowed tactics without permanent saving (Section 10)
matchesRouter.post("/:matchId/lineup", requireAuth, async (req, res) => {
  const schema = z.object({
    formation: z.enum(["4-3-3", "4-4-2", "3-5-2", "4-2-3-1", "5-3-2"]),
    tactic: z.enum(["attacking", "defensive", "balanced", "counter_attack", "high_press"]),
    penaltyTakerId: z.string().uuid().optional(),
    freeKickTakerId: z.string().uuid().optional(),
    starters: z
      .array(
        z.object({
          playerId: z.string().uuid(),
          slotPosition: z.enum(["GK", "DF", "MF", "FW"]),
          x: z.number().min(0).max(1),
          y: z.number().min(0).max(1),
        })
      )
      .min(1)
      .max(11),
    benchIds: z.array(z.string().uuid()).max(7).default([]),
  });

  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "چیدمان ترکیب یا تاکتیک نامعتبر است." });
    return;
  }

  const clubRes = await query<{ id: number }>(`SELECT id FROM clubs WHERE owner_user_id = $1`, [req.user!.id]);
  const myClub = clubRes.rows[0];
  if (!myClub) {
    res.status(403).json({ error: "باشگاه فعالی ندارید." });
    return;
  }

  const matchRes = await query<{ home_club_id: number; away_club_id: number; status: string }>(
    `SELECT home_club_id, away_club_id, status FROM matches WHERE id = $1`,
    [req.params.matchId]
  );
  const match = matchRes.rows[0];
  if (!match) {
    res.status(404).json({ error: "مسابقه یافت نشد." });
    return;
  }
  if (match.status !== "scheduled") {
    res.status(400).json({ error: "پس از شروع مسابقه، امکان تغییر ترکیب وجود ندارد." });
    return;
  }

  if (match.home_club_id === myClub.id) {
    await query(`UPDATE matches SET home_lineup_json = $2::jsonb WHERE id = $1`, [
      req.params.matchId,
      JSON.stringify(parsed.data),
    ]);
  } else if (match.away_club_id === myClub.id) {
    await query(`UPDATE matches SET away_lineup_json = $2::jsonb WHERE id = $1`, [
      req.params.matchId,
      JSON.stringify(parsed.data),
    ]);
  } else {
    res.status(403).json({ error: "شما در این مسابقه حضور ندارید." });
    return;
  }

  res.json({ message: "ترکیب و تاکتیک اختصاصی این مسابقه با موفقیت ثبت شد." });
});

// Friendly match at 19:00 IRST within server min/max cost bounds (Section 12)
matchesRouter.post("/friendly", requireAuth, async (req, res) => {
  const schema = z.object({
    opponentClubId: z.number().int().positive(),
    costTokens: z.number().int().min(0),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "مشخصات درخواست بازی دوستانه معتبر نیست." });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const clubRes = await client.query<{ id: number; name_fa: string }>(
      `SELECT id, name_fa FROM clubs WHERE owner_user_id = $1`,
      [req.user!.id]
    );
    const myClub = clubRes.rows[0];
    if (!myClub || myClub.id === parsed.data.opponentClubId) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: "حریف انتخاب‌شده معتبر نیست." });
      return;
    }

    const cfgRes = await client.query<{ key: string; value_num: string }>(
      `SELECT key, value_num FROM economy_config WHERE key IN ('friendly_cost_min', 'friendly_cost_max')`
    );
    const cfg = new Map(cfgRes.rows.map((r) => [r.key, Number(r.value_num)]));
    const minCost = cfg.get("friendly_cost_min") || 200;
    const maxCost = cfg.get("friendly_cost_max") || 3000;

    if (parsed.data.costTokens < minCost || parsed.data.costTokens > maxCost) {
      await client.query("ROLLBACK");
      res.status(400).json({ error: `هزینه بازی دوستانه باید بین ${minCost} تا ${maxCost} FC Token باشد.` });
      return;
    }

    const userRes = await client.query<{ fc_token_balance: string }>(
      `SELECT fc_token_balance FROM users WHERE id = $1 FOR UPDATE`,
      [req.user!.id]
    );
    const bal = Number(userRes.rows[0]?.fc_token_balance || 0);
    if (bal < parsed.data.costTokens) {
      await client.query("ROLLBACK");
      res.status(402).json({ error: "موجودی FC Token کافی نیست." });
      return;
    }

    const seasonRes = await client.query<{ id: number }>(
      `SELECT id FROM seasons ORDER BY season_number DESC LIMIT 1`
    );
    const seasonId = seasonRes.rows[0]?.id || 1;

    // Schedule next 19:00 IRST (15:30 UTC)
    const kickoff = new Date(Date.now() + 24 * 60 * 60 * 1000);
    kickoff.setUTCHours(15, 30, 0, 0);

    const mRes = await client.query<{ id: string }>(
      `INSERT INTO matches (season_id, match_type, round_number, home_club_id, away_club_id, scheduled_at, kickoff_jalali, kickoff_irst)
       VALUES ($1, 'friendly', 1, $2, $3, $4, $5, '۱۹:۰۰')
       RETURNING id`,
      [seasonId, myClub.id, parsed.data.opponentClubId, kickoff.toISOString(), getTodayJalali()]
    );

    const nextBal = bal - parsed.data.costTokens;
    await client.query(`UPDATE users SET fc_token_balance = $2, updated_at = NOW() WHERE id = $1`, [
      req.user!.id,
      nextBal,
    ]);
    await client.query(
      `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
       VALUES ($1, $2, $3, 'friendly_request', $4, 'درخواست مسابقه دوستانه (۱۹:۰۰ ایران)', $5)`,
      [req.user!.id, -parsed.data.costTokens, nextBal, mRes.rows[0].id, getTodayJalali()]
    );

    await client.query("COMMIT");
    res.status(201).json({
      message: "بازی دوستانه برای ساعت ۱۹:۰۰ به وقت ایران ثبت شد.",
      matchId: mRes.rows[0].id,
      fcTokenBalance: nextBal,
    });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در ثبت بازی دوستانه." });
  } finally {
    client.release();
  }
});
