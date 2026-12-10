package com.example.data.model

import java.text.Normalizer
import kotlin.math.roundToInt

internal object PlayerAttributeBuilder {
  fun normalizeName(name: String): String {
    val decomposed = Normalizer.normalize(name, Normalizer.Form.NFD)
      .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    return decomposed.lowercase().replace("[^a-z0-9]".toRegex(), "")
  }

  private fun round2(v: Double): Double = ((v * 100.0).roundToInt() / 100.0).coerceIn(15.0, 99.0)

  fun inferDetailedPosition(primaryPos: String, slot: Int, explicit: String): String {
    if (explicit.isNotBlank()) return explicit.uppercase()
    return when (primaryPos) {
      "GK" -> "GK"
      "DF" -> when (slot % 4) {
        0 -> "RB"
        1 -> "LB"
        else -> "CB"
      }
      "MF" -> when (slot % 3) {
        0 -> "CDM"
        1 -> "CM"
        else -> "CAM"
      }
      else -> when (slot % 4) {
        0 -> "RW"
        1 -> "LW"
        else -> "ST"
      }
    }
  }

  fun buildRecord(
    id: String,
    clubId: String,
    clubNameFa: String,
    leagueCode: String,
    nameFa: String,
    nameOriginal: String,
    primaryPos: String,
    detailedPos: String,
    slot: Int,
    targetOvr: Int,
    age: Int,
    nationalityFa: String,
    freeAgent: Boolean,
    leagueTierMap: Map<String, Double>,
  ): PlayerSeedRecord {
    val o = targetOvr.coerceIn(55, 93).toDouble()
    val ageClamped = age.coerceIn(17, 43)
    val jitter = ((normalizeName(nameOriginal).hashCode() and 0x7) - 3) * 0.14

    var pace = when (detailedPos) {
      "GK" -> o - 28.0
      "LB", "RB", "LWB", "RWB" -> o + 3.0
      "CB" -> o - 6.0
      "CDM" -> o - 6.0
      "CM" -> o - 2.0
      "CAM", "LM", "RM" -> o + 2.0
      "LW", "RW" -> o + 5.0
      else -> o + 1.5
    } + jitter

    var shooting = when (detailedPos) {
      "GK" -> o - 48.0
      "CB", "LB", "RB", "LWB", "RWB" -> o - 18.0
      "CDM" -> o - 10.0
      "CM" -> o - 3.0
      "CAM" -> o + 2.0
      "LW", "RW", "LM", "RM" -> o + 1.0
      else -> o + 5.0
    } + jitter

    var passing = when (detailedPos) {
      "GK" -> o - 16.0
      "CB" -> o - 8.0
      "LB", "RB", "LWB", "RWB" -> o - 2.0
      "CDM" -> o + 2.0
      "CM", "CAM" -> o + 4.5
      "LW", "RW", "LM", "RM" -> o + 1.0
      else -> o - 6.0
    } - jitter * 0.5

    var dribbling = when (detailedPos) {
      "GK" -> o - 40.0
      "CB" -> o - 16.0
      "LB", "RB", "LWB", "RWB" -> o - 3.0
      "CDM" -> o - 4.0
      "CM" -> o + 1.5
      "CAM", "LW", "RW", "LM", "RM" -> o + 4.5
      else -> o + 1.0
    } + jitter * 0.6

    var ballControl = when (detailedPos) {
      "GK" -> o - 32.0
      "CB" -> o - 12.0
      "LB", "RB", "LWB", "RWB" -> o - 2.0
      "CDM", "CM", "CAM" -> o + 3.5
      "LW", "RW", "LM", "RM" -> o + 4.0
      else -> o + 2.0
    }

    var defending = when (detailedPos) {
      "GK" -> o - 44.0
      "CB" -> o + 4.5
      "LB", "RB", "LWB", "RWB" -> o + 2.0
      "CDM" -> o + 2.5
      "CM" -> o - 6.0
      "CAM", "LM", "RM" -> o - 16.0
      else -> o - 32.0
    }

    var tackling = when (detailedPos) {
      "GK" -> o - 46.0
      "CB" -> o + 4.0
      "LB", "RB", "LWB", "RWB" -> o + 2.5
      "CDM" -> o + 3.0
      "CM" -> o - 5.0
      else -> o - 34.0
    }

    var physical = when (detailedPos) {
      "GK" -> o - 6.0
      "CB" -> o + 3.5
      "LB", "RB", "CDM" -> o + 1.0
      "ST" -> o + 1.5
      else -> o - 3.5
    }

    var stamina = when (detailedPos) {
      "GK" -> o - 14.0
      "LB", "RB", "LWB", "RWB", "CDM", "CM" -> o + 3.0
      else -> o - 1.0
    } - (if (ageClamped >= 34) (ageClamped - 33) * 2.2 else 0.0)

    var positioning = when (detailedPos) {
      "GK" -> o + 0.5
      "CB" -> o + 2.5
      "ST" -> o + 3.5
      "CAM", "CM", "CDM" -> o + 1.5
      else -> o
    }

    var reactions = o + (if (ageClamped >= 28) 1.5 else 0.5)
    var goalkeeping = if (primaryPos == "GK") o + 2.2 else 16.0

    fun assembleTemp() = PlayerDto(
      primaryPosition = primaryPos,
      detailedPosition = detailedPos,
      age = ageClamped,
      ovr = targetOvr,
      paceExact = round2(pace),
      shootingExact = round2(shooting),
      passingExact = round2(passing),
      defendingExact = round2(defending),
      physicalExact = round2(physical),
      dribblingExact = round2(dribbling),
      goalkeepingExact = round2(goalkeeping),
      ballControl = round2(ballControl),
      stamina = round2(stamina),
      tackling = round2(tackling),
      positioning = round2(positioning),
      reactions = round2(reactions),
    )

    val diff = o - TrainingAndValuationEngine.computeExactOvr(assembleTemp())
    when (primaryPos) {
      "GK" -> {
        goalkeeping += diff * 1.15
        reactions += diff * 0.85
        positioning += diff * 0.65
      }
      "DF" -> {
        defending += diff
        tackling += diff
        positioning += diff
        physical += diff * 0.85
        pace += diff * 0.6
      }
      "MF" -> {
        passing += diff
        ballControl += diff
        dribbling += diff
        positioning += diff * 0.8
        stamina += diff * 0.8
      }
      else -> {
        shooting += diff
        positioning += diff
        pace += diff * 0.9
        dribbling += diff * 0.9
        ballControl += diff * 0.8
      }
    }

    val finalPace = round2(pace)
    val finalShooting = round2(shooting)
    val finalPassing = round2(passing)
    val finalDefending = round2(defending)
    val finalPhysical = round2(physical)
    val finalDribbling = round2(dribbling)
    val finalGk = round2(goalkeeping)
    val finalBallControl = round2(ballControl)
    val finalStamina = round2(stamina)
    val finalTackling = round2(tackling)
    val finalPositioning = round2(positioning)
    val finalReactions = round2(reactions)

    val tempFinal = PlayerDto(
      id = id,
      primaryPosition = primaryPos,
      detailedPosition = detailedPos,
      age = ageClamped,
      ovr = targetOvr,
      paceExact = finalPace,
      shootingExact = finalShooting,
      passingExact = finalPassing,
      defendingExact = finalDefending,
      physicalExact = finalPhysical,
      dribblingExact = finalDribbling,
      goalkeepingExact = finalGk,
      ballControl = finalBallControl,
      stamina = finalStamina,
      tackling = finalTackling,
      positioning = finalPositioning,
      reactions = finalReactions,
    )
    val ovrExact = TrainingAndValuationEngine.computeExactOvr(tempFinal)
    val finalOvr = targetOvr.coerceIn(45, 93)
    val potential = when {
      ageClamped <= 20 -> (finalOvr + 9).coerceAtMost(95)
      ageClamped <= 23 -> (finalOvr + 6).coerceAtMost(94)
      ageClamped <= 26 -> (finalOvr + 3).coerceAtMost(94)
      else -> finalOvr
    }
    val talent = (finalOvr + (if (ageClamped <= 22) 8 else 2)).coerceIn(55, 97)
    val leagueTier = if (freeAgent) 0.82 else (leagueTierMap[leagueCode] ?: 0.85)
    val popularity = TrainingAndValuationEngine.computeSuggestedPopularity(finalOvr, leagueTier, ageClamped)
    val valuation = TrainingAndValuationEngine.computeSmartValuation(
      tempFinal.copy(
        ovr = finalOvr,
        ovrExact = ovrExact,
        popularityScore = popularity,
        potentialOvr = potential,
        contractYears = if (freeAgent) 0 else if (ageClamped >= 30) 2 else 3,
      ),
      leagueQualityTier = leagueTier,
    )

    val shirtNumber = if (freeAgent) {
      JerseyNumberEngine.UNASSIGNED_JERSEY_NUMBER
    } else {
      when (detailedPos) {
        "GK" -> if (slot == 1) 1 else 12 + (slot % 12)
        "RB" -> 2
        "LB" -> 3
        "CB" -> 4 + (slot % 3)
        "CDM" -> 6
        "CM" -> 8
        "CAM" -> 10
        "LW", "LM" -> 11
        "RW", "RM" -> 7
        "ST" -> 9
        else -> (slot % 98) + 1
      }
    }

    return PlayerSeedRecord(
      id = id,
      clubId = clubId,
      clubNameFa = clubNameFa,
      leagueCode = leagueCode,
      nameFa = nameFa,
      nameOriginal = nameOriginal,
      age = ageClamped,
      nationalityFa = nationalityFa,
      primaryPosition = primaryPos,
      detailedPosition = detailedPos,
      shirtNumber = shirtNumber,
      ovr = finalOvr,
      ovrExact = ovrExact,
      pace = finalPace.roundToInt().coerceIn(15, 99),
      shooting = finalShooting.roundToInt().coerceIn(15, 99),
      passing = finalPassing.roundToInt().coerceIn(15, 99),
      defending = finalDefending.roundToInt().coerceIn(15, 99),
      physical = finalPhysical.roundToInt().coerceIn(15, 99),
      dribbling = finalDribbling.roundToInt().coerceIn(15, 99),
      goalkeeping = finalGk.roundToInt().coerceIn(15, 99),
      paceExact = finalPace,
      shootingExact = finalShooting,
      passingExact = finalPassing,
      defendingExact = finalDefending,
      physicalExact = finalPhysical,
      dribblingExact = finalDribbling,
      goalkeepingExact = finalGk,
      ballControl = finalBallControl,
      stamina = finalStamina,
      tackling = finalTackling,
      positioning = finalPositioning,
      reactions = finalReactions,
      talentRating = talent,
      potentialOvr = potential,
      diamondPrice = valuation.diamondPrice,
      salaryTokens = valuation.weeklySalaryCoins,
      popularityScore = popularity,
      marketValueMin = valuation.minCoinValue.coerceAtMost(480_000L),
      marketValueMax = valuation.maxCoinValue.coerceAtMost(500_000L),
      freeAgent = freeAgent,
    )
  }
}
