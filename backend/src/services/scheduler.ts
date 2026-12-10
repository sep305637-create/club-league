import { pool } from "../db";
import { getIranNow, getTodayJalali, gregorianToJalali, toPersianDigits } from "../utils/jalali";
import { simulateMatchOnce } from "./matchEngine";
import { applySeasonalAgeProgression } from "./powerModel";

// League match schedule in IRST (Section 12)
// Sat 12:00, Sun 16:00, Mon 18:00, Tue 20:00, Wed 13:00, Thu 17:00
const IRST_MATCH_HOURS: Record<number, { hour: number; minute: number; label: string }> = {
  6: { hour: 12, minute: 0, label: "۱۲:۰۰" }, // Saturday
  0: { hour: 16, minute: 0, label: "۱۶:۰۰" }, // Sunday
  1: { hour: 18, minute: 0, label: "۱۸:۰۰" }, // Monday
  2: { hour: 20, minute: 0, label: "۲۰:۰۰" }, // Tuesday
  3: { hour: 13, minute: 0, label: "۱۳:۰۰" }, // Wednesday
  4: { hour: 17, minute: 0, label: "۱۷:۰۰" }, // Thursday
};

/**
 * Generates single round-robin (13 rounds) for 14 clubs across a 2-week season (Section 13).
 */
export async function scheduleLeagueRoundRobin(seasonId: number, leagueId: number): Promise<void> {
  const clubsRes = await pool.query<{ id: number }>(
    `SELECT id FROM clubs WHERE league_id = $1 ORDER BY id ASC LIMIT 14`,
    [leagueId]
  );
  const clubIds = clubsRes.rows.map((r) => r.id);
  if (clubIds.length < 2) return;

  for (const cid of clubIds) {
    await pool.query(
      `INSERT INTO league_standings (season_id, league_id, club_id)
       VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`,
      [seasonId, leagueId, cid]
    );
  }

  const teamList = [...clubIds];
  if (teamList.length % 2 === 1) teamList.push(-1);
  const n = teamList.length;
  const totalRounds = n - 1; // 13 rounds for 14 teams

  const startDate = new Date();
  let dayOffset = 1;

  for (let round = 0; round < totalRounds; round++) {
    // Advance until Sat..Thu (skip Friday league match rest day; Friday 00:00 is activation check)
    let matchDate: Date;
    let slotInfo: { hour: number; minute: number; label: string } | undefined;
    while (true) {
      matchDate = new Date(startDate.getTime() + dayOffset * 24 * 60 * 60 * 1000);
      const tehran = new Date(matchDate.toLocaleString("en-US", { timeZone: "Asia/Tehran" }));
      const dow = tehran.getDay();
      if (IRST_MATCH_HOURS[dow]) {
        slotInfo = IRST_MATCH_HOURS[dow];
        // Convert IRST hour to UTC (-3:30)
        matchDate.setUTCHours(slotInfo.hour - 3, slotInfo.minute - 30, 0, 0);
        dayOffset++;
        break;
      }
      dayOffset++;
    }

    const [jy, jm, jd] = gregorianToJalali(
      matchDate.getUTCFullYear(),
      matchDate.getUTCMonth() + 1,
      matchDate.getUTCDate()
    );
    const jalaliStr = toPersianDigits(`${jy}/${String(jm).padStart(2, "0")}/${String(jd).padStart(2, "0")}`);

    for (let i = 0; i < n / 2; i++) {
      const home = teamList[i];
      const away = teamList[n - 1 - i];
      if (home !== -1 && away !== -1) {
        const swapHome = round % 2 === 1 && i === 0;
        await pool.query(
          `INSERT INTO matches (season_id, league_id, match_type, round_number, home_club_id, away_club_id, scheduled_at, kickoff_jalali, kickoff_irst)
           VALUES ($1, $2, 'league', $3, $4, $5, $6, $7, $8)`,
          [
            seasonId,
            leagueId,
            round + 1,
            swapHome ? away : home,
            swapHome ? home : away,
            matchDate.toISOString(),
            jalaliStr,
            slotInfo.label,
          ]
        );
      }
    }

    // Circle method rotation
    const fixed = teamList[0];
    const tail = teamList.slice(1);
    tail.unshift(tail.pop()!);
    teamList.splice(0, teamList.length, fixed, ...tail);
  }
}

/**
 * Weekly Friday 00:00 IRST activation check across all 10 leagues simultaneously (Section 3).
 * Activates a league ONLY if >= 11 real users own clubs in that league; zero AI fill teams.
 */
export async function runFridayLeagueActivationCheck(): Promise<Array<{ leagueCode: string; active: boolean; realUsers: number }>> {
  const seasonRes = await pool.query<{ id: number }>(
    `SELECT id FROM seasons WHERE status IN ('upcoming', 'active') ORDER BY season_number DESC LIMIT 1`
  );
  const seasonId = seasonRes.rows[0]?.id || 1;

  const leaguesRes = await pool.query<{ id: number; code: string; is_active: boolean; min_active_users: number }>(
    `SELECT id, code, is_active, min_active_users FROM leagues ORDER BY id ASC`
  );

  const summary: Array<{ leagueCode: string; active: boolean; realUsers: number }> = [];

  for (const league of leaguesRes.rows) {
    const countRes = await pool.query<{ cnt: string }>(
      `SELECT COUNT(*) AS cnt FROM clubs WHERE league_id = $1 AND owner_user_id IS NOT NULL`,
      [league.id]
    );
    const realUsers = Number(countRes.rows[0]?.cnt || 0);
    const shouldActivate = realUsers >= league.min_active_users; // strict >= 11 (> 10)

    await pool.query(
      `UPDATE leagues SET is_active = $2, last_checked_at = NOW() WHERE id = $1`,
      [league.id, shouldActivate]
    );

    if (shouldActivate && !league.is_active) {
      const existingMatches = await pool.query<{ cnt: string }>(
        `SELECT COUNT(*) AS cnt FROM matches WHERE season_id = $1 AND league_id = $2`,
        [seasonId, league.id]
      );
      if (Number(existingMatches.rows[0]?.cnt || 0) === 0) {
        await scheduleLeagueRoundRobin(seasonId, league.id);
      }
    }

    summary.push({ leagueCode: league.code, active: shouldActivate, realUsers });
  }

  return summary;
}

/**
 * Finalizes completed 3-min reveal locks, simulates scheduled matches at kickoff,
 * expires loans & unrenewed contracts, and handles periodic energy recovery (+10% every 3h).
 */
export async function runSchedulerTick(): Promise<void> {
  try {
    // 1. Complete matches whose 3-minute reveal lock has elapsed
    await pool.query(
      `UPDATE matches SET status = 'completed'
       WHERE status = 'in_progress' AND reveal_at IS NOT NULL AND reveal_at <= NOW()`
    );

    // 2. Simulate due scheduled matches independently of users being online
    const dueMatches = await pool.query<{ id: string }>(
      `SELECT id FROM matches WHERE status = 'scheduled' AND scheduled_at <= NOW() LIMIT 20`
    );
    for (const m of dueMatches.rows) {
      await simulateMatchOnce(m.id);
    }

    // 3. Auto-return expired loans back to owner club (Section 18)
    const expiredLoans = await pool.query<{ id: string; player_id: string; owner_club_id: number }>(
      `SELECT id, player_id, owner_club_id FROM loans WHERE status = 'active' AND ends_at <= NOW()`
    );
    for (const loan of expiredLoans.rows) {
      await pool.query(`UPDATE loans SET status = 'returned' WHERE id = $1`, [loan.id]);
      await pool.query(`UPDATE players SET club_id = $2, updated_at = NOW() WHERE id = $1`, [
        loan.player_id,
        loan.owner_club_id,
      ]);
    }

    // 4. Move expired unrenewed contracts to Free Agents (Section 16)
    await pool.query(
      `UPDATE players
       SET club_id = NULL, is_free_agent = TRUE, contract_years = 0, updated_at = NOW()
       WHERE club_id IS NOT NULL AND contract_expires_at IS NOT NULL AND contract_expires_at <= NOW()`
    );

    // 5. Weekly Friday 00:00 IRST check (within first 5 minutes of Friday midnight)
    const iranNow = getIranNow();
    if (iranNow.getDay() === 5 && iranNow.getHours() === 0 && iranNow.getMinutes() < 5) {
      const recentlyChecked = await pool.query<{ cnt: string }>(
        `SELECT COUNT(*) AS cnt FROM leagues WHERE last_checked_at > NOW() - INTERVAL '1 hour'`
      );
      if (Number(recentlyChecked.rows[0]?.cnt || 0) === 0) {
        await runFridayLeagueActivationCheck();
      }
    }
  } catch (err) {
    console.error("[Scheduler] Tick error:", err);
  }
}

/**
 * Natural energy recovery: +10% every 3 hours (Section 9).
 */
export async function runEnergyRecoveryCycle(): Promise<void> {
  try {
    await pool.query(
      `UPDATE players
       SET energy = LEAST(100, energy + 10), updated_at = NOW()
       WHERE is_retired = FALSE AND injury_status = 'healthy' AND energy < 100`
    );
  } catch (err) {
    console.error("[Scheduler] Energy recovery error:", err);
  }
}

/**
 * Season end transition (Section 27):
 * - Archive champion + honors + manager history
 * - Progress player ages (retire age 41+)
 * - Detach users cleanly so they pick a club in the new season while keeping account history
 */
export async function finalizeSeasonAndStartNext(seasonId: number): Promise<number> {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const todayJalali = getTodayJalali();

    const sRes = await client.query<{ season_number: number }>(
      `SELECT season_number FROM seasons WHERE id = $1 FOR UPDATE`,
      [seasonId]
    );
    const curNum = sRes.rows[0]?.season_number || 1;

    const champRes = await client.query<{ league_id: number; club_id: number }>(
      `SELECT DISTINCT ON (league_id) league_id, club_id
       FROM league_standings
       WHERE season_id = $1
       ORDER BY league_id, pts DESC, gd DESC, gf DESC`,
      [seasonId]
    );

    const rewardRes = await client.query<{ value_num: string }>(
      `SELECT value_num FROM economy_config WHERE key = 'league_champion_reward'`
    );
    const champReward = Number(rewardRes.rows[0]?.value_num || 25000);

    for (const row of champRes.rows) {
      await client.query(
        `UPDATE clubs
         SET honors_json = honors_json || $2::jsonb, updated_at = NOW()
         WHERE id = $1`,
        [row.club_id, JSON.stringify([{ season: curNum, title: "قهرمان لیگ" }])]
      );
      const ownerRes = await client.query<{ owner_user_id: string | null }>(
        `SELECT owner_user_id FROM clubs WHERE id = $1`,
        [row.club_id]
      );
      const ownerId = ownerRes.rows[0]?.owner_user_id;
      if (ownerId) {
        await client.query(
          `UPDATE users
           SET career_titles = career_titles + 1,
               fc_token_balance = fc_token_balance + $2,
               updated_at = NOW()
           WHERE id = $1`,
          [ownerId, champReward]
        );
      }
    }

    // Age progression & retirement after age 41 season (Section 7)
    const playersRes = await client.query<{ id: string; age: number; ovr: number }>(
      `SELECT id, age, ovr FROM players WHERE is_retired = FALSE`
    );
    for (const p of playersRes.rows) {
      const next = applySeasonalAgeProgression(p.age, p.ovr);
      await client.query(
        `UPDATE players SET age = $2, ovr = $3, is_retired = $4, club_id = CASE WHEN $4 THEN NULL ELSE club_id END WHERE id = $1`,
        [p.id, next.nextAge, next.nextOvr, next.retired]
      );
    }

    // Record end of season for current managers & detach clubs for fresh season selection
    await client.query(
      `UPDATE club_manager_history SET left_jalali = $1, end_reason = 'season_end' WHERE season_number = $2 AND left_jalali IS NULL`,
      [todayJalali, curNum]
    );
    await client.query(`UPDATE clubs SET owner_user_id = NULL, win_streak = 0, loss_streak = 0`);
    await client.query(`UPDATE seasons SET status = 'archived', ends_at = NOW() WHERE id = $1`, [seasonId]);

    const nextSeasonNum = curNum + 1;
    const nextRes = await client.query<{ id: number }>(
      `INSERT INTO seasons (season_number, status, transfer_window, started_at)
       VALUES ($1, 'active', 'opening', NOW())
       RETURNING id`,
      [nextSeasonNum]
    );
    await client.query("COMMIT");
    return nextRes.rows[0].id;
  } catch (err) {
    await client.query("ROLLBACK");
    throw err;
  } finally {
    client.release();
  }
}

export function startBackgroundSchedulers(): void {
  setInterval(() => {
    void runSchedulerTick();
  }, 60 * 1000);
  setInterval(() => {
    void runEnergyRecoveryCycle();
  }, 3 * 60 * 60 * 1000);
}
