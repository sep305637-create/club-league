export type PlayerPosition = "GK" | "DF" | "MF" | "FW";

export interface PowerInput {
  recentMatchRating: number; // 0..10 real performance rating
  recentSeasonsScore: number; // 0..100 sustained multi-season score
  leagueQualityTier: number; // 0.70..1.00
  age: number; // 17..41
  position: PlayerPosition;
  currentReadiness: number; // 0..100 fitness/form status
  reputationScore: number; // 0..100 strictly capped so weak players never inflate
}

export interface PowerBreakdown {
  ovr: number;
  pace: number;
  shooting: number;
  passing: number;
  defending: number;
  physical: number;
  dribbling: number;
  goalkeeping: number;
  marketValueMin: number;
  marketValueMax: number;
}

function clamp(val: number, min: number, max: number): number {
  return Math.max(min, Math.min(max, Math.round(val)));
}

export function computeAgeFactor(age: number): number {
  if (age < 17) return 0.85;
  if (age <= 21) return 0.94;
  if (age <= 28) return 1.0;
  if (age <= 30) return 0.98;
  if (age <= 32) return 0.95; // flat window (no training gain at 31-32)
  // Decline starts at 33+ down to 41
  return Math.max(0.76, 0.95 - (age - 32) * 0.021);
}

/**
 * Deterministic cross-league player rating formula (Section 6).
 * Recent match performance + recent seasons dominate; reputation has small capped influence
 * and cannot inflate an underperforming player.
 */
export function computePlayerPower(input: PowerInput): PowerBreakdown {
  const perfScore = clamp(input.recentMatchRating * 10, 20, 98);
  const seasonScore = clamp(input.recentSeasonsScore, 25, 97);
  const leagueBase = clamp(input.leagueQualityTier * 90, 60, 92);
  const readiness = clamp(input.currentReadiness, 40, 100);
  // Reputation strictly capped by actual performance + 10 so weak players cannot ride hype
  const cappedRep = Math.min(clamp(input.reputationScore, 20, 96), perfScore + 10);
  const ageMult = computeAgeFactor(input.age);

  const rawOvr =
    (perfScore * 0.40 +
      seasonScore * 0.25 +
      leagueBase * 0.15 +
      readiness * 0.12 +
      cappedRep * 0.08) *
    ageMult;

  const ovr = clamp(rawOvr, 45, 95);
  const pos = input.position;

  const pace = clamp(ovr + (pos === "FW" ? 4 : pos === "DF" ? -2 : pos === "GK" ? -22 : 1), 35, 97);
  const shooting = clamp(ovr + (pos === "FW" ? 6 : pos === "MF" ? 0 : pos === "DF" ? -12 : -35), 25, 97);
  const passing = clamp(ovr + (pos === "MF" ? 6 : pos === "DF" ? -3 : pos === "GK" ? -12 : 0), 35, 97);
  const defending = clamp(ovr + (pos === "DF" ? 7 : pos === "MF" ? -4 : pos === "FW" ? -24 : -35), 25, 97);
  const physical = clamp(ovr + (pos === "DF" ? 5 : pos === "GK" ? 2 : 0), 40, 97);
  const dribbling = clamp(ovr + (pos === "FW" ? 4 : pos === "MF" ? 4 : pos === "DF" ? -8 : -32), 25, 97);
  const goalkeeping = pos === "GK" ? clamp(ovr + 3, 45, 96) : 12;

  const baseVal = Math.round(Math.pow(Math.max(1, ovr - 40), 1.65) * 14);
  const youngBonus = input.age <= 24 ? 1.15 : input.age >= 33 ? 0.72 : 1.0;
  const midVal = Math.max(500, Math.round(baseVal * youngBonus));

  return {
    ovr,
    pace,
    shooting,
    passing,
    defending,
    physical,
    dribbling,
    goalkeeping,
    marketValueMin: Math.max(300, Math.round(midVal * 0.75)),
    marketValueMax: Math.max(800, Math.round(midVal * 1.45)),
  };
}

export function canGrowByTraining(age: number, used: number, cap: number): boolean {
  // Section 7: growth allowed up to 30, flat at 31-32, decline from 33+
  return age >= 17 && age <= 30 && used < cap;
}

export function applySeasonalAgeProgression(age: number, ovr: number): {
  nextAge: number;
  nextOvr: number;
  retired: boolean;
} {
  const nextAge = age + 1;
  if (nextAge > 41) {
    return { nextAge: 41, nextOvr: ovr, retired: true };
  }
  if (nextAge >= 33) {
    const decline = nextAge >= 37 ? 3 : 2;
    return { nextAge, nextOvr: Math.max(45, ovr - decline), retired: false };
  }
  return { nextAge, nextOvr: ovr, retired: false };
}
