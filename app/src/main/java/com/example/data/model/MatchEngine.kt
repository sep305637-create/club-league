package com.example.data.model

import com.example.util.JalaliCalendar
import kotlin.math.roundToInt
import kotlin.random.Random

data class MatchTeamMetrics(
  val club: ClubDto,
  val formation: FormationType,
  val tactic: TacticType,
  val strategy: TeamStrategy,
  val lineStrengths: TeamLineStrengths,
  val powerBreakdown: TeamMatchPowerBreakdown,
  val attackScore: Double,
  val defenseScore: Double,
  val midfieldScore: Double,
  val goalkeeperScore: Double,
  val staminaAfterDrain: Int,
  val starters: List<PlayerDto>,
  val penaltyTakerId: String?,
)

object MatchEngine {
  // Exact 50% / 10% / 20% / 10% / 10% weighting
  const val WEIGHT_STARTERS_OVR = 0.50
  const val WEIGHT_ENERGY = 0.10
  const val WEIGHT_TACTICS_STRATEGY = 0.20
  const val WEIGHT_UPSET = 0.10
  const val WEIGHT_COMPLEMENTARY = 0.10

  internal fun tacticStrategyInteractionBonus(
    myTactic: TacticType,
    myStrategy: TeamStrategy,
    oppTactic: TacticType,
    oppStrategy: TeamStrategy,
  ): Double {
    var mod = 1.0
    if (myTactic == TacticType.COUNTER_ATTACK && oppStrategy.spaceBehindDefense > 1.08) {
      mod += 0.12 * oppStrategy.counterVulnerability
    }
    if (myTactic == TacticType.POSSESSION && oppTactic in setOf(TacticType.LONG_BALLS, TacticType.COMPACT_DEFENSE)) {
      mod += 0.06
    }
    if (myTactic in setOf(TacticType.HIGH_PRESS, TacticType.FRONT_PRESS) && oppTactic == TacticType.SHORT_PASSING) {
      mod += 0.08
    }
    if (myTactic in setOf(TacticType.WING_PLAY, TacticType.CROSSES) && oppTactic == TacticType.THROUGH_MIDDLE) {
      mod += 0.06
    }
    if (myStrategy == TeamStrategy.ULTRA_DEFENSIVE && oppStrategy == TeamStrategy.ULTRA_ATTACKING) {
      mod += 0.05
    }
    if (myStrategy in setOf(TeamStrategy.ATTACKING, TeamStrategy.ULTRA_ATTACKING) && oppTactic == TacticType.HIGH_PRESS) {
      mod -= 0.04
    }
    return mod.coerceIn(0.84, 1.24)
  }

  private fun evaluateTeamMetrics(
    club: ClubDto,
    players: List<PlayerDto>,
    formationCode: String?,
    tacticKey: String?,
    strategyKey: String?,
    oppTacticKey: String?,
    oppStrategyKey: String?,
    lineupIds: List<String>?,
    benchIds: List<String>?,
    penaltyTakerId: String?,
    isHome: Boolean,
    rng: Random,
    oppEstimatedOvr: Double,
  ): MatchTeamMetrics {
    val formation = FormationType.fromCode(formationCode ?: club.defaultFormation)
    val tactic = TacticType.fromKey(tacticKey ?: club.defaultTactic)
    val strategy = TeamStrategy.fromKey(strategyKey ?: club.defaultStrategy)
    val oppTactic = TacticType.fromKey(oppTacticKey)
    val oppStrategy = TeamStrategy.fromKey(oppStrategyKey)

    // Strictly healthy, non-retired players; injured players in saved lineup are auto-replaced before simulation
    val healthyCandidates = players
      .filter { !it.retired && it.injuryMatchesRemaining <= 0 }
      .sortedByDescending { it.effectiveOvrExact }

    val (starters, _) = FormationLineupHelper.assignPlayersToFormationSlots(
      formation = formation,
      candidates = healthyCandidates,
      preferredLineupIds = lineupIds ?: club.defaultLineupIds,
      preferredBenchIds = benchIds ?: club.defaultBenchIds,
      allowInjuredFromPreferred = false,
    )
    val lines = FormationLineupHelper.computeTeamLineStrengths(formation, starters, tactic, strategy)

    // 1) 50% Weight: Actual starting XI position-fitted OVR
    val starterOvrValues = starters.mapIndexed { idx, p ->
      val slot = formation.slots.getOrNull(idx)
      val fit = if (slot != null) FormationLineupHelper.positionFitMultiplier(p, slot) else 1.0
      (p.effectiveOvrExact * fit).coerceIn(35.0, 99.0)
    }
    val startingXiOvrScore = if (starterOvrValues.isEmpty()) 58.0 else starterOvrValues.average().coerceIn(35.0, 99.0)

    // 2) 10% Weight: Starting XI Energy levels
    val avgEnergy = starters.map { it.energy.coerceIn(0, 100) }.average().takeIf { !it.isNaN() } ?: 75.0
    val energyScore = avgEnergy.coerceIn(10.0, 100.0)

    // 3) 20% Weight: User-selected Tactic & Strategy + matchup effectiveness
    val matchupMult = tacticStrategyInteractionBonus(tactic, strategy, oppTactic, oppStrategy)
    val tacticSynergyRaw = (tactic.attackMult * 0.35 + tactic.defenseMult * 0.30 + tactic.midfieldControl * 0.35)
    val strategyBalanceRaw = (strategy.attackFactor * 0.50 + strategy.defenseFactor * 0.50)
    val tacticsStrategyScore = (70.0 * matchupMult * tacticSynergyRaw * strategyBalanceRaw).coerceIn(42.0, 98.0)

    // 4) 10% Weight: Unexpected events / upsets (slightly favors underdogs when shock rolls high)
    val isUnderdog = startingXiOvrScore < oppEstimatedOvr - 2.0
    val baseShock = 35.0 + rng.nextDouble() * 58.0
    val underdogBoost = if (isUnderdog && rng.nextDouble() < 0.28) rng.nextDouble() * 14.0 else 0.0
    val upsetFactorScore = (baseShock + underdogBoost).coerceIn(30.0, 100.0)

    // 5) 10% Weight: Complementary realism factor (chemistry + subtle home edge + form variance)
    val homeEdge = if (isHome) 4.0 + club.stadiumLevel * 0.4 else 0.0
    val formRoll = rng.nextDouble(-6.0, 6.0)
    val realismBalanceScore = (lines.chemistryPct * 0.78 + homeEdge + 12.0 + formRoll).coerceIn(40.0, 98.0)

    val totalPower =
      startingXiOvrScore * WEIGHT_STARTERS_OVR +
        energyScore * WEIGHT_ENERGY +
        tacticsStrategyScore * WEIGHT_TACTICS_STRATEGY +
        upsetFactorScore * WEIGHT_UPSET +
        realismBalanceScore * WEIGHT_COMPLEMENTARY

    val breakdown = TeamMatchPowerBreakdown(
      startingXiOvrScore = startingXiOvrScore,
      energyScore = energyScore,
      tacticsStrategyScore = tacticsStrategyScore,
      upsetFactorScore = upsetFactorScore,
      realismBalanceScore = realismBalanceScore,
      totalPower = totalPower,
    )

    val fwQuality = starters.filter { it.primaryPosition == "FW" || it.primaryPosition == "MF" }
      .ifEmpty { starters }
      .map { it.effectiveShooting * 0.42 + it.effectivePositioning * 0.28 + it.effectiveDribbling * 0.18 + it.effectivePace * 0.12 }
      .average()
      .takeIf { !it.isNaN() } ?: 62.0

    val dfQuality = starters.filter { it.primaryPosition == "DF" || it.effectiveDetailedPosition == "CDM" }
      .ifEmpty { starters }
      .map { it.effectiveDefending * 0.36 + it.effectiveTackling * 0.30 + it.effectivePositioning * 0.20 + it.effectivePhysical * 0.14 }
      .average()
      .takeIf { !it.isNaN() } ?: 62.0

    val gkPlayer = starters.firstOrNull()
    val gkScore = if (gkPlayer != null) {
      gkPlayer.effectiveGoalkeeping * 0.62 + gkPlayer.effectiveReactions * 0.25 + gkPlayer.effectivePositioning * 0.13
    } else 60.0

    val avgStamina = starters.map { it.effectiveStamina }.average().takeIf { !it.isNaN() } ?: 70.0
    val drainLoad = 14.0 * tactic.staminaDrainMult * strategy.staminaDrainMult * (88.0 / avgStamina.coerceIn(45.0, 99.0))
    val avgEnergyAfter = (avgEnergy - drainLoad).roundToInt().coerceIn(25, 100)

    val energyMultiplier = 0.88 + (energyScore / 100.0) * 0.14
    val attackScore = ((lines.fwPower * 0.45 + fwQuality * 0.35 + totalPower * 0.20) *
      tactic.attackMult * strategy.attackFactor * matchupMult * energyMultiplier)
    val defenseScore = ((lines.dfPower * 0.45 + dfQuality * 0.35 + totalPower * 0.20) *
      tactic.defenseMult * strategy.defenseFactor * energyMultiplier)
    val midfieldScore = (lines.mfPower * tactic.midfieldControl * energyMultiplier)

    return MatchTeamMetrics(
      club = club,
      formation = formation,
      tactic = tactic,
      strategy = strategy,
      lineStrengths = lines,
      powerBreakdown = breakdown,
      attackScore = attackScore,
      defenseScore = defenseScore,
      midfieldScore = midfieldScore,
      goalkeeperScore = gkScore,
      staminaAfterDrain = avgEnergyAfter,
      starters = starters,
      penaltyTakerId = penaltyTakerId,
    )
  }

  fun simulateMatchOutcome(
    homeClub: ClubDto,
    awayClub: ClubDto,
    homePlayers: List<PlayerDto>,
    awayPlayers: List<PlayerDto>,
    match: MatchDto,
    seed: Long = MatchEventCodec.deterministicSeed(match.id, match.scheduledAtMs),
  ): GameDomainLogic.SimulatedMatchResult {
    val rng = Random(seed)

    val homeHealthyAvg = homePlayers.filter { !it.retired && it.injuryMatchesRemaining <= 0 }.map { it.effectiveOvrExact }.average().takeIf { !it.isNaN() } ?: 70.0
    val awayHealthyAvg = awayPlayers.filter { !it.retired && it.injuryMatchesRemaining <= 0 }.map { it.effectiveOvrExact }.average().takeIf { !it.isNaN() } ?: 70.0

    val home = evaluateTeamMetrics(
      club = homeClub,
      players = homePlayers,
      formationCode = match.homeFormation,
      tacticKey = match.homeTactic,
      strategyKey = match.homeStrategy,
      oppTacticKey = match.awayTactic ?: awayClub.defaultTactic,
      oppStrategyKey = match.awayStrategy ?: awayClub.defaultStrategy,
      lineupIds = match.homeLineupIds,
      benchIds = match.homeBenchIds,
      penaltyTakerId = match.homePenaltyTakerId ?: homeClub.defaultPenaltyTakerId,
      isHome = true,
      rng = rng,
      oppEstimatedOvr = awayHealthyAvg,
    )
    val away = evaluateTeamMetrics(
      club = awayClub,
      players = awayPlayers,
      formationCode = match.awayFormation,
      tacticKey = match.awayTactic,
      strategyKey = match.awayStrategy,
      oppTacticKey = match.homeTactic ?: homeClub.defaultTactic,
      oppStrategyKey = match.homeStrategy ?: homeClub.defaultStrategy,
      lineupIds = match.awayLineupIds,
      benchIds = match.awayBenchIds,
      penaltyTakerId = match.awayPenaltyTakerId ?: awayClub.defaultPenaltyTakerId,
      isHome = false,
      rng = rng,
      oppEstimatedOvr = homeHealthyAvg,
    )

    val powerDiff = home.powerBreakdown.totalPower - away.powerBreakdown.totalPower
    val homeMidShare = home.midfieldScore / (home.midfieldScore + away.midfieldScore).coerceAtLeast(1.0)
    val awayMidShare = 1.0 - homeMidShare

    val homeAttackEdge = (home.attackScore - (away.defenseScore * 0.56 + away.goalkeeperScore * 0.24)) / 24.0
    val awayAttackEdge = (away.attackScore - (home.defenseScore * 0.56 + home.goalkeeperScore * 0.24)) / 24.0

    val homeLambda = (1.16 + powerDiff * 0.048 + homeAttackEdge + (homeMidShare - 0.5) * 0.45).coerceIn(0.24, 3.65)
    val awayLambda = (1.06 - powerDiff * 0.048 + awayAttackEdge + (awayMidShare - 0.5) * 0.45).coerceIn(0.20, 3.45)

    val homeGoals = sampleGoals(homeLambda, rng)
    val awayGoals = sampleGoals(awayLambda, rng)

    val allEvents = mutableListOf<MatchEventItem>()
    val usedMinutes = mutableSetOf<Int>()

    generateTeamGoalEvents(
      scoringSide = MatchEventSide.HOME,
      goalsCount = homeGoals,
      scoringMetrics = home,
      defendingMetrics = away,
      rng = rng,
      usedMinutes = usedMinutes,
      outEvents = allEvents,
    )
    generateTeamGoalEvents(
      scoringSide = MatchEventSide.AWAY,
      goalsCount = awayGoals,
      scoringMetrics = away,
      defendingMetrics = home,
      rng = rng,
      usedMinutes = usedMinutes,
      outEvents = allEvents,
    )

    val homeInjury = maybeGenerateInjury(MatchEventSide.HOME, home, rng, usedMinutes)
    val awayInjury = maybeGenerateInjury(MatchEventSide.AWAY, away, rng, usedMinutes)
    homeInjury?.let { allEvents += it }
    awayInjury?.let { allEvents += it }

    val sortedEvents = allEvents.sortedWith(compareBy<MatchEventItem> { it.minute }.thenBy { it.side.ordinal })

    val scorerIds = mutableListOf<String>()
    val scorerNames = mutableListOf<String>()
    val assistIds = mutableListOf<String>()
    val assistNames = mutableListOf<String>()

    sortedEvents.forEach { ev ->
      if (ev.type == MatchEventType.GOAL || ev.type == MatchEventType.PENALTY) {
        if (ev.playerId.isNotBlank()) scorerIds += ev.playerId
        scorerNames += ev.playerName
        if (!ev.assisterName.isNullOrBlank()) {
          if (ev.assisterId.isNotBlank()) assistIds += ev.assisterId
          assistNames += ev.assisterName
        }
      }
    }

    val summaryText = buildHumanSummary(homeClub, awayClub, homeGoals, awayGoals, home, away, sortedEvents)
    val encodedReport = MatchEventCodec.encodeReportWithEvents(summaryText, sortedEvents)

    val playerUpdates = buildPostMatchPlayerUpdates(
      home = home,
      away = away,
      homeInjury = homeInjury,
      awayInjury = awayInjury,
      events = sortedEvents,
      rng = rng,
    )

    return GameDomainLogic.SimulatedMatchResult(
      homeScore = homeGoals,
      awayScore = awayGoals,
      reportSummary = encodedReport,
      scorerPlayerIds = scorerIds,
      assistPlayerIds = assistIds,
      scorerNames = scorerNames,
      assistNames = assistNames,
      events = sortedEvents,
      homePowerBreakdown = home.powerBreakdown,
      awayPowerBreakdown = away.powerBreakdown,
      playerUpdates = playerUpdates,
    )
  }

  private fun sampleGoals(lambda: Double, rng: Random): Int {
    var goals = 0
    val chances = 6
    val pChance = (lambda / chances).coerceIn(0.03, 0.72)
    repeat(chances) {
      if (rng.nextDouble() < pChance) goals++
    }
    return goals.coerceIn(0, 6)
  }

  private fun pickUniqueMinute(rng: Random, usedMinutes: MutableSet<Int>, minRange: Int = 2, maxRange: Int = 90): Int {
    repeat(18) {
      val m = rng.nextInt(minRange, maxRange + 1)
      if (usedMinutes.add(m)) return m
    }
    for (m in minRange..maxRange) {
      if (usedMinutes.add(m)) return m
    }
    return rng.nextInt(minRange, maxRange + 1)
  }

  private fun generateTeamGoalEvents(
    scoringSide: MatchEventSide,
    goalsCount: Int,
    scoringMetrics: MatchTeamMetrics,
    defendingMetrics: MatchTeamMetrics,
    rng: Random,
    usedMinutes: MutableSet<Int>,
    outEvents: MutableList<MatchEventItem>,
  ) {
    if (goalsCount <= 0 || scoringMetrics.starters.isEmpty()) return
    val scoringStarters = scoringMetrics.starters
    val scorerPool = scoringStarters.filter { it.primaryPosition in setOf("FW", "MF") }
      .ifEmpty { scoringStarters.filter { it.primaryPosition != "GK" } }
      .ifEmpty { scoringStarters }
    val assistPool = scoringStarters.filter { it.primaryPosition != "GK" }.ifEmpty { scoringStarters }
    val defendingOutfield = defendingMetrics.starters.filter { it.primaryPosition in setOf("DF", "MF") }
      .ifEmpty { defendingMetrics.starters.filter { it.primaryPosition != "GK" } }
      .ifEmpty { defendingMetrics.starters }

    var penaltyUsed = false
    var ownGoalUsed = false

    repeat(goalsCount) {
      val minute = pickUniqueMinute(rng, usedMinutes, 3, 90)
      val roll = rng.nextInt(100)
      val eventType = when {
        !penaltyUsed && roll < 13 -> {
          penaltyUsed = true
          MatchEventType.PENALTY
        }
        !ownGoalUsed && defendingOutfield.isNotEmpty() && roll in 13..16 -> {
          ownGoalUsed = true
          MatchEventType.OWN_GOAL
        }
        else -> MatchEventType.GOAL
      }

      when (eventType) {
        MatchEventType.PENALTY -> {
          val designated = scoringMetrics.penaltyTakerId?.let { id -> scoringStarters.firstOrNull { it.id == id } }
          val taker = designated ?: weightedPick(scorerPool, rng) { it.effectiveShooting * 0.65 + it.effectiveReactions * 0.35 }
          val takerName = taker?.let(JerseyNumberEngine::formatNameWithJersey) ?: "مهاجم ${scoringMetrics.club.nameFa}"
          outEvents += MatchEventItem(
            side = scoringSide,
            minute = minute,
            type = MatchEventType.PENALTY,
            playerId = taker?.id.orEmpty(),
            playerName = takerName,
          )
        }
        MatchEventType.OWN_GOAL -> {
          val defender = weightedPick(defendingOutfield, rng) { (110.0 - it.effectiveDefending).coerceAtLeast(10.0) }
          val defName = defender?.let(JerseyNumberEngine::formatNameWithJersey) ?: "مدافع ${defendingMetrics.club.nameFa}"
          outEvents += MatchEventItem(
            side = scoringSide,
            minute = minute,
            type = MatchEventType.OWN_GOAL,
            playerId = defender?.id.orEmpty(),
            playerName = defName,
          )
        }
        else -> {
          val scorer = weightedPick(scorerPool, rng) { it.effectiveShooting * 0.6 + it.effectivePositioning * 0.4 }
          val assisters = assistPool.filter { it.id != scorer?.id }
          val assister = if (assisters.isNotEmpty() && rng.nextInt(100) < 78) {
            weightedPick(assisters, rng) { it.effectivePassing * 0.6 + it.effectiveDribbling * 0.4 }
          } else null
          val scorerName = scorer?.let(JerseyNumberEngine::formatNameWithJersey) ?: "مهاجم ${scoringMetrics.club.nameFa}"
          val assisterName = assister?.let(JerseyNumberEngine::formatNameWithJersey)
          outEvents += MatchEventItem(
            side = scoringSide,
            minute = minute,
            type = MatchEventType.GOAL,
            playerId = scorer?.id.orEmpty(),
            playerName = scorerName,
            assisterId = assister?.id.orEmpty(),
            assisterName = assisterName,
          )
        }
      }
    }
  }

  private fun maybeGenerateInjury(
    side: MatchEventSide,
    metrics: MatchTeamMetrics,
    rng: Random,
    usedMinutes: MutableSet<Int>,
  ): MatchEventItem? {
    if (metrics.starters.isEmpty()) return null
    val stressBonus = ((metrics.tactic.staminaDrainMult - 1.0) * 4.0 + (metrics.strategy.staminaDrainMult - 1.0) * 3.0).roundToInt()
    val chancePct = (10 + stressBonus).coerceIn(7, 16)
    if (rng.nextInt(100) >= chancePct) return null

    val pool = metrics.starters.filter { it.primaryPosition != "GK" }.ifEmpty { metrics.starters }
    val victim = weightedPick(pool, rng) { (120.0 - it.effectiveStamina).coerceAtLeast(15.0) } ?: return null
    val durationMatches = rng.nextInt(1, 3) // Strictly 1 or 2 matches max
    val minute = pickUniqueMinute(rng, usedMinutes, 12, 88)
    return MatchEventItem(
      side = side,
      minute = minute,
      type = MatchEventType.INJURY,
      playerId = victim.id,
      playerName = JerseyNumberEngine.formatNameWithJersey(victim),
      injuryMatches = durationMatches,
    )
  }

  private fun buildHumanSummary(
    homeClub: ClubDto,
    awayClub: ClubDto,
    homeGoals: Int,
    awayGoals: Int,
    home: MatchTeamMetrics,
    away: MatchTeamMetrics,
    events: List<MatchEventItem>,
  ): String {
    val lines = mutableListOf<String>()
    lines += "${homeClub.nameFa} ${JalaliCalendar.toPersianDigits(homeGoals.toString())} - ${JalaliCalendar.toPersianDigits(awayGoals.toString())} ${awayClub.nameFa}"
    lines += "تاکتیک/استراتژی ${homeClub.nameFa}: ${home.tactic.titleFa} / ${home.strategy.titleFa} | ${awayClub.nameFa}: ${away.tactic.titleFa} / ${away.strategy.titleFa}"
    events.forEach { ev ->
      val minFa = JalaliCalendar.toPersianDigits(ev.minute.toString())
      val teamName = if (ev.side == MatchEventSide.HOME) homeClub.nameFa else awayClub.nameFa
      when (ev.type) {
        MatchEventType.GOAL -> {
          val assist = if (!ev.assisterName.isNullOrBlank()) " (پاس گل: ${ev.assisterName})" else ""
          lines += "دقیقه $minFa • $teamName: گل ${ev.playerName}$assist"
        }
        MatchEventType.PENALTY -> lines += "دقیقه $minFa • $teamName: گل پنالتی ${ev.playerName}"
        MatchEventType.OWN_GOAL -> lines += "دقیقه $minFa • $teamName: گل به خودی ${ev.playerName}"
        MatchEventType.INJURY -> lines += "دقیقه $minFa • $teamName: مصدومیت ${ev.playerName} (${JalaliCalendar.toPersianDigits(ev.injuryMatches.toString())} بازی)"
      }
    }
    return lines.joinToString("\n")
  }

  private fun buildPostMatchPlayerUpdates(
    home: MatchTeamMetrics,
    away: MatchTeamMetrics,
    homeInjury: MatchEventItem?,
    awayInjury: MatchEventItem?,
    events: List<MatchEventItem>,
    rng: Random,
  ): List<PlayerPostMatchUpdate> {
    val goalsByPlayer = mutableMapOf<String, Int>()
    val assistsByPlayer = mutableMapOf<String, Int>()
    events.forEach { ev ->
      if (ev.type == MatchEventType.GOAL || ev.type == MatchEventType.PENALTY) {
        if (ev.playerId.isNotBlank()) goalsByPlayer[ev.playerId] = (goalsByPlayer[ev.playerId] ?: 0) + 1
        if (ev.assisterId.isNotBlank()) assistsByPlayer[ev.assisterId] = (assistsByPlayer[ev.assisterId] ?: 0) + 1
      }
    }
    val injuredMap = listOfNotNull(homeInjury, awayInjury).associateBy { it.playerId }

    fun updatesForTeam(metrics: MatchTeamMetrics): List<PlayerPostMatchUpdate> =
      metrics.starters.map { p ->
        val inj = injuredMap[p.id]
        if (inj != null) {
          val droppedEnergy = minOf(p.energy - 35, rng.nextInt(25, 41)).coerceIn(20, 42)
          PlayerPostMatchUpdate(
            playerId = p.id,
            clubId = metrics.club.id,
            nextEnergy = droppedEnergy,
            newInjuryMatches = inj.injuryMatches.coerceIn(1, 2),
            newInjuryStatus = if (inj.injuryMatches >= 2) "moderate" else "minor",
            goalsScoredDelta = goalsByPlayer[p.id] ?: 0,
            assistsDelta = assistsByPlayer[p.id] ?: 0,
          )
        } else {
          val baseDrain = 12.0 * metrics.tactic.staminaDrainMult * metrics.strategy.staminaDrainMult *
            (86.0 / p.effectiveStamina.coerceIn(50.0, 99.0))
          val nextEnergy = (p.energy - baseDrain.roundToInt()).coerceIn(25, 100)
          PlayerPostMatchUpdate(
            playerId = p.id,
            clubId = metrics.club.id,
            nextEnergy = nextEnergy,
            newInjuryMatches = 0,
            newInjuryStatus = "healthy",
            goalsScoredDelta = goalsByPlayer[p.id] ?: 0,
            assistsDelta = assistsByPlayer[p.id] ?: 0,
          )
        }
      }

    return updatesForTeam(home) + updatesForTeam(away)
  }

  private fun weightedPick(pool: List<PlayerDto>, rng: Random, weightFn: (PlayerDto) -> Double): PlayerDto? {
    if (pool.isEmpty()) return null
    val weights = pool.map { weightFn(it).coerceAtLeast(1.0) }
    val total = weights.sum()
    var r = rng.nextDouble() * total
    for (i in pool.indices) {
      r -= weights[i]
      if (r <= 0.0) return pool[i]
    }
    return pool.last()
  }
}
