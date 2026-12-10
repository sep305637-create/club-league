package com.example.data.model

import com.example.util.JalaliCalendar
import kotlin.math.abs

enum class MatchEventType(val code: String, val titleFa: String) {
  GOAL("G", "گل"),
  PENALTY("P", "پنالتی"),
  OWN_GOAL("O", "گل به خودی"),
  INJURY("I", "مصدومیت");

  companion object {
    fun fromCode(code: String): MatchEventType =
      entries.firstOrNull { it.code == code } ?: GOAL
  }
}

enum class MatchEventSide(val code: String) {
  HOME("H"),
  AWAY("A");

  companion object {
    fun fromCode(code: String): MatchEventSide =
      if (code == "A") AWAY else HOME
  }
}

data class MatchEventItem(
  val side: MatchEventSide,
  val minute: Int,
  val type: MatchEventType,
  val playerId: String = "",
  val playerName: String,
  val assisterId: String = "",
  val assisterName: String? = null,
  val injuryMatches: Int = 0,
)

data class PlayerPostMatchUpdate(
  val playerId: String,
  val clubId: String,
  val nextEnergy: Int,
  val newInjuryMatches: Int = 0,
  val newInjuryStatus: String = "healthy",
  val goalsScoredDelta: Int = 0,
  val assistsDelta: Int = 0,
)

data class TeamMatchPowerBreakdown(
  val startingXiOvrScore: Double,
  val energyScore: Double,
  val tacticsStrategyScore: Double,
  val upsetFactorScore: Double,
  val realismBalanceScore: Double,
  val totalPower: Double,
)

data class EnergyDrinkOptionSpec(
  val tier: Int,
  val titleFa: String,
  val deltaPercent: Int,
  val expectedEnergyAfter: Int,
  val coinCost: Long,
  val diamondCost: Long,
  val isDiamondCurrency: Boolean,
  val priceLabelFa: String,
  val gainLabelFa: String,
)

object EnergyDrinkEngine {
  const val TIER1_BASE_PERCENT = 20
  const val TIER1_BASE_COIN_COST = 500L
  const val TIER2_BASE_PERCENT = 50
  const val TIER2_FIXED_DIAMOND_COST = 3L

  fun buildOptionsForEnergy(currentEnergy: Int): List<EnergyDrinkOptionSpec> {
    val clamped = currentEnergy.coerceIn(0, 100)
    if (clamped >= 100) return emptyList()
    val missing = 100 - clamped

    val options = mutableListOf<EnergyDrinkOptionSpec>()

    // Tier 1: +20% for 500 FC Coin; if energy > 80 -> "تکمیل انرژی تا ۱۰۰٪" with proportional reduced coin price
    val tier1Gain = minOf(TIER1_BASE_PERCENT, missing)
    val tier1CoinCost = if (clamped > 80) {
      ((missing * TIER1_BASE_COIN_COST) + (TIER1_BASE_PERCENT / 2)) / TIER1_BASE_PERCENT
    } else {
      TIER1_BASE_COIN_COST
    }
    val tier1Title = if (clamped > 80) "سطح ۱ • تکمیل انرژی تا ۱۰۰٪" else "سطح ۱ • نوشیدنی انرژی‌زا"
    val tier1GainLabel = if (clamped > 80) {
      "تکمیل تا ۱۰۰٪ (+${JalaliCalendar.toPersianDigits(tier1Gain.toString())}٪)"
    } else {
      "+${JalaliCalendar.toPersianDigits(tier1Gain.toString())}٪ انرژی"
    }
    options += EnergyDrinkOptionSpec(
      tier = 1,
      titleFa = tier1Title,
      deltaPercent = tier1Gain,
      expectedEnergyAfter = (clamped + tier1Gain).coerceAtMost(100),
      coinCost = tier1CoinCost.coerceAtLeast(25L),
      diamondCost = 0L,
      isDiamondCurrency = false,
      priceLabelFa = "${JalaliCalendar.toPersianDigits(tier1CoinCost.coerceAtLeast(25L).toString())} FC Coin",
      gainLabelFa = tier1GainLabel,
    )

    // Tier 2: +50% for fixed 3 diamonds; HIDDEN when energy > 80. If 51..80 -> adapted gain +(100-energy)%, price stays 3 diamonds.
    if (clamped <= 80) {
      val tier2Gain = minOf(TIER2_BASE_PERCENT, missing)
      val tier2GainLabel = if (missing < TIER2_BASE_PERCENT) {
        "+${JalaliCalendar.toPersianDigits(tier2Gain.toString())}٪ (تکمیل تا ۱۰۰٪)"
      } else {
        "+${JalaliCalendar.toPersianDigits(tier2Gain.toString())}٪ انرژی"
      }
      options += EnergyDrinkOptionSpec(
        tier = 2,
        titleFa = "سطح ۲ • نوشیدنی انرژی ویژه",
        deltaPercent = tier2Gain,
        expectedEnergyAfter = (clamped + tier2Gain).coerceAtMost(100),
        coinCost = 0L,
        diamondCost = TIER2_FIXED_DIAMOND_COST,
        isDiamondCurrency = true,
        priceLabelFa = "${JalaliCalendar.toPersianDigits(TIER2_FIXED_DIAMOND_COST.toString())} الماس",
        gainLabelFa = tier2GainLabel,
      )
    }

    return options
  }

  fun optionForTier(currentEnergy: Int, tier: Int): EnergyDrinkOptionSpec? =
    buildOptionsForEnergy(currentEnergy).firstOrNull { it.tier == tier }
}

object MatchEventCodec {
  const val EVENTS_MARKER = "[EVENTS_V1]"

  private fun sanitizeToken(raw: String?): String =
    (raw ?: "").replace("|", " ").replace("\n", " ").trim()

  fun encodeReportWithEvents(
    humanSummary: String,
    events: List<MatchEventItem>,
  ): String {
    val sorted = events.sortedBy { it.minute }
    if (sorted.isEmpty()) return humanSummary.take(2950)
    val eventLines = sorted.joinToString("\n") { ev ->
      listOf(
        ev.side.code,
        ev.minute.toString(),
        ev.type.code,
        sanitizeToken(ev.playerId),
        sanitizeToken(ev.playerName),
        sanitizeToken(ev.assisterId),
        sanitizeToken(ev.assisterName),
        ev.injuryMatches.toString(),
      ).joinToString("|")
    }
    val headerTrimmed = humanSummary.take(1100)
    val combined = "$headerTrimmed\n$EVENTS_MARKER\n$eventLines"
    return if (combined.length <= 2950) combined else combined.take(2950)
  }

  fun humanSummaryText(reportSummary: String?): String {
    if (reportSummary.isNullOrBlank()) return ""
    val idx = reportSummary.indexOf(EVENTS_MARKER)
    return if (idx >= 0) reportSummary.substring(0, idx).trim() else reportSummary.trim()
  }

  fun decodeEvents(match: MatchDto): List<MatchEventItem> {
    val raw = match.reportSummary.orEmpty()
    val markerIdx = raw.indexOf(EVENTS_MARKER)
    if (markerIdx >= 0) {
      val block = raw.substring(markerIdx + EVENTS_MARKER.length).trim()
      val parsed = block.lines().mapNotNull { line ->
        val parts = line.split("|")
        if (parts.size < 8) return@mapNotNull null
        val minute = parts[1].toIntOrNull()?.coerceIn(1, 120) ?: return@mapNotNull null
        val type = MatchEventType.fromCode(parts[2])
        val playerName = parts[4].trim().ifBlank { "بازیکن" }
        val assisterName = parts[6].trim().takeIf { it.isNotBlank() }
        val injMatches = parts[7].trim().toIntOrNull()?.coerceIn(0, 2) ?: 0
        MatchEventItem(
          side = MatchEventSide.fromCode(parts[0]),
          minute = minute,
          type = type,
          playerId = parts[3].trim(),
          playerName = playerName,
          assisterId = parts[5].trim(),
          assisterName = assisterName,
          injuryMatches = injMatches,
        )
      }.sortedBy { it.minute }
      if (parsed.isNotEmpty()) return parsed
    }

    // Legacy text / scorerNames fallback for previously completed matches
    val legacyEvents = mutableListOf<MatchEventItem>()
    val regex = Regex("""دقیقه\s+([۰-۹\d]+):\s*گل برای\s+(.+?)\s+توسط\s+([^(\n]+?)(?:\s*\(پاس گل:\s*([^)]+)\))?$""")
    raw.lines().forEach { line ->
      val m = regex.find(line.trim()) ?: return@forEach
      val minEn = JalaliCalendar.toEnglishDigits(m.groupValues[1]).toIntOrNull() ?: 45
      val teamName = m.groupValues[2].trim()
      val scorer = m.groupValues[3].trim()
      val assister = m.groupValues.getOrNull(4)?.trim()?.takeIf { it.isNotBlank() }
      val side = if (teamName == match.awayClubName) MatchEventSide.AWAY else MatchEventSide.HOME
      legacyEvents += MatchEventItem(
        side = side,
        minute = minEn.coerceIn(1, 90),
        type = MatchEventType.GOAL,
        playerName = scorer,
        assisterName = assister,
      )
    }
    if (legacyEvents.isNotEmpty()) return legacyEvents.sortedBy { it.minute }

    // Last resort fallback using scorerNames when reportSummary text has no parsable lines
    val hs = match.homeScore ?: 0
    val awayS = match.awayScore ?: 0
    val scorers = match.scorerNames.orEmpty()
    val assisters = match.assistNames.orEmpty()
    scorers.forEachIndexed { idx, name ->
      val side = if (idx < hs) MatchEventSide.HOME else if (idx < hs + awayS) MatchEventSide.AWAY else MatchEventSide.HOME
      val minute = ((idx + 1) * (82 / maxOf(1, scorers.size))).coerceIn(4, 90)
      legacyEvents += MatchEventItem(
        side = side,
        minute = minute,
        type = MatchEventType.GOAL,
        playerName = name,
        assisterName = assisters.getOrNull(idx)?.takeIf { it.isNotBlank() },
      )
    }
    return legacyEvents.sortedBy { it.minute }
  }

  fun deterministicSeed(matchId: String, scheduledAtMs: Long): Long {
    var h = 1125899906842597L
    val key = "$matchId|$scheduledAtMs"
    for (ch in key) {
      h = 31L * h + ch.code.toLong()
    }
    return if (h == 0L) 7919L else abs(h)
  }
}
