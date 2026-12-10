import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { LEAGUES_CATALOG } from "../src/services/footballCatalog";
import { containsProfanity } from "../src/services/newsAndChat";
import {
  applySeasonalAgeProgression,
  canGrowByTraining,
  computeAgeFactor,
  computePlayerPower,
} from "../src/services/powerModel";
import { gregorianToJalali, toPersianDigits } from "../src/utils/jalali";

describe("Football Club Manager Core Server Rules", () => {
  it("seeds exactly 10 leagues and 140 clubs (14 per league) with Persian and original names", () => {
    assert.equal(LEAGUES_CATALOG.length, 10);
    let totalClubs = 0;
    for (const league of LEAGUES_CATALOG) {
      assert.equal(league.clubs.length, 14, `League ${league.code} must have 14 clubs`);
      for (const club of league.clubs) {
        assert.ok(club.nameFa.length > 0);
        assert.ok(club.nameOriginal.length > 0);
        assert.notEqual(club.nameFa, club.nameOriginal);
        totalClubs++;
      }
    }
    assert.equal(totalClubs, 140);
  });

  it("enforces deterministic cross-league power model and caps reputation inflation", () => {
    const underperformingHyped = computePlayerPower({
      recentMatchRating: 4.5,
      recentSeasonsScore: 55,
      leagueQualityTier: 1.0,
      age: 26,
      position: "FW",
      currentReadiness: 80,
      reputationScore: 95,
    });
    const highPerformingReal = computePlayerPower({
      recentMatchRating: 8.4,
      recentSeasonsScore: 86,
      leagueQualityTier: 0.9,
      age: 25,
      position: "FW",
      currentReadiness: 92,
      reputationScore: 70,
    });
    assert.ok(highPerformingReal.ovr > underperformingHyped.ovr);
    assert.ok(underperformingHyped.marketValueMin < underperformingHyped.marketValueMax);
  });

  it("enforces player age lifecycle: growth <=30, flat 31-32, decline 33+, retire >41", () => {
    assert.equal(canGrowByTraining(22, 2, 5), true);
    assert.equal(canGrowByTraining(30, 4, 5), true);
    assert.equal(canGrowByTraining(30, 5, 5), false);
    assert.equal(canGrowByTraining(31, 0, 5), false);
    assert.equal(canGrowByTraining(32, 0, 5), false);

    assert.equal(computeAgeFactor(25), 1.0);
    assert.equal(computeAgeFactor(32), 0.95);
    assert.ok(computeAgeFactor(36) < computeAgeFactor(32));

    const midCareer = applySeasonalAgeProgression(28, 82);
    assert.equal(midCareer.nextAge, 29);
    assert.equal(midCareer.nextOvr, 82);
    assert.equal(midCareer.retired, false);

    const veteranDecline = applySeasonalAgeProgression(34, 82);
    assert.equal(veteranDecline.nextAge, 35);
    assert.ok(veteranDecline.nextOvr < 82);
    assert.equal(veteranDecline.retired, false);

    const retired = applySeasonalAgeProgression(41, 70);
    assert.equal(retired.retired, true);
  });

  it("detects profanity and preserves Jalali & Persian digit formatting", () => {
    assert.equal(containsProfanity("سلام مربی عزیز، بازی خوبی بود"), false);
    assert.equal(containsProfanity("بازیکن خیلی احمق بود"), true);

    const [jy, jm, jd] = gregorianToJalali(2026, 3, 21);
    assert.equal(jy, 1405);
    assert.equal(jm, 1);
    assert.equal(jd, 1);
    assert.equal(toPersianDigits("13:00"), "۱۳:۰۰");
  });
});
