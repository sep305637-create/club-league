package com.example

import com.example.data.local.MAX_ACCOUNTS_PER_PHONE
import com.example.data.local.isPhoneAccountLimitReached
import com.example.data.local.normalizePhoneAccountKey
import com.example.data.model.*
import com.example.ui.components.selectLatestFeedbackNotice
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun jalaliConversion_andPersianDigits_areAccurate() {
    val (jy, jm, jd) = JalaliCalendar.gregorianToJalali(2026, 3, 21)
    assertEquals(1405, jy)
    assertEquals(1, jm)
    assertEquals(1, jd)
    assertEquals("۱۴۰۵", JalaliCalendar.toPersianDigits("1405"))
    assertEquals("09123456789", JalaliCalendar.toEnglishDigits("۰۹۱۲۳۴۵۶۷۸۹"))
  }

  @Test
  fun leaguesCatalog_andFreeAgents_areConsistentAndDeduplicated() {
    assertEquals(7, LeaguesCatalog.LEAGUES.size)
    val leagueCodes = LeaguesCatalog.LEAGUES.map { it.code }.toSet()
    assertEquals(setOf("epl", "laliga", "bundesliga", "seriea", "ligue1", "pgpl", "spl"), leagueCodes)

    val allClubs = LeaguesCatalog.LEAGUES.flatMap { it.clubs }
    assertEquals(98, allClubs.size)
    assertEquals(98, allClubs.map { it.slug }.toSet().size)
    LeaguesCatalog.LEAGUES.forEach { lg ->
      assertEquals("League ${lg.code} must have 14 clubs", 14, lg.clubs.size)
    }

    assertEquals(14, PlayersCatalog.ALL_FREE_AGENTS.size)
    val clubPlayers = PlayersCatalog.ALL_PLAYERS.filter { !it.freeAgent && it.clubId.isNotBlank() }
    assertEquals(98, clubPlayers.groupBy { it.clubId }.size)

    val allNames = PlayersCatalog.ALL_PLAYERS.map { it.nameOriginal.trim().lowercase() }
    assertEquals(allNames.size, allNames.toSet().size)

    val pgplIds = PlayersCatalog.ALL_PLAYERS.filter { it.leagueCode == "pgpl" }.map { it.clubId }.toSet()
    assertEquals(14, pgplIds.size)
    assertTrue("pgpl_per" in pgplIds)
    assertTrue("pgpl_est" in pgplIds)
  }

  @Test
  fun domainLogic_formationsTacticsStrategies_andRoundRobin_areConsistent() {
    assertEquals(180_000L, GameDomainLogic.REVEAL_LOCK_MS)
    assertEquals(86_400_000L, GameDomainLogic.MUTE_DURATION_MS)
    assertEquals(5, GameDomainLogic.MAX_SUBS)
    assertEquals(150L, GameDomainLogic.computeCommission5Pct(3000L))

    assertEquals(7, FormationType.entries.size)
    assertEquals(10, TacticType.entries.size)
    assertEquals(5, TeamStrategy.entries.size)
    assertTrue(GameDomainLogic.tacticMatchupMultiplier("high_press", "short_passing") > 1.0)
    assertTrue(GameDomainLogic.tacticMatchupMultiplier("front_press", "compact_defense") < 1.0)

    val eplSeed = LeaguesCatalog.LEAGUES.first { it.code == "epl" }
    val clubs14 = eplSeed.clubs.map { c ->
      ClubDto(id = c.slug, leagueCode = eplSeed.code, nameFa = c.nameFa, nameOriginal = c.nameOriginal, shortCode = c.shortCode)
    }
    val fixtures = GameDomainLogic.generate13WeekRoundRobin("epl", clubs14)
    assertEquals(91, fixtures.size)
    assertEquals((1..13).toSet(), fixtures.map { it.roundNumber }.toSet())
    assertEquals("هفته اول", GameDomainLogic.roundTitleFa(1))
    assertEquals("هفته سیزدهم", GameDomainLogic.roundTitleFa(13))
  }

  @Test
  fun dualCurrencyValuation_andStarBuyoutWithHighCoinsOrDiamonds_workAccurately() {
    val mbappe = PlayersCatalog.ALL_PLAYERS.firstOrNull { it.nameOriginal.contains("Mbappé", ignoreCase = true) }?.toPlayerDto()
      ?: PlayerDto(
        id = "star_mbappe",
        nameFa = "کیلیان امباپه",
        nameOriginal = "Kylian Mbappé",
        primaryPosition = "FW",
        age = 27,
        ovr = 91,
        ovrExact = 91.0,
        potentialOvr = 93,
        popularityScore = 98,
      )
    val starVal = TrainingAndValuationEngine.computeSmartValuation(mbappe, 1.0)
    assertTrue("Star over 85 must have positive diamond price", starVal.diamondPrice > 0)
    assertTrue("Star must also be purchasable with high FC Coins (>= 100k)", starVal.baseCoinValue >= 100_000L)

    val squadPlayer = PlayerDto(
      id = "sq",
      nameFa = "بازیکن معمولی",
      primaryPosition = "MF",
      age = 24,
      ovr = 72,
      ovrExact = 72.0,
      passingExact = 73.0,
      ballControl = 72.0,
      popularityScore = 55,
    )
    val beforeVal = TrainingAndValuationEngine.computeSmartValuation(squadPlayer, 0.85)
    assertEquals(0, beforeVal.diamondPrice)

    val trained = TrainingAndValuationEngine.applyTrainingSessionToPlayer(
      player = squadPlayer,
      deltas = mapOf(PlayerAttributeKey.PASSING to 2.0, PlayerAttributeKey.BALL_CONTROL to 2.0),
      program = TrainingProgram.TECHNICAL_LAB,
      leagueQualityTier = 0.85,
    )
    assertTrue(trained.effectiveOvrExact > squadPlayer.effectiveOvrExact)
    assertTrue(trained.marketValueMax >= beforeVal.maxCoinValue)
  }

  @Test
  fun trainingClubLevels_coaches_age35Block_andSeasonalAging_followAllRules() {
    assertEquals(5, CoachesCatalog.TRAINING_CLUB_LEVELS.size)
    assertEquals(3 to 2, CoachesCatalog.levelSpec(1).let { it.maxPlayersPerSession to it.maxAttributesPerPlayer })
    assertEquals(5 to 3, CoachesCatalog.levelSpec(2).let { it.maxPlayersPerSession to it.maxAttributesPerPlayer })
    assertEquals(7 to 4, CoachesCatalog.levelSpec(3).let { it.maxPlayersPerSession to it.maxAttributesPerPlayer })
    assertEquals(10 to 5, CoachesCatalog.levelSpec(4).let { it.maxPlayersPerSession to it.maxAttributesPerPlayer })
    val lv5 = CoachesCatalog.levelSpec(5)
    assertEquals(15 to 6, lv5.maxPlayersPerSession to lv5.maxAttributesPerPlayer)
    assertEquals(45, lv5.upgradeCostDiamond)
    assertEquals(15000L, lv5.upgradeCostCoin)

    assertEquals(12, CoachesCatalog.FIXED_COACHES.size)
    assertEquals("آرش نیک‌پی", CoachesCatalog.FIXED_COACHES.first().nameFa)
    assertEquals(52, CoachesCatalog.FIXED_COACHES.first().ovr)
    assertEquals("ادواردو والنسیا", CoachesCatalog.FIXED_COACHES.last().nameFa)
    assertEquals(96, CoachesCatalog.FIXED_COACHES.last().ovr)

    val youngPlayer = PlayerDto(
      id = "y1",
      nameFa = "بازیکن جوان",
      primaryPosition = "FW",
      age = 20,
      ovr = 74,
      ovrExact = 74.0,
      shooting = 74,
      shootingExact = 74.0,
      passing = 74,
      passingExact = 74.0,
      dribbling = 74,
      dribblingExact = 74.0,
      ballControl = 74.0,
      pace = 74,
      paceExact = 74.0,
      physical = 74,
      physicalExact = 74.0,
      stamina = 74.0,
      positioning = 74.0,
      reactions = 74.0,
      talentRating = 88,
      potentialOvr = 88,
      energy = 95,
    )
    val lowCoach = CoachesCatalog.findById("coach_01")
    val eliteCoach = CoachesCatalog.findById("coach_12")
    val deltaLow = TrainingAndValuationEngine.computeExpectedAttributeDelta(
      youngPlayer, PlayerAttributeKey.SHOOTING, CoachesCatalog.levelSpec(3), TrainingProgram.FINISHING_DRILL, lowCoach,
    )
    val deltaElite = TrainingAndValuationEngine.computeExpectedAttributeDelta(
      youngPlayer, PlayerAttributeKey.SHOOTING, CoachesCatalog.levelSpec(3), TrainingProgram.FINISHING_DRILL, eliteCoach,
    )
    assertTrue("Higher OVR coach should produce larger growth", deltaElite > deltaLow)

    val age35Veteran = youngPlayer.copy(id = "v35", nameFa = "پیشکسوت ۳۵ ساله", age = 35, ovr = 81, ovrExact = 81.0)
    assertFalse(TrainingAndValuationEngine.canTrainForGrowth(age35Veteran))
    assertNotNull(TrainingAndValuationEngine.trainingBlockReasonFa(age35Veteran))
    assertEquals(
      0.0,
      TrainingAndValuationEngine.computeExpectedAttributeDelta(
        age35Veteran, PlayerAttributeKey.SHOOTING, CoachesCatalog.levelSpec(5), TrainingProgram.FINISHING_DRILL, eliteCoach,
      ),
      0.0001,
    )
    assertTrue("Age 35+ veteran remains eligible for match squads", GameDomainLogic.computePlayerPower(age35Veteran) > 0.0)

    val agedYoung = TrainingAndValuationEngine.applySeasonalProgression(youngPlayer, 0.90, seed = 77L)
    val agedVeteran = TrainingAndValuationEngine.applySeasonalProgression(age35Veteran, 0.90, seed = 77L)
    assertEquals(21, agedYoung.age)
    assertTrue(agedYoung.effectiveOvrExact >= youngPlayer.effectiveOvrExact)
    assertEquals(36, agedVeteran.age)
    assertTrue(agedVeteran.effectiveOvrExact < age35Veteran.effectiveOvrExact)
  }

  @Test
  fun lineupAssignment_andMatchEngine_respondToTacticsAndStrategiesDeterministically() {
    val home = ClubDto(id = "epl_ars", nameFa = "آرسنال", shortCode = "ARS", stadiumLevel = 3, fansMood = 85)
    val away = ClubDto(id = "epl_che", nameFa = "چلسی", shortCode = "CHE", stadiumLevel = 1, fansMood = 60)
    val homeSquad = (1..16).map { idx ->
      val pos = when {
        idx == 1 -> "GK"
        idx in 2..6 -> "DF"
        idx in 7..11 -> "MF"
        else -> "FW"
      }
      PlayerDto(id = "h$idx", clubId = home.id, nameFa = "بازیکن میزبان $idx", primaryPosition = pos, ovr = 82, ovrExact = 82.0, energy = 92)
    }
    val awaySquad = (1..16).map { idx ->
      val pos = when {
        idx == 1 -> "GK"
        idx in 2..6 -> "DF"
        idx in 7..11 -> "MF"
        else -> "FW"
      }
      PlayerDto(id = "a$idx", clubId = away.id, nameFa = "بازیکن مهمان $idx", primaryPosition = pos, ovr = 74, ovrExact = 74.0, energy = 75)
    }

    val (xi, bench) = FormationLineupHelper.assignPlayersToFormationSlots(FormationType.F_4_3_3, homeSquad)
    assertEquals(11, xi.size)
    assertEquals(11, xi.map { it.id }.toSet().size)
    assertTrue(xi.none { x -> bench.any { b -> b.id == x.id } })

    val ultraDef = FormationLineupHelper.computeTeamLineStrengths(FormationType.F_4_3_3, xi, TacticType.COMPACT_DEFENSE, TeamStrategy.ULTRA_DEFENSIVE)
    val ultraAtt = FormationLineupHelper.computeTeamLineStrengths(FormationType.F_4_3_3, xi, TacticType.FRONT_PRESS, TeamStrategy.ULTRA_ATTACKING)
    assertTrue(ultraAtt.fwPower > ultraDef.fwPower)
    assertTrue(ultraDef.dfPower > ultraAtt.dfPower)

    val match = MatchDto(
      id = "m1",
      homeClubId = home.id,
      awayClubId = away.id,
      homeTactic = TacticType.POSSESSION.key,
      homeStrategy = TeamStrategy.BALANCED.key,
      awayTactic = TacticType.COUNTER_ATTACK.key,
      awayStrategy = TeamStrategy.DEFENSIVE.key,
    )
    val res1 = GameDomainLogic.simulateMatchOutcome(home, away, homeSquad, awaySquad, match, seed = 42L)
    val res2 = GameDomainLogic.simulateMatchOutcome(home, away, homeSquad, awaySquad, match, seed = 42L)
    assertEquals(res1, res2)
    assertTrue(res1.reportSummary.contains("تاکتیک/استراتژی ${home.nameFa}"))
    assertFalse("Substitutions must be removed from match simulation", res1.reportSummary.contains("تعویض‌ها"))
    assertTrue(GameDomainLogic.containsProfanity("این متن شامل فحش است"))
    assertFalse(GameDomainLogic.containsProfanity("بازی بسیار خوبی بود مربی"))
  }

  @Test
  fun all7Formations_slotRealClubSquadsCorrectly_andRejectBrokenLegacyLineup() {
    val testClubIds = listOf("l1_rei", "epl_ars", "pgpl_est")
    for (clubId in testClubIds) {
      val squad = PlayersCatalog.playersForClub(clubId).map { it.toPlayerDto() }
      assertTrue("Squad $clubId should have at least 15 players", squad.size >= 15)

      for (formation in FormationType.entries) {
        val (xi, bench) = FormationLineupHelper.assignPlayersToFormationSlots(formation, squad)
        assertEquals("[$clubId ${formation.code}] XI size", 11, xi.size)
        assertEquals("[$clubId ${formation.code}] unique starters", 11, xi.map { it.id }.toSet().size)
        assertEquals("[$clubId ${formation.code}] total preserved", squad.size, xi.size + bench.size)
        assertTrue("[$clubId ${formation.code}] no overlap", xi.none { x -> bench.any { b -> b.id == x.id } })
        assertEquals("[$clubId ${formation.code}] slot 0 must be GK", "GK", xi.first().primaryPosition)

        // Verify natural group assignment wherever club roster has sufficient players in that position
        formation.slots.forEachIndexed { idx, slot ->
          val clubHasEnoughInGroup = squad.count { it.primaryPosition == slot.group } >=
            formation.slots.count { it.group == slot.group }
          if (clubHasEnoughInGroup) {
            assertEquals(
              "[$clubId ${formation.code}] slot $idx (${slot.detailedCode}) should be ${slot.group}",
              slot.group,
              xi[idx].primaryPosition,
            )
          }
        }
      }
    }

    // Broken legacy lineup: non-GK put at slot 0 while GK is left on bench -> must auto-repair
    val reims = PlayersCatalog.playersForClub("l1_rei").map { it.toPlayerDto() }
    val brokenSavedXi = reims.filter { it.primaryPosition != "GK" }.take(11).map { it.id }
    val gkOnBench = reims.first { it.primaryPosition == "GK" }.id
    val (repairedXi, repairedBench) = FormationLineupHelper.assignPlayersToFormationSlots(
      formation = FormationType.F_4_1_4_1,
      candidates = reims,
      preferredLineupIds = brokenSavedXi,
      preferredBenchIds = listOf(gkOnBench),
    )
    assertEquals("GK must be restored to slot 0", gkOnBench, repairedXi.first().id)
    assertEquals("GK must not remain on bench", false, repairedBench.any { it.id == gkOnBench })

    // Sequential formation switching across all 7 formations keeps 11 unique aligned starters
    var currentXiIds = repairedXi.map { it.id }
    for (target in FormationType.entries) {
      val (nextXi, nextBench) = FormationLineupHelper.realignSquadForFormation(target, currentXiIds, reims)
      assertEquals(11, nextXi.size)
      assertEquals(reims.size - 11, nextBench.size)
      assertEquals("GK at slot 0 after switching to ${target.code}", "GK", nextXi.first().primaryPosition)
      currentXiIds = nextXi.map { it.id }
    }
  }

  @Test
  fun sellRanges_coverCoinAndDiamondValuationBounds() {
    val normal = PlayerDto(id = "n1", nameFa = "بازیکن عادی", primaryPosition = "MF", age = 25, ovr = 72, ovrExact = 72.0)
    val coinRange = TrainingAndValuationEngine.computeSellCoinRange(normal, 0.90)
    assertTrue(coinRange.start >= 500L)
    assertTrue(coinRange.endInclusive > coinRange.start)
    assertEquals(0..0, TrainingAndValuationEngine.computeSellDiamondRange(normal, 0.90))

    val star = PlayerDto(
      id = "s1",
      nameFa = "ستاره تهاجمی",
      primaryPosition = "FW",
      age = 24,
      ovr = 89,
      ovrExact = 89.0,
      potentialOvr = 92,
      popularityScore = 92,
      diamondPrice = 95,
    )
    val starDia = TrainingAndValuationEngine.computeSellDiamondRange(star, 1.0)
    assertTrue("Star diamond min >= 35", starDia.first >= 35)
    assertTrue("Star diamond max > min", starDia.last >= starDia.first + 15)
  }

  @Test
  fun persianIdentityValidator_enforcesPersianOnly_rejectsClubNames_andGeneratesPublicId() {
    assertFalse(PersianIdentityValidator.validatePersianUsername("Ali").isValid)
    assertFalse(PersianIdentityValidator.validatePersianUsername("ا").isValid)
    assertFalse(PersianIdentityValidator.validatePersianUsername("آرسنال").isValid)
    assertFalse(PersianIdentityValidator.validatePersianUsername("پرسپولیس").isValid)

    val valid = PersianIdentityValidator.validatePersianUsername("پرهام محمدی")
    assertTrue(valid.isValid)
    assertTrue(valid.reservationDocId.startsWith("un_"))
    assertEquals("علی کاظمی ۱۴۰۵", PersianIdentityValidator.standardizeChars("علي كاظمي 1405"))

    val candidateId = PersianIdentityValidator.generateCandidatePublicId("uid_demo_1", 0)
    assertTrue(PersianIdentityValidator.isValidPermanentPublicId(candidateId))
    assertEquals("CL-123456", PersianIdentityValidator.normalizePublicIdQuery("۱۲۳۴۵۶"))
  }

  @Test
  fun newsAndAwardsEngine_classifiesTransfersMatches_andComputesSeasonSummary() {
    val star = PlayerDto(id = "st1", nameFa = "ستاره بزرگ", ovr = 89, ovrExact = 89.0, popularityScore = 90)
    assertEquals(
      "important",
      NewsAndAwardsEngine.evaluateTransferImportance(star, null, null, emptyList(), 0L, 90),
    )

    val normal = PlayerDto(id = "nm1", nameFa = "بازیکن جوان", ovr = 70, ovrExact = 70.0, age = 24, potentialOvr = 74, popularityScore = 50)
    assertEquals(
      "normal",
      NewsAndAwardsEngine.evaluateTransferImportance(normal, null, null, emptyList(), 1_800L, 0),
    )

    assertTrue(
      NewsAndAwardsEngine.evaluateMatchImportance(
        MatchDto(id = "m_big", matchType = "league", homeClubId = "a", awayClubId = "b", homeScore = 4, awayScore = 0),
        null, null, emptyList(),
      ),
    )
    assertTrue(
      NewsAndAwardsEngine.evaluateMatchImportance(
        MatchDto(id = "m_derby", matchType = "league", homeClubId = "pgpl_per", awayClubId = "pgpl_est", homeScore = 1, awayScore = 0),
        null, null, emptyList(),
      ),
    )
    assertFalse(
      NewsAndAwardsEngine.evaluateMatchImportance(
        MatchDto(id = "m_fr", matchType = "friendly", homeClubId = "a", awayClubId = "b", homeScore = 5, awayScore = 0),
        null, null, emptyList(),
      ),
    )

    val eplSeed = LeaguesCatalog.LEAGUES.first { it.code == "epl" }
    val clubs = eplSeed.clubs.mapIndexed { idx, c ->
      ClubDto(
        id = c.slug,
        leagueCode = eplSeed.code,
        nameFa = c.nameFa,
        shortCode = c.shortCode,
        played = 13,
        pts = 39 - idx * 2,
        gf = 30 - idx,
        ga = 10 + idx,
      )
    }
    val fixtures = GameDomainLogic.generate13WeekRoundRobin("epl", clubs).mapIndexed { i, m ->
      m.copy(
        status = "completed",
        homeScore = if (i % 2 == 0) 2 else 1,
        awayScore = 1,
        scorerPlayerIds = listOf("pl_${m.homeClubId}"),
        assistPlayerIds = listOf("pl_${m.awayClubId}"),
      )
    }
    val samplePlayers = clubs.mapIndexed { idx, c ->
      PlayerDto(
        id = "pl_${c.id}",
        clubId = c.id,
        clubNameFa = c.nameFa,
        nameFa = "ستاره ${c.nameFa}",
        ovr = 85 - (idx % 5),
        goalsCount = 12 - idx.coerceAtMost(10),
        assistsCount = 7 - idx.coerceAtMost(6),
      )
    }
    val summary = NewsAndAwardsEngine.computeLeagueSeasonSummary(eplSeed, clubs, samplePlayers, fixtures)
    assertTrue(summary.isSeasonFinished)
    assertNotNull(summary.champion)
    assertNotNull(summary.runnerUp)
    assertNotNull(summary.thirdPlace)
    assertNotNull(summary.topScorer)
    assertNotNull(summary.topAssist)
    assertNotNull(summary.bestPlayer)
  }

  @Test
  fun leagueRewardsCatalog_hasAll7Leagues_withScaledPayoutsAndZeroMatchDiamonds() {
    assertEquals(7, LeagueRewardsCatalog.ALL_REWARDS.size)
    val epl = LeagueRewardsCatalog.forLeague("epl")
    assertEquals(100_000L, epl.championCoins)
    assertEquals(40, epl.championDiamonds)
    assertEquals(5_000L, epl.winCoins)

    val pgpl = LeagueRewardsCatalog.forLeague("pgpl")
    assertEquals(60_000L, pgpl.championCoins)
    assertEquals(20, pgpl.championDiamonds)
    assertEquals(3_000L, pgpl.winCoins)

    LeagueRewardsCatalog.ALL_REWARDS.forEach { spec ->
      assertTrue("${spec.leagueCode} winCoins > drawCoins", spec.winCoins > spec.drawCoins && spec.drawCoins > 0L)
      assertTrue("${spec.leagueCode} champion > runnerUp", spec.championCoins > spec.runnerUpCoins)
    }
  }

  @Test
  fun jerseyNumbersCatalog_areUniquePerClub_andUnassignedForFreeAgents() {
    PlayersCatalog.ALL_FREE_AGENTS.forEach { fa ->
      assertEquals("Free agent ${fa.nameOriginal} must have shirtNumber 0", 0, fa.shirtNumber)
      assertNull("Free agent DTO must have null effectiveShirtNumber", fa.toPlayerDto().effectiveShirtNumber)
    }

    val byClub = PlayersCatalog.ALL_PLAYERS.filter { !it.freeAgent && it.clubId.isNotBlank() }.groupBy { it.clubId }
    assertEquals(98, byClub.size)
    byClub.forEach { (clubId, roster) ->
      val numbers = roster.map { it.shirtNumber }
      assertTrue("Club $clubId has out-of-range number: $numbers", numbers.all { it in 1..99 })
      assertEquals("Club $clubId has duplicate shirt numbers: $numbers", numbers.size, numbers.toSet().size)
    }
  }

  @Test
  fun jerseyNumberEngine_autoSwap_full99Error_andTransferResolution_workAtomically() {
    val p1 = PlayerDto(id = "p1", clubId = "c1", nameFa = "بازیکن اول", primaryPosition = "FW", shirtNumber = 10)
    val p2 = PlayerDto(id = "p2", clubId = "c1", nameFa = "بازیکن دوم", primaryPosition = "FW", shirtNumber = 7)
    val p3 = PlayerDto(id = "p3", clubId = "c1", nameFa = "بازیکن سوم", primaryPosition = "GK", shirtNumber = 1)
    val squad = listOf(p1, p2, p3)

    val swapPlanResult = JerseyNumberEngine.computeAtomicUpdatePlan(p2, 10, squad)
    assertTrue(swapPlanResult.isSuccess)
    val swapPlan = swapPlanResult.getOrThrow()
    assertEquals(10, swapPlan.targetNewNumber)
    assertEquals(p1.id, swapPlan.displacedPlayerId)
    assertEquals(2, swapPlan.displacedNewNumber)
    assertEquals(setOf(1, 2, 10), setOf(swapPlan.targetNewNumber, swapPlan.displacedNewNumber!!, 1))

    // Out-of-range rejected
    assertTrue(JerseyNumberEngine.computeAtomicUpdatePlan(p2, 0, squad).isFailure)
    assertTrue(JerseyNumberEngine.computeAtomicUpdatePlan(p2, 100, squad).isFailure)

    // Full 99-occupied squad returns clean error with zero changes
    val fullSquad = (1..99).map { num ->
      PlayerDto(id = "f_$num", clubId = "c_full", nameFa = "بازیکن $num", shirtNumber = num)
    }
    val fullPlan = JerseyNumberEngine.computeAtomicUpdatePlan(fullSquad.first(), 10, fullSquad)
    assertTrue("Should fail when all 1..99 numbers are occupied", fullPlan.isFailure)

    // Free agents omit numbers in formatting
    val freeAgent = PlayerDto(id = "fa1", clubId = "", freeAgent = true, nameFa = "سروش رفیعی", shirtNumber = 7)
    assertNull(freeAgent.effectiveShirtNumber)
    assertEquals("سروش رفیعی", JerseyNumberEngine.formatNameWithJersey(freeAgent))

    // Transfers keep non-conflicting incoming number or pick first free without altering destination squad
    val incomingNew = PlayerDto(id = "p_new", clubId = "c2", nameFa = "مهاجم جدید", primaryPosition = "FW", shirtNumber = 10)
    assertEquals(11, JerseyNumberEngine.resolveDestinationShirtNumber(incomingNew.copy(shirtNumber = 11), squad).getOrThrow())
    assertEquals(9, JerseyNumberEngine.resolveDestinationShirtNumber(incomingNew.copy(shirtNumber = 10), squad).getOrThrow())
  }

  @Test
  fun phoneAccountLimit_allows10DistinctAccounts_andStillPermitsExistingRelogin() {
    assertEquals(10, MAX_ACCOUNTS_PER_PHONE)
    assertEquals("user@gmail.com", normalizePhoneAccountKey("  User@Gmail.COM "))

    val nineAccounts = (1..9).map { "mgr$it@gmail.com" }.toSet()
    assertFalse(isPhoneAccountLimitReached(nineAccounts, "mgr10@gmail.com"))

    val tenAccounts = (1..10).map { "mgr$it@gmail.com" }.toSet()
    assertTrue("11th distinct account must be blocked", isPhoneAccountLimitReached(tenAccounts, "mgr11@gmail.com"))
    assertFalse("Existing account re-login must remain allowed", isPhoneAccountLimitReached(tenAccounts, "  MGR5@GMAIL.COM "))
    assertFalse("Blank key should not trip limit", isPhoneAccountLimitReached(tenAccounts, "   "))
  }

  @Test
  fun clubHubFeedback_scopesBusyKeys_andSelectLatestNoticePicksMostRecent() {
    val scoped = ClubHubFeedback(isBusy = true, busyKeys = setOf("claim_club_epl_ars"))
    assertTrue(scoped.isBusyFor("claim_club_epl_ars"))
    assertFalse(scoped.isBusyFor("claim_club_epl_che"))

    val legacyBusy = ClubHubFeedback(isBusy = true, busyKeys = emptySet())
    assertTrue(legacyBusy.isBusyFor("any_key"))

    val olderSuccess = ClubHubFeedback(success = "قدیمی", updatedAtMs = 100L)
    val newerError = ClubHubFeedback(error = "خطای جدید", updatedAtMs = 250L)
    val picked = selectLatestFeedbackNotice(olderSuccess, newerError)
    assertNotNull(picked)
    assertTrue(picked!!.isError)
    assertEquals("خطای جدید", picked.message)
  }

  @Test
  fun friendlyKickoffSchedule_uses19Default_and1620ForAlFatehVsReims_whileKeepingWedLeagueAt13() {
    assertEquals("۱۹:۰۰", GameDomainLogic.DEFAULT_FRIENDLY_KICKOFF_IRST)
    assertEquals("۱۹:۰۰", GameDomainLogic.resolveFriendlyKickoffIrst("epl_ars", "epl_che", "آرسنال", "چلسی"))
    assertEquals("۱۶:۲۰", GameDomainLogic.resolveFriendlyKickoffIrst("spl_fat", "l1_rei", "الفتح", "ریمس"))
    assertEquals("۱۶:۲۰", GameDomainLogic.resolveFriendlyKickoffIrst("l1_rei", "spl_fat", "ریمس", "الفتح"))

    // 2026-12-09T12:32:00Z == 16:02:00 IRST (Asia/Tehran)
    val sampleNowMs = 1_765_283_520_000L
    val specialSchedule = GameDomainLogic.computeFriendlySchedule(
      homeClubId = "spl_fat",
      awayClubId = "l1_rei",
      homeClubName = "الفتح",
      awayClubName = "ریمس",
      nowMs = sampleNowMs,
    )
    assertEquals("۱۶:۲۰", specialSchedule.kickoffIrst)
    assertEquals(JalaliCalendar.formatJalaliSlash(sampleNowMs), specialSchedule.kickoffJalali)
    assertTrue("16:20 IRST should be after 16:02 IRST same day", specialSchedule.scheduledAtMs > sampleNowMs)

    val regularSchedule = GameDomainLogic.computeFriendlySchedule(
      homeClubId = "epl_ars",
      awayClubId = "epl_che",
      homeClubName = "آرسنال",
      awayClubName = "چلسی",
      nowMs = sampleNowMs,
    )
    assertEquals("۱۹:۰۰", regularSchedule.kickoffIrst)
    assertEquals(JalaliCalendar.formatJalaliSlash(sampleNowMs), regularSchedule.kickoffJalali)

    val legacyAlFatehReims = MatchDto(
      id = "fr_legacy_fat_rei",
      matchType = "friendly",
      homeClubId = "spl_fat",
      awayClubId = "l1_rei",
      homeClubName = "الفتح",
      awayClubName = "ریمس",
      kickoffIrst = "۱۳:۰۰",
      status = "scheduled",
    )
    val normalizedSpecial = GameDomainLogic.normalizeFriendlyMatchForSchedule(legacyAlFatehReims, sampleNowMs)
    assertEquals("۱۶:۲۰", normalizedSpecial.kickoffIrst)

    val legacyOtherFriendly = MatchDto(
      id = "fr_legacy_other",
      matchType = "friendly",
      homeClubId = "epl_ars",
      awayClubId = "epl_che",
      homeClubName = "آرسنال",
      awayClubName = "چلسی",
      kickoffIrst = "۱۳:۰۰",
      status = "scheduled",
    )
    val normalizedOther = GameDomainLogic.normalizeFriendlyMatchForSchedule(legacyOtherFriendly, sampleNowMs)
    assertEquals("۱۹:۰۰", normalizedOther.kickoffIrst)

    // League Wednesday match at 13:00 must NOT be altered
    val wedLeague = MatchDto(
      id = "lg_wed",
      matchType = "league",
      homeClubId = "spl_fat",
      awayClubId = "l1_rei",
      kickoffIrst = "۱۳:۰۰",
      status = "scheduled",
    )
    assertEquals("۱۳:۰۰", GameDomainLogic.normalizeFriendlyMatchForSchedule(wedLeague, sampleNowMs).kickoffIrst)
  }

  @Test
  fun matchEngine_usesExact50_10_20_10_10Weights_autoReplacesInjured_andProducesSortedEvents() {
    assertEquals(
      1.0,
      MatchEngine.WEIGHT_STARTERS_OVR +
        MatchEngine.WEIGHT_ENERGY +
        MatchEngine.WEIGHT_TACTICS_STRATEGY +
        MatchEngine.WEIGHT_UPSET +
        MatchEngine.WEIGHT_COMPLEMENTARY,
      0.0001,
    )
    assertEquals(0.50, MatchEngine.WEIGHT_STARTERS_OVR, 0.0001)
    assertEquals(0.10, MatchEngine.WEIGHT_ENERGY, 0.0001)
    assertEquals(0.20, MatchEngine.WEIGHT_TACTICS_STRATEGY, 0.0001)
    assertEquals(0.10, MatchEngine.WEIGHT_UPSET, 0.0001)
    assertEquals(0.10, MatchEngine.WEIGHT_COMPLEMENTARY, 0.0001)

    val home = ClubDto(id = "epl_ars", nameFa = "آرسنال", shortCode = "ARS", defaultFormation = "4-3-3")
    val away = ClubDto(id = "epl_che", nameFa = "چلسی", shortCode = "CHE", defaultFormation = "4-3-3")
    val homeSquad = PlayersCatalog.playersForClub("epl_ars").map { it.toPlayerDto() }
    val awaySquad = PlayersCatalog.playersForClub("epl_che").map { it.toPlayerDto() }

    // Put an injured striker in saved home lineup -> must NOT receive post-match updates or score goals
    val injuredPlayer = homeSquad.first { it.primaryPosition == "FW" }.copy(injuryMatchesRemaining = 2, injuryStatus = "moderate")
    val moddedHomeSquad = homeSquad.map { if (it.id == injuredPlayer.id) injuredPlayer else it }
    val match = MatchDto(
      id = "m_inj_check",
      homeClubId = home.id,
      awayClubId = away.id,
      homeLineupIds = moddedHomeSquad.take(11).map { it.id },
      scheduledAtMs = 1_765_300_000_000L,
    )
    val res = GameDomainLogic.simulateMatchOutcome(home, away, moddedHomeSquad, awaySquad, match)
    assertTrue(res.playerUpdates.none { it.playerId == injuredPlayer.id })
    assertEquals(res.events.sortedBy { it.minute }, res.events)
    assertTrue(res.homePowerBreakdown != null && res.awayPowerBreakdown != null)

    // Verify rarity and bounds of injuries (1..2 matches) across many seeds
    var sawInjury = false
    var sawPenaltyOrOwnGoal = false
    for (seed in 1L..160L) {
      val sim = GameDomainLogic.simulateMatchOutcome(home, away, homeSquad, awaySquad, match, seed = seed)
      sim.events.forEach { ev ->
        assertTrue(ev.minute in 1..90)
        assertTrue(ev.playerName.isNotBlank())
        if (ev.type == MatchEventType.INJURY) {
          sawInjury = true
          assertTrue("Injury duration must be 1 or 2 matches, got ${ev.injuryMatches}", ev.injuryMatches in 1..2)
        }
        if (ev.type == MatchEventType.PENALTY || ev.type == MatchEventType.OWN_GOAL) {
          sawPenaltyOrOwnGoal = true
        }
      }
      val decoded = MatchEventCodec.decodeEvents(
        match.copy(homeScore = sim.homeScore, awayScore = sim.awayScore, reportSummary = sim.reportSummary),
      )
      assertEquals(sim.events.size, decoded.size)
      assertEquals(decoded.sortedBy { it.minute }, decoded)
    }
    assertTrue("Expected at least one rare injury across 160 simulated matches", sawInjury)
    assertTrue("Expected at least one penalty or own goal across 160 simulated matches", sawPenaltyOrOwnGoal)
  }

  @Test
  fun energyDrinkEngine_handlesStandardOver80And51To80TiersCorrectly() {
    // Energy 40%: both tiers shown with +20% (500 coins) and +50% (3 diamonds)
    val lowOpts = EnergyDrinkEngine.buildOptionsForEnergy(40)
    assertEquals(2, lowOpts.size)
    assertEquals(1, lowOpts[0].tier)
    assertEquals(20, lowOpts[0].deltaPercent)
    assertEquals(60, lowOpts[0].expectedEnergyAfter)
    assertEquals(500L, lowOpts[0].coinCost)
    assertEquals(2, lowOpts[1].tier)
    assertEquals(50, lowOpts[1].deltaPercent)
    assertEquals(90, lowOpts[1].expectedEnergyAfter)
    assertEquals(3L, lowOpts[1].diamondCost)

    // Energy 65% (51..80): Tier 1 is +20% for 500 coins; Tier 2 caps gain at +35% while price stays fixed at 3 diamonds
    val midOpts = EnergyDrinkEngine.buildOptionsForEnergy(65)
    assertEquals(2, midOpts.size)
    assertEquals(20, midOpts[0].deltaPercent)
    assertEquals(500L, midOpts[0].coinCost)
    assertEquals(35, midOpts[1].deltaPercent)
    assertEquals(100, midOpts[1].expectedEnergyAfter)
    assertEquals(3L, midOpts[1].diamondCost)

    // Energy 90% (> 80): ONLY Tier 1 shown, adapts label to top-up to 100%, proportional cost = (10/20)*500 = 250 FC Coin
    val highOpts = EnergyDrinkEngine.buildOptionsForEnergy(90)
    assertEquals(1, highOpts.size)
    assertEquals(1, highOpts[0].tier)
    assertEquals(10, highOpts[0].deltaPercent)
    assertEquals(100, highOpts[0].expectedEnergyAfter)
    assertEquals(250L, highOpts[0].coinCost)
    assertTrue(highOpts[0].titleFa.contains("تکمیل انرژی تا ۱۰۰٪"))

    // Energy 100%: empty list
    assertTrue(EnergyDrinkEngine.buildOptionsForEnergy(100).isEmpty())
  }

  @Test
  fun adminAccessPolicy_andMaintenanceConfig_enforceStealthAdminAndVersionBlocking() {
    assertTrue(AdminAccessPolicy.isGameAdminEmail("sepahian.parham@gmail.com"))
    assertTrue(AdminAccessPolicy.isGameAdminEmail("  SEPAHIAN.PARHAM@GMAIL.COM "))
    assertFalse(AdminAccessPolicy.isGameAdminEmail("other@gmail.com"))

    val adminProfile = UserProfileDto(uid = "a1", privateEmail = "sepahian.parham@gmail.com", fcTokenBalance = 1000L, diamondBalance = 5L)
    val normalProfile = UserProfileDto(uid = "u2", privateEmail = "user@gmail.com", fcTokenBalance = 1000L, diamondBalance = 5L)

    assertTrue(AdminAccessPolicy.isGameAdmin(adminProfile))
    assertFalse(AdminAccessPolicy.isGameAdmin(normalProfile))
    assertTrue(AdminAccessPolicy.canClaimClub("l1_rei", adminProfile))
    assertFalse(AdminAccessPolicy.canClaimClub("l1_rei", normalProfile))
    assertTrue(AdminAccessPolicy.canClaimClub("epl_ars", normalProfile))

    assertTrue(AdminAccessPolicy.effectiveCoinsAfterSpend(1000L, 500_000L, isAdmin = true) >= AdminAccessPolicy.ADMIN_INFINITE_COINS)
    assertEquals(500L, AdminAccessPolicy.effectiveCoinsAfterSpend(1000L, 500L, isAdmin = false))
    assertTrue(AdminAccessPolicy.effectiveDiamondsAfterSpend(10L, 90L, isAdmin = true) >= AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS)
    assertEquals(2L, AdminAccessPolicy.effectiveDiamondsAfterSpend(10L, 8L, isAdmin = false))

    val maint = AppStatusConfigDto(maintenanceEnabled = true, minRequiredVersionCode = 10)
    assertTrue(maint.isVersionBlocked(5))
    assertFalse(maint.isVersionBlocked(10))
    assertFalse(maint.copy(maintenanceEnabled = false).isVersionBlocked(5))
  }

  @Test
  fun friday00DrawWindow_and13WeekSchedule_alignFromFriday14ToThursdayNextWeek() {
    val (drawStart, drawReveal) = GameDomainLogic.computeFriday00DrawWindow(1_765_283_520_000L)
    assertEquals(GameDomainLogic.DRAW_DURATION_MS, drawReveal - drawStart)
    assertEquals(5 * 60 * 1000L, GameDomainLogic.DRAW_DURATION_MS)

    val activeWithPendingDraw = LeagueDto(code = "epl", active = true, drawRevealAtMs = drawReveal)
    assertTrue(GameDomainLogic.isMatchHiddenByDrawCountdown(activeWithPendingDraw, drawReveal - 1_000L))
    assertFalse(GameDomainLogic.isMatchHiddenByDrawCountdown(activeWithPendingDraw, drawReveal + 1_000L))

    val eplClubs = LeaguesCatalog.LEAGUES.first { it.code == "epl" }.clubs.map { c ->
      ClubDto(id = c.slug, leagueCode = "epl", nameFa = c.nameFa, nameOriginal = c.nameOriginal, shortCode = c.shortCode)
    }
    val fixtures = GameDomainLogic.generate13WeekRoundRobin("epl", eplClubs, baseTimestampMs = drawStart)
    val expectedByRound = mapOf(
      1 to "۱۴:۰۰",   // Friday
      2 to "۱۳:۰۰",   // Saturday
      3 to "۱۲:۰۰",   // Sunday
      4 to "۱۶:۰۰",   // Monday
      5 to "۱۷:۳۰",   // Tuesday
      6 to "۲۰:۰۰",   // Wednesday
      7 to "۲۱:۰۰",   // Thursday
      8 to "۱۴:۰۰",   // Friday W2
      9 to "۱۳:۰۰",   // Saturday W2
      10 to "۱۲:۰۰",  // Sunday W2
      11 to "۱۶:۰۰",  // Monday W2
      12 to "۱۷:۳۰",  // Tuesday W2
      13 to "۲۱:۰۰",  // Thursday W2 (finale)
    )
    expectedByRound.forEach { (roundNum, expectedTime) ->
      val m = fixtures.first { it.roundNumber == roundNum }
      assertEquals("Round $roundNum kickoff hour mismatch", expectedTime, m.kickoffIrst)
    }
    val round1 = fixtures.first { it.roundNumber == 1 }
    val round13 = fixtures.first { it.roundNumber == 13 }
    assertTrue(round13.scheduledAtMs > round1.scheduledAtMs)

    // Verify stale scheduled league match snaps cleanly to official weekday time
    val staleTue = round1.copy(roundNumber = 5, kickoffIrst = "۱۶:۰۰")
    val normalizedTue = GameDomainLogic.normalizeLeagueMatchForSchedule(staleTue)
    assertEquals("۱۷:۳۰", normalizedTue.kickoffIrst)
  }

  @Test
  fun superCupEngine_selects20TeamsAcross7Leagues_avoidsSameLeagueSwiss_andRunsKnockoutWithoutThirdPlace() {
    val allClubs = LeaguesCatalog.LEAGUES.flatMap { lg ->
      lg.clubs.mapIndexed { idx, c ->
        ClubDto(
          id = c.slug,
          leagueCode = lg.code,
          nameFa = c.nameFa,
          nameOriginal = c.nameOriginal,
          shortCode = c.shortCode,
          played = 13,
          wins = 12 - (idx % 6),
          pts = 38 - idx * 2,
          gf = 30 - idx,
          ga = 10 + idx,
        )
      }
    }
    val leaguesUnfinished = LeaguesCatalog.LEAGUES.map { LeagueDto(code = it.code, nameFa = it.nameFa, seasonFinished = false) }
    assertFalse(SuperCupEngine.areAll7LeaguesFinished(leaguesUnfinished, allClubs, emptyList(), emptyList()))

    val leaguesFinished = LeaguesCatalog.LEAGUES.map { LeagueDto(code = it.code, nameFa = it.nameFa, seasonFinished = true) }
    assertTrue(SuperCupEngine.areAll7LeaguesFinished(leaguesFinished, allClubs, emptyList(), emptyList()))

    val qualified = SuperCupEngine.selectQualified20Clubs(allClubs, emptyList())
    assertEquals(20, qualified.size)
    assertEquals(2, qualified.count { it.leagueCode == "pgpl" })
    assertEquals(3, qualified.count { it.leagueCode == "epl" })
    assertEquals(3, qualified.count { it.leagueCode == "laliga" })

    val r1Matches = SuperCupEngine.generateSwissRoundMatches(1, qualified, existingSwissMatches = emptyList(), seasonNumber = 1)
    assertEquals(10, r1Matches.size)
    r1Matches.forEach { m ->
      assertEquals("۲۲:۰۰", m.kickoffIrst)
      assertNotEquals("Swiss pairing must avoid same-league clubs", qualified.first { it.id == m.homeClubId }.leagueCode, qualified.first { it.id == m.awayClubId }.leagueCode)
    }

    assertEquals(200_000L, SuperCupEngine.CHAMPION_COINS)
    assertEquals(50, SuperCupEngine.CHAMPION_DIAMONDS)
    assertEquals(80_000L, SuperCupEngine.RUNNER_UP_COINS)
    assertEquals(30, SuperCupEngine.RUNNER_UP_DIAMONDS)
    assertEquals(10_000L, SuperCupEngine.WIN_COINS)
    assertEquals(5_000L, SuperCupEngine.DRAW_COINS)
    assertEquals(20_000L, SuperCupEngine.TOP_SCORER_COINS)
    assertEquals(6, SuperCupEngine.TOP_SCORER_DIAMONDS)
    assertEquals(10_000L, SuperCupEngine.TOP_ASSIST_COINS)
    assertEquals(3, SuperCupEngine.TOP_ASSIST_DIAMONDS)
  }

  @Test
  fun profileWldStats_countsAllCompletedMatchesIncludingFriendlies() {
    val matches = listOf(
      MatchDto(id = "m1", matchType = "league", homeClubId = "c1", awayClubId = "c2", status = "completed", homeScore = 2, awayScore = 0),
      MatchDto(id = "m2", matchType = "friendly", homeClubId = "c2", awayClubId = "c1", status = "completed", homeScore = 1, awayScore = 3),
      MatchDto(id = "m3", matchType = "friendly", homeClubId = "c1", awayClubId = "c3", status = "completed", homeScore = 1, awayScore = 1),
      MatchDto(id = "m4", matchType = "knockout", homeClubId = "c3", awayClubId = "c1", status = "completed", homeScore = 2, awayScore = 1),
      MatchDto(id = "m5", matchType = "friendly", homeClubId = "c1", awayClubId = "c4", status = "scheduled"),
    )
    val stats = com.example.ui.components.computeClubAllMatchesWld("c1", matches)
    assertEquals(2, stats.wins)
    assertEquals(1, stats.draws)
    assertEquals(1, stats.losses)
    assertEquals(4, stats.total)
  }
}
