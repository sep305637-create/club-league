import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { createClubNews } from "../services/newsAndChat";
import { getTodayJalali } from "../utils/jalali";

export const clubsRouter = Router();

clubsRouter.get("/league/:leagueId", requireAuth, async (req, res) => {
  const leagueId = Number(req.params.leagueId);
  const rows = await query(
    `SELECT c.id, c.league_id, c.name_fa, c.name_original, c.short_code,
            c.membership_verified, c.verification_note,
            c.owner_user_id, u.display_name AS manager_name,
            c.stadium_name, c.stadium_level, c.stadium_capacity,
            c.facility_level, c.academy_level, c.fans_count, c.fans_mood
     FROM clubs c
     LEFT JOIN users u ON u.id = c.owner_user_id
     WHERE c.league_id = $1
     ORDER BY c.id ASC`,
    [leagueId]
  );
  res.json({ clubs: rows.rows });
});

clubsRouter.post("/:clubId/claim", requireAuth, async (req, res) => {
  const clubId = Number(req.params.clubId);
  const userId = req.user!.id;

  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const existingOwned = await client.query<{ id: number; name_fa: string }>(
      `SELECT id, name_fa FROM clubs WHERE owner_user_id = $1 FOR UPDATE`,
      [userId]
    );
    if (existingOwned.rows.length > 0) {
      await client.query("ROLLBACK");
      res.status(409).json({
        error: `شما هم‌اکنون سرمربی باشگاه ${existingOwned.rows[0].name_fa} هستید. هر کاربر در هر زمان فقط یک باشگاه می‌تواند داشته باشد.`,
      });
      return;
    }

    const targetRes = await client.query<{ id: number; league_id: number; name_fa: string; owner_user_id: string | null }>(
      `SELECT id, league_id, name_fa, owner_user_id FROM clubs WHERE id = $1 FOR UPDATE`,
      [clubId]
    );
    const club = targetRes.rows[0];
    if (!club) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "باشگاه موردنظر یافت نشد." });
      return;
    }
    if (club.owner_user_id) {
      await client.query("ROLLBACK");
      res.status(409).json({ error: "این باشگاه پیش‌تر توسط مربی دیگری انتخاب شده است." });
      return;
    }

    await client.query(`UPDATE clubs SET owner_user_id = $2, updated_at = NOW() WHERE id = $1`, [clubId, userId]);

    // Seed starter coaches if club has none (1 free starter coach)
    const coachRes = await client.query<{ cnt: string }>(`SELECT COUNT(*) AS cnt FROM coaches WHERE club_id = $1`, [
      clubId,
    ]);
    if (Number(coachRes.rows[0]?.cnt || 0) === 0) {
      await client.query(
        `INSERT INTO coaches (club_id, name_fa, nationality_type, quality_tier, is_assistant, is_active)
         VALUES ($1, 'مربی پایه باشگاه', 'iranian', 'low', FALSE, TRUE)`,
        [clubId]
      );
    }

    const seasonRes = await client.query<{ season_number: number }>(
      `SELECT season_number FROM seasons ORDER BY season_number DESC LIMIT 1`
    );
    await client.query(
      `INSERT INTO club_manager_history (club_id, user_id, season_number, joined_jalali)
       VALUES ($1, $2, $3, $4)`,
      [clubId, userId, seasonRes.rows[0]?.season_number || 1, getTodayJalali()]
    );

    await client.query("COMMIT");

    await createClubNews(
      clubId,
      `معرفی سرمربی جدید ${club.name_fa}`,
      `${req.user!.displayName} رسماً هدایت باشگاه ${club.name_fa} را بر عهده گرفت.`
    );

    res.json({ message: `باشگاه ${club.name_fa} با موفقیت به نام شما ثبت شد.`, clubId, leagueId: club.league_id });
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[ClubClaim] error:", err);
    res.status(500).json({ error: "خطا در تصاحب باشگاه." });
  } finally {
    client.release();
  }
});

// Note: Intentionally excludes any public global club OVR ranking per Section 21
clubsRouter.get("/:clubId/resume", requireAuth, async (req, res) => {
  const clubId = Number(req.params.clubId);
  const clubRes = await query(
    `SELECT c.id, c.league_id, l.name_fa AS league_name_fa, c.name_fa, c.name_original, c.short_code,
            c.stadium_name, c.stadium_level, c.stadium_capacity, c.facility_level, c.academy_level,
            c.fans_count, c.fans_mood, c.honors_json, u.display_name AS current_manager_name
     FROM clubs c
     JOIN leagues l ON l.id = c.league_id
     LEFT JOIN users u ON u.id = c.owner_user_id
     WHERE c.id = $1`,
    [clubId]
  );
  if (clubRes.rows.length === 0) {
    res.status(404).json({ error: "باشگاه یافت نشد." });
    return;
  }

  const pastManagers = await query(
    `SELECT cmh.season_number, cmh.joined_jalali, cmh.left_jalali, cmh.end_reason, u.display_name
     FROM club_manager_history cmh
     JOIN users u ON u.id = cmh.user_id
     WHERE cmh.club_id = $1
     ORDER BY cmh.season_number DESC`,
    [clubId]
  );

  const pastPlayers = await query(
    `SELECT th.transfer_type, th.jalali_date, p.name_fa, p.primary_position
     FROM transfer_history th
     JOIN players p ON p.id = th.player_id
     WHERE th.from_club_id = $1 OR th.to_club_id = $1
     ORDER BY th.created_at DESC LIMIT 25`,
    [clubId]
  );

  res.json({
    club: clubRes.rows[0],
    managerHistory: pastManagers.rows,
    playerHistory: pastPlayers.rows,
  });
});

clubsRouter.get("/compare", requireAuth, async (req, res) => {
  const clubA = Number(req.query.clubA);
  const clubB = Number(req.query.clubB);
  if (!Number.isInteger(clubA) || !Number.isInteger(clubB) || clubA <= 0 || clubB <= 0) {
    res.status(400).json({ error: "شناسه دو باشگاه برای مقایسه معتبر نیست." });
    return;
  }

  const rows = await query(
    `SELECT c.id, c.name_fa, c.name_original, l.name_fa AS league_name_fa,
            c.stadium_level, c.stadium_capacity, c.facility_level, c.academy_level,
            c.fans_count, c.fans_mood, c.honors_json,
            COUNT(p.id) AS squad_size,
            COALESCE(ROUND(AVG(p.ovr), 1), 0) AS avg_squad_ovr
     FROM clubs c
     JOIN leagues l ON l.id = c.league_id
     LEFT JOIN players p ON p.club_id = c.id AND p.is_retired = FALSE
     WHERE c.id IN ($1, $2)
     GROUP BY c.id, l.name_fa`,
    [clubA, clubB]
  );
  res.json({ clubs: rows.rows });
});

clubsRouter.post("/coaching-offer", requireAuth, async (req, res) => {
  const schema = z.object({ targetUserId: z.string().uuid() });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "کاربر مقصد نامعتبر است." });
    return;
  }

  const myClub = await query<{ id: number; name_fa: string }>(
    `SELECT id, name_fa FROM clubs WHERE owner_user_id = $1`,
    [req.user!.id]
  );
  if (myClub.rows.length === 0) {
    res.status(403).json({ error: "برای ارسال پیشنهاد مربیگری باید مالک یک باشگاه باشید." });
    return;
  }

  const targetOwned = await query(`SELECT id FROM clubs WHERE owner_user_id = $1`, [parsed.data.targetUserId]);
  if (targetOwned.rows.length > 0) {
    res.status(400).json({ error: "پیشنهاد مربیگری فقط برای کاربران بدون باشگاه (آزاد) امکان‌پذیر است." });
    return;
  }

  await query(
    `INSERT INTO coaching_offers (club_id, target_user_id, status) VALUES ($1, $2, 'pending')`,
    [myClub.rows[0].id, parsed.data.targetUserId]
  );
  res.status(201).json({ message: "پیشنهاد سرمربیگری با موفقیت ارسال شد." });
});
