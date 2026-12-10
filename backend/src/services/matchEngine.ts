import { pool } from "../db";
import { getTodayJalali, toPersianDigits } from "../utils/jalali";

// Exact 5 tactics allowed (Section 10)
export type TacticCode =
  | "attacking"
  | "defensive"
  | "balanced"
  | "counter_attack"
  | "high_press";

export interface LineupSlotInput {
  playerId: string;
  slotPosition: "GK" | "DF" | "MF" | "FW";
  x: number;
  y: number;
}

export interface TeamMatchLineup {
  formation: string;
  tactic: TacticCode;
  penaltyTakerId?: string;
  freeKickTakerId?: string;
  starters: LineupSlotInput[];
  benchIds: string[]; // up to 7 bench players
}

interface PlayerRow {
  id: string;
  name_fa: string;
  primary_position: "GK" | "DF" | "MF" | "FW";
  ovr: number;
  shooting: number;
  passing: number;
  energy: number;
  injury_status: string;
}

// Section 11 exact weights: 70% players+tactic, 15% stadium+fans, 10% luck, 5% energy
const TACTIC_MATCHUP: Record<TacticCode, Record<TacticCode, number>> = {
  attacking: {
    attacking: 0,
    defensive: -3,
    balanced: 2,
    counter_attack: -4,
    high_press: 3,
  },
  defensive: {
    attacking: 3,
    defensive: 0,
    balanced: -1,
    counter_attack: 1,
    high_press: -2,
  },
  balanced: {
    attacking: -2,
    defensive: 1,
    balanced: 0,
    counter_attack: 1,
    high_press: 0,
  },
  counter_attack: {
    attacking: 4,
    defensive: -1,
    balanced: -1,
    counter_attack: 0,
    high_press: 2,
  },
  high_press: {
    attacking: -3,
    defensive: 2,
    balanced: 0,
    counter_attack: -2,
    high_press: 0,
  },
};

function seededRandom(seed: string): () => number {
  let h = 2166136261 >>> 0;
  for (let i = 0; i < seed.length; i++) {
    h ^= seed.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return () => {
    h += 0x6d2b79f5;
    let t = Math.imul(h ^ (h >>> 15), 1 | h);
    t ^= t + Math.imul(t ^ (t >>> 7), 61 | t);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function evaluateTeamStrength(
  players: PlayerRow[],
  lineup: TeamMatchLineup | null,
  opponentTactic: TacticCode
): {
  tacticalStrength: number;
  avgEnergy: number;
  starters: PlayerRow[];
  bench: PlayerRow[];
  captainId: string | null;
  tactic: TacticCode;
} {
  const activeHealthy = players.filter((p) => p.injury_status === "healthy");
  const poolList = activeHealthy.length > 0 ? activeHealthy : players;
  const byId = new Map(poolList.map((p) => [p.id, p]));
  const tactic: TacticCode = lineup?.tactic || "balanced";

  let starters: PlayerRow[] = [];
  let effectiveSum = 0;

  if (lineup && lineup.starters.length > 0) {
    for (const slot of lineup.starters.slice(0, 11)) {
      const p = byId.get(slot.playerId);
      if (p) {
        starters.push(p);
        // Out-of-position penalty (Section 10)
        const penalty = p.primary_position === slot.slotPosition ? 1.0 : 0.84;
        effectiveSum += p.ovr * penalty;
      }
    }
  }

  if (starters.length === 0) {
    starters = [...poolList].sort((a, b) => b.ovr - a.ovr).slice(0, Math.min(11, poolList.length));
    effectiveSum = starters.reduce((acc, p) => acc + p.ovr, 0);
  }

  const starterSet = new Set(starters.map((s) => s.id));
  const bench = (lineup?.benchIds || [])
    .map((id) => byId.get(id))
    .filter((p): p is PlayerRow => Boolean(p && !starterSet.has(p.id)))
    .slice(0, 7);

  const avgOvr = starters.length > 0 ? effectiveSum / starters.length : 55;
  const avgEnergy =
    starters.length > 0
      ? starters.reduce((acc, p) => acc + p.energy, 0) / starters.length
      : 75;
  const tacticBonus = TACTIC_MATCHUP[tactic][opponentTactic] || 0;
  // Automatic captain selection: highest OVR starter (Section 10)
  const captain = [...starters].sort((a, b) => b.ovr - a.ovr)[0] || null;

  return {
    tacticalStrength: avgOvr + tacticBonus,
    avgEnergy,
    starters,
    bench,
    captainId: captain?.id || null,
    tactic,
  };
}

/**
 * Simulates a match ONCE on the authoritative server and locks reveal for 3 minutes.
 */
export async function simulateMatchOnce(matchId: string): Promise<void> {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const mRes = await client.query<{
      id: string;
      season_id: number;
      league_id: number | null;
      match_type: "league" | "knockout" | "friendly";
      home_club_id: number;
      away_club_id: number;
      status: string;
      home_lineup_json: TeamMatchLineup | null;
      away_lineup_json: TeamMatchLineup | null;
    }>(`SELECT * FROM matches WHERE id = $1 FOR UPDATE`, [matchId]);

    const match = mRes.rows[0];
    if (!match || match.status !== "scheduled") {
      await client.query("ROLLBACK");
      return;
    }

    const clubsRes = await client.query<{
      id: number;
      name_fa: string;
      stadium_name: string;
      owner_user_id: string | null;
      stadium_level: number;
      stadium_capacity: number;
      fans_count: number;
      win_streak: number;
      loss_streak: number;
    }>(`SELECT * FROM clubs WHERE id IN ($1, $2)`, [match.home_club_id, match.away_club_id]);

    const homeClub = clubsRes.rows.find((c) => c.id === match.home_club_id);
    const awayClub = clubsRes.rows.find((c) => c.id === match.away_club_id);
    if (!homeClub || !awayClub) {
      await client.query("ROLLBACK");
      return;
    }

    const homePlayersRes = await client.query<PlayerRow>(
      `SELECT id, name_fa, primary_position, ovr, shooting, passing, energy, injury_status
       FROM players WHERE club_id = $1 AND is_retired = FALSE`,
      [homeClub.id]
    );
    const awayPlayersRes = await client.query<PlayerRow>(
      `SELECT id, name_fa, primary_position, ovr, shooting, passing, energy, injury_status
       FROM players WHERE club_id = $1 AND is_retired = FALSE`,
      [awayClub.id]
    );

    const homeTactic = match.home_lineup_json?.tactic || "balanced";
    const awayTactic = match.away_lineup_json?.tactic || "balanced";

    const homeEval = evaluateTeamStrength(homePlayersRes.rows, match.home_lineup_json, awayTactic);
    const awayEval = evaluateTeamStrength(awayPlayersRes.rows, match.away_lineup_json, homeTactic);

    const rng = seededRandom(`${match.id}_${homeClub.id}_${awayClub.id}`);

    const stadiumScoreHome = Math.min(100, 50 + homeClub.stadium_level * 4 + homeClub.fans_count / 1500);
    const stadiumScoreAway = Math.min(100, 42 + awayClub.fans_count / 2000);

    const luckHome = 45 + rng() * 55;
    const luckAway = 45 + rng() * 55;

    // Exact 70% strength+tactic, 15% stadium+fans, 10% luck, 5% energy
    const homeComposite =
      homeEval.tacticalStrength * 0.70 +
      stadiumScoreHome * 0.15 +
      luckHome * 0.10 +
      homeEval.avgEnergy * 0.05;
    const awayComposite =
      awayEval.tacticalStrength * 0.70 +
      stadiumScoreAway * 0.15 +
      luckAway * 0.10 +
      awayEval.avgEnergy * 0.05;

    const diff = homeComposite - awayComposite;
    const homeExpectedGoals = Math.max(0.25, Math.min(4.2, 1.35 + diff * 0.065 + (rng() - 0.5) * 0.9));
    const awayExpectedGoals = Math.max(0.2, Math.min(4.0, 1.15 - diff * 0.065 + (rng() - 0.5) * 0.9));

    let homeScore = Math.max(0, Math.round(homeExpectedGoals));
    let awayScore = Math.max(0, Math.round(awayExpectedGoals));

    // Knockout matches cannot end in a draw (decided via penalties if tied)
    let penaltyWinner: "home" | "away" | null = null;
    if (match.match_type === "knockout" && homeScore === awayScore) {
      penaltyWinner = homeComposite >= awayComposite ? "home" : "away";
      if (penaltyWinner === "home") homeScore += 1;
      else awayScore += 1;
    }

    const pickScorer = (starters: PlayerRow[]): PlayerRow | null => {
      if (starters.length === 0) return null;
      const weighted = starters.map((p) => ({
        p,
        w: p.primary_position === "FW" ? 5 : p.primary_position === "MF" ? 3 : 1,
      }));
      const total = weighted.reduce((a, b) => a + b.w, 0);
      let roll = rng() * total;
      for (const item of weighted) {
        roll -= item.w;
        if (roll <= 0) return item.p;
      }
      return starters[0];
    };

    const scorers: Array<{ minute: number; team: "home" | "away"; playerName: string }> = [];
    for (let i = 0; i < homeScore; i++) {
      const s = pickScorer(homeEval.starters);
      if (s) scorers.push({ minute: 5 + Math.floor(rng() * 85), team: "home", playerName: s.name_fa });
    }
    for (let i = 0; i < awayScore; i++) {
      const s = pickScorer(awayEval.starters);
      if (s) scorers.push({ minute: 5 + Math.floor(rng() * 85), team: "away", playerName: s.name_fa });
    }
    scorers.sort((a, b) => a.minute - b.minute);

    // Max 5 automatic substitutions per team (Section 10)
    const substitutions: Array<{ minute: number; team: "home" | "away"; outName: string; inName: string }> = [];
    const autoSubCountHome = Math.min(5, homeEval.bench.length, homeEval.starters.length);
    for (let i = 0; i < autoSubCountHome; i++) {
      const outP = homeEval.starters[homeEval.starters.length - 1 - i];
      const inP = homeEval.bench[i];
      if (outP && inP) {
        substitutions.push({
          minute: 58 + i * 6,
          team: "home",
          outName: outP.name_fa,
          inName: inP.name_fa,
        });
      }
    }
    const autoSubCountAway = Math.min(5, awayEval.bench.length, awayEval.starters.length);
    for (let i = 0; i < autoSubCountAway; i++) {
      const outP = awayEval.starters[awayEval.starters.length - 1 - i];
      const inP = awayEval.bench[i];
      if (outP && inP) {
        substitutions.push({
          minute: 60 + i * 6,
          team: "away",
          outName: outP.name_fa,
          inName: inP.name_fa,
        });
      }
    }
    substitutions.sort((a, b) => a.minute - b.minute);

    const report = {
      homeClubName: homeClub.name_fa,
      awayClubName: awayClub.name_fa,
      homeScore,
      awayScore,
      decidedOnPenalties: penaltyWinner !== null,
      scorers,
      substitutions,
      homeCaptainId: homeEval.captainId,
      awayCaptainId: awayEval.captainId,
      homeTactic,
      awayTactic,
    };

    // Status becomes 'in_progress' for 3 minutes hiding score & events
    await client.query(
      `UPDATE matches
       SET status = 'in_progress',
           computed_at = NOW(),
           reveal_at = NOW() + INTERVAL '3 minutes',
           home_score = $2,
           away_score = $3,
           report_json = $4::jsonb
       WHERE id = $1`,
      [match.id, homeScore, awayScore, JSON.stringify(report)]
    );

    // Decrease energy of starters; extra drop if energy already below 70 (consecutive matches)
    for (const starter of [...homeEval.starters, ...awayEval.starters]) {
      const drop = starter.energy < 70 ? 18 : 13;
      await client.query(
        `UPDATE players SET energy = GREATEST(10, energy - $2), updated_at = NOW() WHERE id = $1`,
        [starter.id, drop]
      );
    }

    // Update standings if league match
    if (match.match_type === "league" && match.league_id) {
      const hWin = homeScore > awayScore ? 1 : 0;
      const draw = homeScore === awayScore ? 1 : 0;
      const aWin = awayScore > homeScore ? 1 : 0;

      await client.query(
        `UPDATE league_standings
         SET played = played + 1,
             wins = wins + $3,
             draws = draws + $4,
             losses = losses + $5,
             gf = gf + $6,
             ga = ga + $7,
             gd = gd + ($6 - $7),
             pts = pts + ($3 * 3 + $4)
         WHERE season_id = $1 AND club_id = $2`,
        [match.season_id, homeClub.id, hWin, draw, aWin, homeScore, awayScore]
      );

      await client.query(
        `UPDATE league_standings
         SET played = played + 1,
             wins = wins + $3,
             draws = draws + $4,
             losses = losses + $5,
             gf = gf + $6,
             ga = ga + $7,
             gd = gd + ($6 - $7),
             pts = pts + ($3 * 3 + $4)
         WHERE season_id = $1 AND club_id = $2`,
        [match.season_id, awayClub.id, aWin, draw, hWin, awayScore, homeScore]
      );
    }

    // Ticket sales, win/draw FC Token payouts (0 for loss), fan streaks & club news
    const cfgRes = await client.query<{ key: string; value_num: string }>(`SELECT key, value_num FROM economy_config`);
    const cfg = new Map(cfgRes.rows.map((r) => [r.key, Number(r.value_num)]));
    const winReward = match.match_type === "friendly" ? cfg.get("friendly_win_reward") || 500 : cfg.get("win_reward") || 1200;
    const drawReward = cfg.get("draw_reward") || 450;

    const ticketIncome = Math.round(Math.min(homeClub.stadium_capacity, homeClub.fans_count) * 0.04);
    const todayJalali = getTodayJalali();

    const applyClubOutcome = async (
      club: typeof homeClub,
      scored: number,
      conceded: number,
      isHome: boolean
    ) => {
      const won = scored > conceded;
      const drew = scored === conceded;
      const lost = scored < conceded;

      const newWinStreak = won ? club.win_streak + 1 : 0;
      const newLossStreak = lost ? club.loss_streak + 1 : 0;
      const fansDelta = won && newWinStreak >= 2 ? 120 : lost && newLossStreak >= 2 ? -100 : 0;
      const moodDelta = won ? 5 : lost ? -7 : 1;

      await client.query(
        `UPDATE clubs
         SET fans_count = LEAST(80000, GREATEST(2000, fans_count + $2)),
             fans_mood = LEAST(100, GREATEST(0, fans_mood + $3)),
             win_streak = $4,
             loss_streak = $5,
             updated_at = NOW()
         WHERE id = $1`,
        [club.id, fansDelta, moodDelta, newWinStreak, newLossStreak]
      );

      if (club.owner_user_id) {
        const reward = (won ? winReward : drew ? drawReward : 0) + (isHome ? ticketIncome : 0);
        await client.query(
          `UPDATE users
           SET career_matches = career_matches + 1,
               career_wins = career_wins + $2,
               career_draws = career_draws + $3,
               career_losses = career_losses + $4,
               global_rank_score = global_rank_score + $5,
               fc_token_balance = fc_token_balance + $6,
               updated_at = NOW()
           WHERE id = $1`,
          [club.owner_user_id, won ? 1 : 0, drew ? 1 : 0, lost ? 1 : 0, won ? 3 : drew ? 1 : 0, reward]
        );
        if (reward > 0) {
          const balRes = await client.query<{ fc_token_balance: string }>(
            `SELECT fc_token_balance FROM users WHERE id = $1`,
            [club.owner_user_id]
          );
          await client.query(
            `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, reference_id, description_fa, jalali_date)
             VALUES ($1, $2, $3, 'match_income', $4, $5, $6)`,
            [
              club.owner_user_id,
              reward,
              Number(balRes.rows[0]?.fc_token_balance || reward),
              match.id,
              `درآمد مسابقه ${homeClub.name_fa} و ${awayClub.name_fa}`,
              todayJalali,
            ]
          );
        }
      }

      if (lost && newLossStreak >= 3) {
        await client.query(
          `INSERT INTO news_items (news_type, club_id, title_fa, body, source_name, published_jalali)
           VALUES ('club', $1, $2, $3, 'گزارش باشگاه', $4)`,
          [
            club.id,
            `نارضایتی شدید هواداران ${club.name_fa} و درخواست تغییر کادر فنی`,
            `پس از ${toPersianDigits(newLossStreak)} شکست متوالی، هواداران باشگاه ${club.name_fa} خواستار اصلاح تاکتیک‌ها یا برکناری مربی شده‌اند.`,
            todayJalali,
          ]
        );
      }
    };

    await applyClubOutcome(homeClub, homeScore, awayScore, true);
    await applyClubOutcome(awayClub, awayScore, homeScore, false);

    await client.query(
      `INSERT INTO news_items (news_type, club_id, title_fa, body, source_name, published_jalali)
       VALUES ('club', $1, $2, $3, 'گزارش مسابقه', $4)`,
      [
        homeClub.id,
        `نتیجه بازی ${homeClub.name_fa} ${toPersianDigits(homeScore)} - ${toPersianDigits(awayScore)} ${awayClub.name_fa}`,
        `مسابقه در ${homeClub.stadium_name} برگزار شد و گزارش کامل پس از اتمام قفل ۳ دقیقه‌ای قابل مشاهده است.`,
        todayJalali,
      ]
    );

    await client.query("COMMIT");
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[MatchEngine] Error simulating match:", err);
  } finally {
    client.release();
  }
}

/**
 * Generates Season 2+ Joint Inter-League Knockout Bracket (up to 30 teams: top 3 per league).
 * Properly awards 2 seeded byes so 14 Round-1 matches + 2 byes = 16 teams in Round of 16.
 */
export async function generateJointKnockoutBracket(seasonId: number, prevSeasonId: number): Promise<number> {
  const topTeamsRes = await pool.query<{ club_id: number; pts: number; gd: number }>(
    `SELECT DISTINCT ON (league_id, club_id) club_id, pts, gd
     FROM (
       SELECT league_id, club_id, pts, gd,
              ROW_NUMBER() OVER (PARTITION BY league_id ORDER BY pts DESC, gd DESC, gf DESC) AS rn
       FROM league_standings
       WHERE season_id = $1
     ) ranked
     WHERE rn <= 3
     ORDER BY league_id, club_id`,
    [prevSeasonId]
  );

  const qualifiers = topTeamsRes.rows
    .sort((a, b) => b.pts - a.pts || b.gd - a.gd)
    .slice(0, 30);

  if (qualifiers.length < 2) return 0;

  // Compute nearest bracket power of 2 >= qualifiers.length (e.g. 32 for 30 teams -> 2 byes)
  let bracketSize = 2;
  while (bracketSize < qualifiers.length) bracketSize *= 2;
  const byeCount = bracketSize - qualifiers.length;

  let slot = 1;
  // Top seeded teams receive formal round-1 byes per tournament rules
  for (let i = 0; i < byeCount; i++) {
    await pool.query(
      `INSERT INTO knockout_brackets (season_id, round_name, bracket_slot, home_club_id, winner_club_id, is_bye)
       VALUES ($1, 'round_1', $2, $3, $3, TRUE)`,
      [seasonId, slot++, qualifiers[i].club_id]
    );
  }

  const remaining = qualifiers.slice(byeCount);
  const todayJalali = getTodayJalali();
  const kickoff = new Date(Date.now() + 24 * 60 * 60 * 1000);
  kickoff.setUTCHours(18, 30, 0, 0); // 22:00 IRST (UTC+3:30)

  for (let i = 0; i + 1 < remaining.length; i += 2) {
    const home = remaining[i];
    const away = remaining[i + 1];
    const mRes = await pool.query<{ id: string }>(
      `INSERT INTO matches (season_id, match_type, round_number, home_club_id, away_club_id, scheduled_at, kickoff_jalali, kickoff_irst)
       VALUES ($1, 'knockout', 1, $2, $3, $4, $5, '۲۲:۰۰')
       RETURNING id`,
      [seasonId, home.club_id, away.club_id, kickoff.toISOString(), todayJalali]
    );
    await pool.query(
      `INSERT INTO knockout_brackets (season_id, round_name, bracket_slot, home_club_id, away_club_id, match_id, is_bye)
       VALUES ($1, 'round_1', $2, $3, $4, $5, FALSE)`,
      [seasonId, slot++, home.club_id, away.club_id, mRes.rows[0].id]
    );
  }

  return qualifiers.length;
}
