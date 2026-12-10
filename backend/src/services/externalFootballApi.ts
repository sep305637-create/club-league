import { config } from "../config";
import { pool } from "../db";
import { computePlayerPower, PlayerPosition } from "./powerModel";

export interface ExternalSyncResult {
  configured: boolean;
  syncedPlayers: number;
  unverifiedPlayersRemaining: number;
  messageFa: string;
}

function mapPosition(rawPos: string | undefined): PlayerPosition {
  const p = (rawPos || "").toLowerCase();
  if (p.includes("goal")) return "GK";
  if (p.includes("def")) return "DF";
  if (p.includes("mid")) return "MF";
  return "FW";
}

/**
 * Sync real players from API-Football (if FOOTBALL_API_KEY is configured in server secrets).
 * Strictly refuses to invent fake players if API access is missing or fails.
 */
export async function syncRealPlayersForClub(clubId: number): Promise<ExternalSyncResult> {
  const countRes = await pool.query<{ unverified_count: string }>(
    `SELECT COUNT(*) AS unverified_count FROM players WHERE club_id = $1 AND verification_status = 'unverified'`,
    [clubId]
  );
  const unverifiedCount = Number(countRes.rows[0]?.unverified_count || 0);

  if (!config.footballApiKey) {
    return {
      configured: false,
      syncedPlayers: 0,
      unverifiedPlayersRemaining: unverifiedCount,
      messageFa:
        "کلید سرویس خارجی داده‌های واقعی فوتبال (FOOTBALL_API_KEY) در تنظیمات سرور ثبت نشده است. هیچ بازیکن ساختگی ایجاد نمی‌شود.",
    };
  }

  const clubRes = await pool.query<{
    id: number;
    name_original: string;
    quality_tier: string;
  }>(
    `SELECT c.id, c.name_original, l.quality_tier
     FROM clubs c JOIN leagues l ON l.id = c.league_id
     WHERE c.id = $1`,
    [clubId]
  );
  const club = clubRes.rows[0];
  if (!club) {
    return {
      configured: true,
      syncedPlayers: 0,
      unverifiedPlayersRemaining: unverifiedCount,
      messageFa: "باشگاه موردنظر یافت نشد.",
    };
  }

  try {
    const teamSearchRes = await fetch(
      `${config.footballApiBaseUrl}/teams?search=${encodeURIComponent(club.name_original)}`,
      { headers: { "x-apisports-key": config.footballApiKey } }
    );
    if (!teamSearchRes.ok) {
      return {
        configured: true,
        syncedPlayers: 0,
        unverifiedPlayersRemaining: unverifiedCount,
        messageFa: `خطا در ارتباط با API واقعی فوتبال (کد ${teamSearchRes.status}).`,
      };
    }

    const teamJson = (await teamSearchRes.json()) as {
      response?: Array<{ team?: { id?: number; name?: string } }>;
    };
    const apiTeamId = teamJson.response?.[0]?.team?.id;
    if (!apiTeamId) {
      return {
        configured: true,
        syncedPlayers: 0,
        unverifiedPlayersRemaining: unverifiedCount,
        messageFa: `باشگاه ${club.name_original} در پاسخ سرویس خارجی پیدا نشد.`,
      };
    }

    const playersRes = await fetch(
      `${config.footballApiBaseUrl}/players?team=${apiTeamId}&season=2025`,
      { headers: { "x-apisports-key": config.footballApiKey } }
    );
    if (!playersRes.ok) {
      return {
        configured: true,
        syncedPlayers: 0,
        unverifiedPlayersRemaining: unverifiedCount,
        messageFa: `دریافت فهرست بازیکنان واقعی ناموفق بود (کد ${playersRes.status}).`,
      };
    }

    const playersJson = (await playersRes.json()) as {
      response?: Array<{
        player?: {
          id?: number;
          name?: string;
          age?: number;
          birth?: { date?: string };
          nationality?: string;
          injured?: boolean;
        };
        statistics?: Array<{
          games?: { position?: string; rating?: string | null; appearences?: number };
          goals?: { total?: number; assists?: number };
        }>;
      }>;
    };

    const items = (playersJson.response || []).slice(0, 20);
    let synced = 0;

    for (const item of items) {
      const p = item.player;
      const stat = item.statistics?.[0];
      if (!p?.id || !p.name) continue;
      const age = Math.max(17, Math.min(41, p.age || 24));
      const pos = mapPosition(stat?.games?.position);
      const ratingNum = Number(stat?.games?.rating || 6.6);
      const recentSeasons = Math.min(92, 62 + (stat?.games?.appearences || 10) * 0.6);

      const power = computePlayerPower({
        recentMatchRating: Number.isFinite(ratingNum) && ratingNum > 0 ? ratingNum : 6.5,
        recentSeasonsScore: recentSeasons,
        leagueQualityTier: Number(club.quality_tier || 0.85),
        age,
        position: pos,
        currentReadiness: p.injured ? 65 : 88,
        reputationScore: Math.min(88, 60 + (stat?.goals?.total || 0) * 2),
      });

      await pool.query(
        `INSERT INTO players (
           club_id, external_api_id, name_fa, name_original, birth_date, age,
           nationality_fa, primary_position, ovr, pace, shooting, passing,
           defending, physical, dribbling, goalkeeping,
           verification_status, data_season, performance_history,
           injury_status, injury_matches_remaining, market_value_min, market_value_max, last_synced_at
         ) VALUES (
           $1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16,
           'verified', '2025-2026', $17::jsonb, $18, $19, $20, $21, NOW()
         )
         ON CONFLICT (external_api_id) DO UPDATE SET
           club_id = EXCLUDED.club_id,
           age = EXCLUDED.age,
           ovr = EXCLUDED.ovr,
           pace = EXCLUDED.pace,
           shooting = EXCLUDED.shooting,
           passing = EXCLUDED.passing,
           defending = EXCLUDED.defending,
           physical = EXCLUDED.physical,
           dribbling = EXCLUDED.dribbling,
           goalkeeping = EXCLUDED.goalkeeping,
           verification_status = 'verified',
           last_synced_at = NOW(),
           updated_at = NOW()`,
        [
          club.id,
          p.id,
          p.name,
          p.name,
          p.birth?.date || null,
          age,
          p.nationality || "بین‌المللی",
          pos,
          power.ovr,
          power.pace,
          power.shooting,
          power.passing,
          power.defending,
          power.physical,
          power.dribbling,
          power.goalkeeping,
          JSON.stringify([
            {
              season: "2025-2026",
              rating: stat?.games?.rating || null,
              appearances: stat?.games?.appearences || 0,
              goals: stat?.goals?.total || 0,
              assists: stat?.goals?.assists || 0,
            },
          ]),
          p.injured ? "minor" : "healthy",
          p.injured ? 2 : 0,
          power.marketValueMin,
          power.marketValueMax,
        ]
      );
      synced++;
    }

    return {
      configured: true,
      syncedPlayers: synced,
      unverifiedPlayersRemaining: 0,
      messageFa: `${synced} بازیکن واقعی از منبع معتبر همگام‌سازی و امتیازدهی شدند.`,
    };
  } catch {
    return {
      configured: true,
      syncedPlayers: 0,
      unverifiedPlayersRemaining: unverifiedCount,
      messageFa: "خطا در برقراری ارتباط با سرویس داده‌های واقعی فوتبال.",
    };
  }
}
