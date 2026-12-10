import { Router } from "express";
import { query } from "../db";
import { requireAdmin, requireAuth } from "../middleware/auth";
import { generateJointKnockoutBracket } from "../services/matchEngine";
import { finalizeSeasonAndStartNext, runFridayLeagueActivationCheck } from "../services/scheduler";

export const leaguesRouter = Router();

leaguesRouter.get("/", requireAuth, async (_req, res) => {
  const rows = await query<{
    id: number;
    code: string;
    name_fa: string;
    name_original: string;
    country_fa: string;
    quality_tier: string;
    capacity: number;
    min_active_users: number;
    is_active: boolean;
    last_checked_at: Date | null;
    real_users_count: string;
    available_clubs_count: string;
  }>(
    `SELECT l.*,
            COUNT(c.id) FILTER (WHERE c.owner_user_id IS NOT NULL) AS real_users_count,
            COUNT(c.id) FILTER (WHERE c.owner_user_id IS NULL) AS available_clubs_count
     FROM leagues l
     LEFT JOIN clubs c ON c.league_id = l.id
     GROUP BY l.id
     ORDER BY l.id ASC`
  );

  const seasonRes = await query<{
    id: number;
    season_number: number;
    status: string;
    transfer_window: string;
    started_at: Date | null;
  }>(`SELECT id, season_number, status, transfer_window, started_at FROM seasons ORDER BY season_number DESC LIMIT 1`);

  res.json({
    season: seasonRes.rows[0] || { season_number: 1, status: "upcoming", transfer_window: "opening" },
    leagues: rows.rows.map((r) => ({
      id: r.id,
      code: r.code,
      nameFa: r.name_fa,
      nameOriginal: r.name_original,
      countryFa: r.country_fa,
      qualityTier: Number(r.quality_tier),
      capacity: r.capacity,
      minActiveUsers: r.min_active_users,
      isActive: r.is_active,
      realUsersCount: Number(r.real_users_count),
      availableClubsCount: Number(r.available_clubs_count),
      lastCheckedAt: r.last_checked_at,
    })),
  });
});

leaguesRouter.get("/:leagueId/standings", requireAuth, async (req, res) => {
  const leagueId = Number(req.params.leagueId);
  if (!Number.isInteger(leagueId) || leagueId <= 0) {
    res.status(400).json({ error: "شناسه لیگ نامعتبر است." });
    return;
  }

  const seasonRes = await query<{ id: number; season_number: number }>(
    `SELECT id, season_number FROM seasons ORDER BY season_number DESC LIMIT 1`
  );
  const season = seasonRes.rows[0];
  if (!season) {
    res.json({ seasonNumber: 1, standings: [] });
    return;
  }

  const standingsRes = await query(
    `SELECT ls.club_id, c.name_fa, c.name_original, c.short_code,
            u.display_name AS manager_name,
            ls.played, ls.wins, ls.draws, ls.losses, ls.gf, ls.ga, ls.gd, ls.pts
     FROM league_standings ls
     JOIN clubs c ON c.id = ls.club_id
     LEFT JOIN users u ON u.id = c.owner_user_id
     WHERE ls.season_id = $1 AND ls.league_id = $2
     ORDER BY ls.pts DESC, ls.gd DESC, ls.gf DESC, c.name_fa ASC`,
    [season.id, leagueId]
  );

  // If league hasn't activated yet, show clubs with 0 stats cleanly
  if (standingsRes.rows.length === 0) {
    const clubsRes = await query(
      `SELECT c.id AS club_id, c.name_fa, c.name_original, c.short_code, u.display_name AS manager_name,
              0 AS played, 0 AS wins, 0 AS draws, 0 AS losses, 0 AS gf, 0 AS ga, 0 AS gd, 0 AS pts
       FROM clubs c
       LEFT JOIN users u ON u.id = c.owner_user_id
       WHERE c.league_id = $1
       ORDER BY c.id ASC`,
      [leagueId]
    );
    res.json({ seasonNumber: season.season_number, standings: clubsRes.rows });
    return;
  }

  res.json({ seasonNumber: season.season_number, standings: standingsRes.rows });
});

leaguesRouter.get("/knockout/current", requireAuth, async (_req, res) => {
  const seasonRes = await query<{ id: number; season_number: number }>(
    `SELECT id, season_number FROM seasons ORDER BY season_number DESC LIMIT 1`
  );
  const season = seasonRes.rows[0];
  if (!season || season.season_number < 2) {
    res.json({
      available: false,
      seasonNumber: season?.season_number || 1,
      messageFa: "رقابت حذفی مشترک ۳۰ تیم برتر از فصل دوم به بعد (با حضور ۳ تیم برتر هر لیگ) آغاز می‌شود.",
      brackets: [],
    });
    return;
  }

  const brackets = await query(
    `SELECT kb.*, hc.name_fa AS home_name_fa, ac.name_fa AS away_name_fa, wc.name_fa AS winner_name_fa,
            m.status AS match_status, m.reveal_at, m.home_score, m.away_score
     FROM knockout_brackets kb
     LEFT JOIN clubs hc ON hc.id = kb.home_club_id
     LEFT JOIN clubs ac ON ac.id = kb.away_club_id
     LEFT JOIN clubs wc ON wc.id = kb.winner_club_id
     LEFT JOIN matches m ON m.id = kb.match_id
     WHERE kb.season_id = $1
     ORDER BY kb.round_name ASC, kb.bracket_slot ASC`,
    [season.id]
  );

  // Mask scores during 3-minute 'in_progress' reveal lock
  const safeRows = brackets.rows.map((r) => {
    const locked =
      r.match_status === "in_progress" && r.reveal_at && new Date(r.reveal_at) > new Date();
    return {
      ...r,
      home_score: locked ? null : r.home_score,
      away_score: locked ? null : r.away_score,
      revealLocked: Boolean(locked),
    };
  });

  res.json({
    available: true,
    seasonNumber: season.season_number,
    brackets: safeRows,
  });
});

leaguesRouter.post("/admin/check-activation", requireAuth, requireAdmin, async (_req, res) => {
  const summary = await runFridayLeagueActivationCheck();
  res.json({ message: "بررسی وضعیت فعال‌سازی ۱۰ لیگ انجام شد.", summary });
});

leaguesRouter.post("/admin/advance-season", requireAuth, requireAdmin, async (_req, res) => {
  const sRes = await query<{ id: number }>(`SELECT id FROM seasons WHERE status IN ('upcoming', 'active') ORDER BY season_number DESC LIMIT 1`);
  const curId = sRes.rows[0]?.id;
  if (!curId) {
    res.status(400).json({ error: "فصل فعالی یافت نشد." });
    return;
  }
  const nextSeasonId = await finalizeSeasonAndStartNext(curId);
  const knockoutCount = await generateJointKnockoutBracket(nextSeasonId, curId);
  res.json({
    message: "فصل قبلی آرشیو شد و فصل جدید آغاز گردید.",
    nextSeasonId,
    knockoutQualifiedClubs: knockoutCount,
  });
});
