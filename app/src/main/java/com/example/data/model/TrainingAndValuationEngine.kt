package com.example.data.model

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class PlayerAttributeKey(
  val key: String,
  val titleFa: String,
  val shortFa: String,
) {
  SHOOTING("shooting", "شوت", "SHO"),
  PASSING("passing", "پاس", "PAS"),
  DRIBBLING("dribbling", "دریبل", "DRI"),
  BALL_CONTROL("ballControl", "کنترل توپ", "CTR"),
  PACE("pace", "سرعت", "PAC"),
  PHYSICAL("physical", "قدرت بدنی", "PHY"),
  STAMINA("stamina", "استقامت", "STA"),
  DEFENDING("defending", "دفاع", "DEF"),
  TACKLING("tackling", "تکل", "TAK"),
  POSITIONING("positioning", "جای‌گیری", "POS"),
  REACTIONS("reactions", "واکنش", "REA"),
  GOALKEEPING("goalkeeping", "مهارت دروازه‌بانی", "GKP");

  fun readFrom(player: PlayerDto): Double =
    when (this) {
      SHOOTING -> player.effectiveShooting
      PASSING -> player.effectivePassing
      DRIBBLING -> player.effectiveDribbling
      BALL_CONTROL -> player.effectiveBallControl
      PACE -> player.effectivePace
      PHYSICAL -> player.effectivePhysical
      STAMINA -> player.effectiveStamina
      DEFENDING -> player.effectiveDefending
      TACKLING -> player.effectiveTackling
      POSITIONING -> player.effectivePositioning
      REACTIONS -> player.effectiveReactions
      GOALKEEPING -> player.effectiveGoalkeeping
    }

  companion object {
    fun fromKey(key: String): PlayerAttributeKey = entries.firstOrNull { it.key == key } ?: PASSING
  }
}

data class ValuationBreakdown(
  val baseCoinValue: Long,
  val minCoinValue: Long,
  val maxCoinValue: Long,
  val diamondPrice: Int,
  val weeklySalaryCoins: Long,
  val popularityScore: Int,
  val fameLabelFa: String,
)

data class TrainingPlayerPreview(
  val playerId: String,
  val playerName: String,
  val eligible: Boolean,
  val blockReasonFa: String? = null,
  val expectedAttributeDeltas: Map<PlayerAttributeKey, Double> = emptyMap(),
  val expectedNewOvrExact: Double = 0.0,
)

data class TrainingSessionQuote(
  val clubLevel: TrainingClubLevelSpec,
  val program: TrainingProgram,
  val activeCoach: FixedCoachSpec?,
  val totalCoinCost: Long,
  val facilityBonusNoteFa: String,
  val playerPreviews: List<TrainingPlayerPreview>,
  val isValid: Boolean,
  val validationErrorFa: String? = null,
)

object TrainingAndValuationEngine {

  fun canTrainForGrowth(player: PlayerDto): Boolean =
    !player.retired && player.age < 35

  fun trainingBlockReasonFa(player: PlayerDto): String? =
    when {
      player.retired -> "بازیکن بازنشسته شده است."
      player.age >= 35 -> "از سن ۳۵ سالگی به بعد تمرین با هدف رشد ویژگی غیرفعال است (در مسابقات قابل استفاده است)."
      else -> null
    }

  fun computeExactOvr(player: PlayerDto): Double {
    val raw = when (player.primaryPosition) {
      "GK" ->
        player.effectiveGoalkeeping * 0.56 +
          player.effectiveReactions * 0.20 +
          player.effectivePositioning * 0.12 +
          player.effectivePassing * 0.06 +
          player.effectivePhysical * 0.06

      "DF" ->
        player.effectiveDefending * 0.24 +
          player.effectiveTackling * 0.20 +
          player.effectivePositioning * 0.16 +
          player.effectivePhysical * 0.14 +
          player.effectivePace * 0.10 +
          player.effectivePassing * 0.07 +
          player.effectiveReactions * 0.05 +
          player.effectiveStamina * 0.04

      "MF" ->
        player.effectivePassing * 0.20 +
          player.effectiveBallControl * 0.18 +
          player.effectiveDribbling * 0.14 +
          player.effectivePositioning * 0.12 +
          player.effectiveStamina * 0.12 +
          player.effectiveShooting * 0.10 +
          player.effectiveDefending * 0.06 +
          player.effectivePace * 0.04 +
          player.effectiveReactions * 0.04

      else -> // FW
        player.effectiveShooting * 0.24 +
          player.effectivePositioning * 0.16 +
          player.effectivePace * 0.16 +
          player.effectiveDribbling * 0.14 +
          player.effectiveBallControl * 0.12 +
          player.effectivePassing * 0.08 +
          player.effectiveReactions * 0.05 +
          player.effectivePhysical * 0.03 +
          player.effectiveStamina * 0.02
    }
    return ((raw * 100.0).roundToInt() / 100.0).coerceIn(40.0, 99.0)
  }

  fun ageEfficiencyFactor(age: Int): Double =
    when {
      age <= 19 -> 1.32
      age in 20..24 -> 1.18
      age in 25..28 -> 0.90
      age in 29..32 -> 0.55
      age in 33..34 -> 0.24
      else -> 0.0
    }

  private fun coachBonusMultiplier(
    coach: FixedCoachSpec?,
    attr: PlayerAttributeKey,
    playerAge: Int,
  ): Double {
    if (coach == null) return 0.78
    val ovrFactor = 0.68 + ((coach.ovr - 45).coerceAtLeast(0) / 100.0) * 1.35
    val specialtyBonus = when (coach.specialty) {
      CoachSpecialty.OFFENSIVE ->
        if (attr in setOf(PlayerAttributeKey.SHOOTING, PlayerAttributeKey.PASSING, PlayerAttributeKey.DRIBBLING, PlayerAttributeKey.BALL_CONTROL)) 0.24 else 0.0
      CoachSpecialty.DEFENSIVE ->
        if (attr in setOf(PlayerAttributeKey.DEFENDING, PlayerAttributeKey.TACKLING, PlayerAttributeKey.POSITIONING)) 0.24 else 0.0
      CoachSpecialty.FITNESS ->
        if (attr in setOf(PlayerAttributeKey.PACE, PlayerAttributeKey.PHYSICAL, PlayerAttributeKey.STAMINA)) 0.24 else 0.0
      CoachSpecialty.GOALKEEPING ->
        if (attr in setOf(PlayerAttributeKey.GOALKEEPING, PlayerAttributeKey.REACTIONS)) 0.28 else 0.0
      CoachSpecialty.YOUTH ->
        if (playerAge <= 23) 0.30 else 0.06
    }
    return ovrFactor + specialtyBonus
  }

  fun computeExpectedAttributeDelta(
    player: PlayerDto,
    attr: PlayerAttributeKey,
    clubLevel: TrainingClubLevelSpec,
    program: TrainingProgram,
    coach: FixedCoachSpec?,
  ): Double {
    if (!canTrainForGrowth(player)) return 0.0
    val ageFactor = ageEfficiencyFactor(player.age)
    val talentFactor = 0.78 + (player.talentRating.coerceIn(45, 99) / 100.0) * 0.45
    val currentVal = attr.readFrom(player)
    val potentialCeiling = maxOf(player.potentialOvr.toDouble(), player.ovr.toDouble() + 2.0)
    val headroom = (potentialCeiling - currentVal).coerceAtLeast(0.5)
    val potentialDampen = (headroom / 14.0).coerceIn(0.22, 1.20)
    val fatigueFactor = when {
      player.energy >= 80 -> 1.05
      player.energy >= 55 -> 0.92
      player.energy >= 35 -> 0.75
      else -> 0.55
    }
    val coachMult = coachBonusMultiplier(coach, attr, player.age)
    val rawDelta = 0.16 * clubLevel.efficiencyMultiplier * program.efficiencyMultiplier *
      ageFactor * talentFactor * potentialDampen * fatigueFactor * coachMult
    return ((rawDelta.coerceIn(0.04, 0.95) * 100.0).roundToInt() / 100.0)
  }

  fun computeTrainingQuote(
    club: ClubDto,
    players: List<PlayerDto>,
    attributesByPlayerId: Map<String, List<PlayerAttributeKey>>,
    program: TrainingProgram,
    activeCoach: FixedCoachSpec?,
  ): TrainingSessionQuote {
    val levelSpec = CoachesCatalog.levelSpec(club.trainingClubLevel)
    if (players.isEmpty()) {
      return TrainingSessionQuote(levelSpec, program, activeCoach, 0L, levelSpec.facilitiesNoteFa, emptyList(), false, "حداقل یک بازیکن انتخاب کنید.")
    }
    if (players.size > levelSpec.maxPlayersPerSession) {
      return TrainingSessionQuote(
        levelSpec, program, activeCoach, 0L, levelSpec.facilitiesNoteFa, emptyList(), false,
        "ظرفیت باشگاه تمرینی سطح ${levelSpec.level} حداکثر ${levelSpec.maxPlayersPerSession} بازیکن است.",
      )
    }

    var totalSelectedAttrs = 0
    val previews = players.map { p ->
      val chosenAttrs = attributesByPlayerId[p.id].orEmpty().distinct()
      val reason = trainingBlockReasonFa(p)
      if (reason != null) {
        TrainingPlayerPreview(p.id, p.nameFa, eligible = false, blockReasonFa = reason)
      } else if (chosenAttrs.isEmpty()) {
        TrainingPlayerPreview(p.id, p.nameFa, eligible = false, blockReasonFa = "ویژگی هدف برای این بازیکن انتخاب نشده است.")
      } else if (chosenAttrs.size > levelSpec.maxAttributesPerPlayer) {
        TrainingPlayerPreview(
          p.id, p.nameFa, eligible = false,
          blockReasonFa = "حداکثر ${levelSpec.maxAttributesPerPlayer} ویژگی برای هر بازیکن در سطح ${levelSpec.level} مجاز است.",
        )
      } else {
        totalSelectedAttrs += chosenAttrs.size
        val deltas = chosenAttrs.associateWith { attr ->
          computeExpectedAttributeDelta(p, attr, levelSpec, program, activeCoach)
        }
        val simulated = applyAttributeDeltasOnly(p, deltas)
        TrainingPlayerPreview(
          playerId = p.id,
          playerName = p.nameFa,
          eligible = true,
          expectedAttributeDeltas = deltas,
          expectedNewOvrExact = computeExactOvr(simulated),
        )
      }
    }

    val anyError = previews.firstOrNull { !it.eligible }?.blockReasonFa
    val facilityFactor = 1.0 + (club.facilityLevel.coerceIn(1, 10) - 1) * 0.03
    val rawCost = (totalSelectedAttrs * levelSpec.baseCostPerAttribute * program.costMultiplier * facilityFactor).roundToInt().toLong()
    val valid = anyError == null && totalSelectedAttrs > 0
    return TrainingSessionQuote(
      clubLevel = levelSpec,
      program = program,
      activeCoach = activeCoach,
      totalCoinCost = rawCost,
      facilityBonusNoteFa = levelSpec.facilitiesNoteFa,
      playerPreviews = previews,
      isValid = valid,
      validationErrorFa = anyError,
    )
  }

  private fun applyAttributeDeltasOnly(
    player: PlayerDto,
    deltas: Map<PlayerAttributeKey, Double>,
  ): PlayerDto {
    var updated = player
    deltas.forEach { (attr, delta) ->
      val next = (attr.readFrom(updated) + delta).coerceIn(15.0, 99.0)
      val roundedDouble = (next * 100.0).roundToInt() / 100.0
      val roundedInt = roundedDouble.roundToInt().coerceIn(15, 99)
      updated = when (attr) {
        PlayerAttributeKey.SHOOTING -> updated.copy(shootingExact = roundedDouble, shooting = roundedInt)
        PlayerAttributeKey.PASSING -> updated.copy(passingExact = roundedDouble, passing = roundedInt)
        PlayerAttributeKey.DRIBBLING -> updated.copy(dribblingExact = roundedDouble, dribbling = roundedInt)
        PlayerAttributeKey.BALL_CONTROL -> updated.copy(ballControl = roundedDouble)
        PlayerAttributeKey.PACE -> updated.copy(paceExact = roundedDouble, pace = roundedInt)
        PlayerAttributeKey.PHYSICAL -> updated.copy(physicalExact = roundedDouble, physical = roundedInt)
        PlayerAttributeKey.STAMINA -> updated.copy(stamina = roundedDouble)
        PlayerAttributeKey.DEFENDING -> updated.copy(defendingExact = roundedDouble, defending = roundedInt)
        PlayerAttributeKey.TACKLING -> updated.copy(tackling = roundedDouble)
        PlayerAttributeKey.POSITIONING -> updated.copy(positioning = roundedDouble)
        PlayerAttributeKey.REACTIONS -> updated.copy(reactions = roundedDouble)
        PlayerAttributeKey.GOALKEEPING -> updated.copy(goalkeepingExact = roundedDouble, goalkeeping = roundedInt)
      }
    }
    return updated
  }

  fun applyTrainingSessionToPlayer(
    player: PlayerDto,
    deltas: Map<PlayerAttributeKey, Double>,
    program: TrainingProgram,
    leagueQualityTier: Double,
  ): PlayerDto {
    if (!canTrainForGrowth(player)) return player
    val withAttrs = applyAttributeDeltasOnly(player, deltas)
    val newOvrExact = computeExactOvr(withAttrs)
    val newOvrInt = newOvrExact.roundToInt().coerceIn(45, 99)
    val newEnergy = (withAttrs.energy - program.energyCost).coerceIn(15, 100)
    val temp = withAttrs.copy(
      ovrExact = newOvrExact,
      ovr = newOvrInt,
      energy = newEnergy,
      trainingGrowthUsed = withAttrs.trainingGrowthUsed + 1,
    )
    val valuation = computeSmartValuation(temp, leagueQualityTier)
    return temp.copy(
      popularityScore = valuation.popularityScore,
      marketValueMin = valuation.minCoinValue,
      marketValueMax = valuation.maxCoinValue,
      diamondPrice = valuation.diamondPrice,
      salaryTokens = valuation.weeklySalaryCoins,
    )
  }

  fun applySeasonalProgression(
    player: PlayerDto,
    leagueQualityTier: Double,
    seed: Long = System.currentTimeMillis() + player.id.hashCode(),
  ): PlayerDto {
    val rng = Random(seed)
    val nextAge = (player.age + 1).coerceAtMost(43)
    val statScore = (player.goalsCount * 1.2 + player.assistsCount * 0.9)
    val fitnessResilience = (player.effectiveStamina / 100.0) * 0.5 + (player.energy / 100.0) * 0.5
    val injuryPenalty = if (player.injuryStatus == "healthy") 0.0 else 0.35

    val avgAttrShift: Double = when {
      nextAge <= 23 -> {
        val growth = 0.25 + (player.talentRating / 100.0) * 0.85 + rng.nextDouble(0.0, 0.35)
        growth - injuryPenalty
      }
      nextAge in 24..28 -> {
        ((statScore * 0.04) + rng.nextDouble(-0.15, 0.28) - injuryPenalty).coerceIn(-0.4, 0.45)
      }
      nextAge in 29..32 -> {
        val base = -0.22 + (fitnessResilience - 0.7) * 0.35 + (statScore * 0.03) - injuryPenalty
        (base + rng.nextDouble(-0.25, 0.15)).coerceIn(-0.9, 0.2)
      }
      else -> {
        val ageSeverity = ((nextAge - 32).coerceAtLeast(1) * 0.24)
        val base = -ageSeverity + (fitnessResilience * 0.25) + (statScore * 0.02) - injuryPenalty
        (base + rng.nextDouble(-0.35, 0.10)).coerceIn(-1.85, -0.15)
      }
    }

    val updated = if (player.primaryPosition == "GK") {
      applyAttributeDeltasOnly(
        player,
        mapOf(
          PlayerAttributeKey.GOALKEEPING to avgAttrShift * 0.75,
          PlayerAttributeKey.REACTIONS to avgAttrShift * 0.9,
          PlayerAttributeKey.POSITIONING to avgAttrShift * 0.5,
          PlayerAttributeKey.PACE to avgAttrShift * 1.1,
        ),
      )
    } else {
      applyAttributeDeltasOnly(
        player,
        mapOf(
          PlayerAttributeKey.PACE to avgAttrShift * 1.15,
          PlayerAttributeKey.STAMINA to avgAttrShift * 1.05,
          PlayerAttributeKey.SHOOTING to avgAttrShift * 0.80,
          PlayerAttributeKey.PASSING to avgAttrShift * 0.75,
          PlayerAttributeKey.DRIBBLING to avgAttrShift * 0.85,
          PlayerAttributeKey.DEFENDING to avgAttrShift * 0.80,
          PlayerAttributeKey.TACKLING to avgAttrShift * 0.80,
          PlayerAttributeKey.PHYSICAL to avgAttrShift * 0.90,
          PlayerAttributeKey.POSITIONING to avgAttrShift * 0.65,
        ),
      )
    }

    val newOvrExact = computeExactOvr(updated)
    val newOvr = newOvrExact.roundToInt().coerceIn(45, 99)
    val agedPlayer = updated.copy(
      age = nextAge,
      ovrExact = newOvrExact,
      ovr = newOvr,
      retired = nextAge >= 41 && newOvr < 62,
      seasonProgressApplied = player.seasonProgressApplied + 1,
    )
    val valuation = computeSmartValuation(agedPlayer, leagueQualityTier)
    return agedPlayer.copy(
      popularityScore = valuation.popularityScore,
      marketValueMin = valuation.minCoinValue,
      marketValueMax = valuation.maxCoinValue,
      diamondPrice = valuation.diamondPrice,
      salaryTokens = valuation.weeklySalaryCoins,
    )
  }

  fun computeSuggestedPopularity(ovr: Int, leagueQualityTier: Double, age: Int): Int {
    val tierBonus = ((leagueQualityTier - 0.75) * 32.0).roundToInt().coerceAtLeast(0)
    val agePeakBonus = if (age in 21..30) 4 else if (age > 34) -2 else 0
    val eliteBonus = if (ovr >= 88) (ovr - 87) * 3 else 0
    return (ovr - 11 + tierBonus + agePeakBonus + eliteBonus).coerceIn(32, 99)
  }

  fun computeSmartValuation(player: PlayerDto, leagueQualityTier: Double = 0.90): ValuationBreakdown {
    val ovr = player.effectiveOvrExact
    val effectivePopularity =
      if (player.popularityScore > 0) player.popularityScore
      else computeSuggestedPopularity(ovr.roundToInt(), leagueQualityTier, player.age)

    val expBase = when {
      ovr >= 85.0 -> 68_000.0 + ((ovr - 85.0).pow(1.42) * 14_500.0)
      ovr >= 78.0 -> 13_500.0 + ((ovr - 78.0) * 5_600.0)
      ovr >= 70.0 -> 2_600.0 + ((ovr - 70.0) * 1_250.0)
      else -> (650.0 + (ovr - 55.0).coerceAtLeast(0.0) * 120.0)
    }

    val fameMultiplier = 0.80 + (effectivePopularity / 100.0) * 0.56
    val isEliteProspect = player.age <= 22 && player.potentialOvr >= 86
    val ageMultiplier = when {
      player.age <= 20 && isEliteProspect -> 1.32
      player.age <= 20 -> 1.24
      player.age in 21..25 -> if (isEliteProspect) 1.22 else 1.15
      player.age in 26..28 -> 1.06
      player.age in 29..31 -> 0.85
      player.age in 32..34 -> 0.64
      else -> 0.44
    }
    val potentialGap = (player.potentialOvr - ovr).coerceAtLeast(0.0)
    val potentialMultiplier = 1.0 + (potentialGap * 0.032).coerceAtMost(0.32)
    val rarityMultiplier = when {
      ovr >= 90.0 -> 1.18
      ovr >= 87.0 -> 1.10
      ovr >= 85.0 -> 1.05
      else -> 1.0
    }
    val positionMultiplier = when (player.primaryPosition) {
      "FW" -> 1.08
      "MF" -> 1.04
      "DF" -> 0.97
      else -> 0.92
    }
    val contractMultiplier = 0.92 + (player.contractYears.coerceIn(0, 5) * 0.03)
    val formBonus = 1.0 + ((player.goalsCount * 0.014 + player.assistsCount * 0.010).coerceAtMost(0.32))
    val leagueMult = (0.80 + leagueQualityTier.coerceIn(0.75, 1.05) * 0.22)

    val rawCoins = (expBase * fameMultiplier * ageMultiplier * potentialMultiplier * rarityMultiplier *
      positionMultiplier * contractMultiplier * formBonus * leagueMult).roundToInt().toLong()
    val baseCoins = rawCoins.coerceIn(600L, 340_000L)
    val minCoins = ((baseCoins * 0.78).toLong() / 50L * 50L).coerceAtLeast(500L)
    val maxCoins = (((baseCoins * 1.38).toLong() / 50L * 50L).coerceAtLeast(minCoins + 300L)).coerceAtMost(495_000L)

    val eligibleForDiamonds = ovr >= 85.0 || (player.age <= 22 && player.potentialOvr >= 86 && ovr >= 81.0)
    val diamondPrice = if (eligibleForDiamonds) {
      val ovrDiamonds = ((ovr - 84.0).coerceAtLeast(1.0) * 18.0) + 48.0
      val youthBoost = if (player.age <= 22 && player.potentialOvr >= 86) {
        ((player.potentialOvr - 84).coerceAtLeast(1) * 5.5)
      } else {
        0.0
      }
      val fameBoost = (effectivePopularity - 74).coerceAtLeast(0) * 1.5
      val perfBoost = (player.goalsCount * 0.8 + player.assistsCount * 0.6).coerceAtMost(14.0)
      val posBoost = when (player.primaryPosition) {
        "FW" -> 6.0
        "MF" -> 3.0
        else -> 0.0
      }
      (ovrDiamonds + youthBoost + fameBoost + perfBoost + posBoost).roundToInt().coerceIn(50, 260)
    } else {
      0
    }

    val salaryCoins = (baseCoins / 120L).coerceIn(90L, 2800L)
    return ValuationBreakdown(
      baseCoinValue = baseCoins,
      minCoinValue = minCoins,
      maxCoinValue = maxCoins,
      diamondPrice = diamondPrice,
      weeklySalaryCoins = salaryCoins,
      popularityScore = effectivePopularity.coerceIn(30, 99),
      fameLabelFa = player.fameTierTitleFa,
    )
  }

  fun computeSellCoinRange(player: PlayerDto, leagueQualityTier: Double = 0.90): ClosedRange<Long> {
    val v = computeSmartValuation(player, leagueQualityTier)
    val minVal = maxOf(500L, minOf(v.minCoinValue, player.marketValueMin.takeIf { it >= 500L } ?: v.minCoinValue))
    val maxVal = maxOf(minVal + 500L, maxOf(v.maxCoinValue, player.marketValueMax)).coerceAtMost(495_000L)
    return minVal..maxVal
  }

  fun computeSellDiamondRange(player: PlayerDto, leagueQualityTier: Double = 0.90): IntRange {
    val v = computeSmartValuation(player, leagueQualityTier)
    val base = maxOf(v.diamondPrice, player.diamondPrice)
    if (base <= 0) return 0..0
    val minD = ((base * 0.80).roundToInt()).coerceAtLeast(35)
    val maxD = ((base * 1.35).roundToInt()).coerceAtLeast(minD + 15).coerceAtMost(350)
    return minD..maxD
  }
}
