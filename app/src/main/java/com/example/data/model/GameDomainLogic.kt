package com.example.data.model

import com.example.util.JalaliCalendar
import java.util.Calendar
import java.util.TimeZone

object GameDomainLogic {
  const val REVEAL_LOCK_MS = 180_000L // 3 minutes hidden reveal lock
  const val MUTE_DURATION_MS = 86_400_000L // 24 hours chat/comment mute
  const val MAX_SQUAD_SIZE = 20
  const val MAX_SUBS = 5
  const val COMMISSION_PCT = 5
  const val DEFAULT_FRIENDLY_KICKOFF_IRST = "۱۹:۰۰"
  const val DEFAULT_FRIENDLY_HOUR_IRST = 19
  const val DEFAULT_FRIENDLY_MINUTE_IRST = 0
  private const val AL_FATEH_CLUB_ID = "spl_fat"
  private const val REIMS_CLUB_ID = "l1_rei"
  private const val AL_FATEH_VS_REIMS_KICKOFF_IRST = "۱۶:۲۰"
  private const val AL_FATEH_VS_REIMS_HOUR_IRST = 16
  private const val AL_FATEH_VS_REIMS_MINUTE_IRST = 20

  data class FriendlyScheduleSpec(
    val scheduledAtMs: Long,
    val kickoffJalali: String,
    val kickoffIrst: String,
  )

  fun isAlFatehVsReimsFriendly(
    homeClubId: String,
    awayClubId: String,
    homeClubName: String = "",
    awayClubName: String = "",
  ): Boolean {
    val idsMatch =
      (homeClubId == AL_FATEH_CLUB_ID && awayClubId == REIMS_CLUB_ID) ||
        (homeClubId == REIMS_CLUB_ID && awayClubId == AL_FATEH_CLUB_ID)
    if (idsMatch) return true
    val hNorm = homeClubName.trim()
    val aNorm = awayClubName.trim()
    return (hNorm.contains("الفتح") && aNorm.contains("ریمس")) ||
      (hNorm.contains("ریمس") && aNorm.contains("الفتح"))
  }

  fun resolveFriendlyKickoffIrst(
    homeClubId: String,
    awayClubId: String,
    homeClubName: String = "",
    awayClubName: String = "",
  ): String =
    if (isAlFatehVsReimsFriendly(homeClubId, awayClubId, homeClubName, awayClubName)) {
      AL_FATEH_VS_REIMS_KICKOFF_IRST
    } else {
      DEFAULT_FRIENDLY_KICKOFF_IRST
    }

  fun computeFriendlySchedule(
    homeClubId: String,
    awayClubId: String,
    homeClubName: String = "",
    awayClubName: String = "",
    nowMs: Long = System.currentTimeMillis(),
  ): FriendlyScheduleSpec {
    val isSpecial = isAlFatehVsReimsFriendly(homeClubId, awayClubId, homeClubName, awayClubName)
    val hour = if (isSpecial) AL_FATEH_VS_REIMS_HOUR_IRST else DEFAULT_FRIENDLY_HOUR_IRST
    val minute = if (isSpecial) AL_FATEH_VS_REIMS_MINUTE_IRST else DEFAULT_FRIENDLY_MINUTE_IRST
    val tz = TimeZone.getTimeZone("Asia/Tehran")
    val cal = Calendar.getInstance(tz).apply {
      timeInMillis = nowMs
      set(Calendar.HOUR_OF_DAY, hour)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (!isSpecial && timeInMillis <= nowMs) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }
    val scheduledMs = cal.timeInMillis
    return FriendlyScheduleSpec(
      scheduledAtMs = scheduledMs,
      kickoffJalali = JalaliCalendar.formatJalaliSlash(scheduledMs),
      kickoffIrst = if (isSpecial) AL_FATEH_VS_REIMS_KICKOFF_IRST else DEFAULT_FRIENDLY_KICKOFF_IRST,
    )
  }

  fun normalizeFriendlyMatchForSchedule(
    match: MatchDto,
    nowMs: Long = System.currentTimeMillis(),
  ): MatchDto {
    if (match.matchType != "friendly" || match.status != "scheduled") return match
    val isSpecial = isAlFatehVsReimsFriendly(match.homeClubId, match.awayClubId, match.homeClubName, match.awayClubName)
    val shouldUpdateSpecial = isSpecial && match.kickoffIrst != AL_FATEH_VS_REIMS_KICKOFF_IRST
    val shouldUpdateLegacyDefault = !isSpecial && match.kickoffIrst == "۱۳:۰۰"
    if (!shouldUpdateSpecial && !shouldUpdateLegacyDefault) return match
    val spec = computeFriendlySchedule(match.homeClubId, match.awayClubId, match.homeClubName, match.awayClubName, nowMs)
    return match.copy(
      scheduledAtMs = spec.scheduledAtMs,
      kickoffJalali = spec.kickoffJalali,
      kickoffIrst = spec.kickoffIrst,
    )
  }

  private val profanityTokens =
    listOf(
      "فحش",
      "بی‌شرف",
      "بیشرف",
      "احمق",
      "کثافت",
      "خفه",
      "عوضی",
      "حرامزاده",
      "fuck",
      "shit",
      "bitch",
      "asshole",
      "bastard",
    )

  fun containsProfanity(text: String): Boolean {
    val norm = text.trim().lowercase()
    return profanityTokens.any { norm.contains(it) }
  }

  fun computeCommission5Pct(amount: Long): Long =
    if (amount <= 0L) 0L else ((amount * COMMISSION_PCT) + 99L) / 100L

  fun canGrowByTraining(player: PlayerDto): Boolean =
    TrainingAndValuationEngine.canTrainForGrowth(player)

  fun computePlayerPower(
    player: PlayerDto,
    assignedPosition: String = player.primaryPosition,
    isCaptain: Boolean = false,
  ): Double {
    if (player.retired || player.injuryStatus == "season_ending" || player.injuryMatchesRemaining > 0) {
      return 0.0
    }
    var power = player.effectiveOvrExact
    if (assignedPosition != player.primaryPosition) {
      val severeMismatch = assignedPosition == "GK" || player.primaryPosition == "GK"
      power *= if (severeMismatch) 0.55 else 0.82
    }
    val ageFactor =
      when {
        player.age in 22..29 -> 1.03
        player.age < 21 -> 0.96
        player.age >= 36 -> 0.90
        player.age >= 32 -> 0.95
        else -> 1.0
      }
    power *= ageFactor

    val energyFactor =
      when {
        player.energy >= 80 -> 1.02
        player.energy >= 50 -> 0.96
        else -> 0.85
      }
    power *= energyFactor
    if (isCaptain) power += 2.0
    return power
  }

  fun tacticMatchupMultiplier(mine: String?, opponent: String?): Double {
    val a = TacticType.fromKey(mine)
    val b = TacticType.fromKey(opponent)
    return when {
      a == TacticType.FRONT_PRESS && b == TacticType.COMPACT_DEFENSE -> 0.95
      a == TacticType.HIGH_PRESS && b == TacticType.SHORT_PASSING -> 1.06
      a == TacticType.COUNTER_ATTACK && b in setOf(TacticType.HIGH_PRESS, TacticType.FRONT_PRESS) -> 1.07
      a == TacticType.COMPACT_DEFENSE && b == TacticType.COUNTER_ATTACK -> 1.04
      a == TacticType.POSSESSION && b == TacticType.LONG_BALLS -> 1.05
      a == TacticType.WING_PLAY && b == TacticType.THROUGH_MIDDLE -> 1.04
      else -> 1.0
    }
  }

  data class PlayerValuationResult(
    val baseValue: Long,
    val suggestedMin: Long,
    val suggestedMax: Long,
    val diamondPrice: Int,
    val popularityScore: Int,
    val fameFactorLabelFa: String,
  )

  fun computeSuggestedPopularity(ovr: Int, leagueQualityTier: Double, age: Int): Int =
    TrainingAndValuationEngine.computeSuggestedPopularity(ovr, leagueQualityTier, age)

  fun computePlayerValuation(player: PlayerDto, leagueQualityTier: Double = 0.90): PlayerValuationResult {
    val v = TrainingAndValuationEngine.computeSmartValuation(player, leagueQualityTier)
    return PlayerValuationResult(
      baseValue = v.baseCoinValue,
      suggestedMin = v.minCoinValue,
      suggestedMax = v.maxCoinValue,
      diamondPrice = v.diamondPrice,
      popularityScore = v.popularityScore,
      fameFactorLabelFa = v.fameLabelFa,
    )
  }

  data class SimulatedMatchResult(
    val homeScore: Int,
    val awayScore: Int,
    val reportSummary: String,
    val scorerPlayerIds: List<String> = emptyList(),
    val assistPlayerIds: List<String> = emptyList(),
    val scorerNames: List<String> = emptyList(),
    val assistNames: List<String> = emptyList(),
    val events: List<MatchEventItem> = emptyList(),
    val homePowerBreakdown: TeamMatchPowerBreakdown? = null,
    val awayPowerBreakdown: TeamMatchPowerBreakdown? = null,
    val playerUpdates: List<PlayerPostMatchUpdate> = emptyList(),
  )

  fun simulateMatchOutcome(
    homeClub: ClubDto,
    awayClub: ClubDto,
    homePlayers: List<PlayerDto>,
    awayPlayers: List<PlayerDto>,
    match: MatchDto,
    seed: Long = MatchEventCodec.deterministicSeed(match.id, match.scheduledAtMs),
  ): SimulatedMatchResult =
    MatchEngine.simulateMatchOutcome(homeClub, awayClub, homePlayers, awayPlayers, match, seed)

  const val DRAW_DURATION_MS = 300_000L // 5 minutes draw ceremony
  const val DRAW_DAY_WEEK = Calendar.FRIDAY

  data class LeagueKickoffSlotSpec(
    val hourIrst: Int,
    val minuteIrst: Int,
    val labelIrst: String,
  )

  private data class RoundSlotSpec(
    val dayOffsetFromFriday: Int,
    val hourIrst: Int,
    val minuteIrst: Int,
    val labelIrst: String,
  )

  fun leagueKickoffTimeSpecForDayOfWeek(dayOfWeek: Int): LeagueKickoffSlotSpec =
    when (dayOfWeek) {
      Calendar.FRIDAY -> LeagueKickoffSlotSpec(14, 0, "۱۴:۰۰")
      Calendar.SATURDAY -> LeagueKickoffSlotSpec(13, 0, "۱۳:۰۰")
      Calendar.SUNDAY -> LeagueKickoffSlotSpec(12, 0, "۱۲:۰۰")
      Calendar.MONDAY -> LeagueKickoffSlotSpec(16, 0, "۱۶:۰۰")
      Calendar.TUESDAY -> LeagueKickoffSlotSpec(17, 30, "۱۷:۳۰")
      Calendar.WEDNESDAY -> LeagueKickoffSlotSpec(20, 0, "۲۰:۰۰")
      Calendar.THURSDAY -> LeagueKickoffSlotSpec(21, 0, "۲۱:۰۰")
      else -> LeagueKickoffSlotSpec(14, 0, "۱۴:۰۰")
    }

  private fun roundSlotForOffset(dayOffsetFromFriday: Int): RoundSlotSpec {
    val dow = when (dayOffsetFromFriday % 7) {
      0 -> Calendar.FRIDAY
      1 -> Calendar.SATURDAY
      2 -> Calendar.SUNDAY
      3 -> Calendar.MONDAY
      4 -> Calendar.TUESDAY
      5 -> Calendar.WEDNESDAY
      else -> Calendar.THURSDAY
    }
    val spec = leagueKickoffTimeSpecForDayOfWeek(dow)
    return RoundSlotSpec(dayOffsetFromFriday, spec.hourIrst, spec.minuteIrst, spec.labelIrst)
  }

  // 13 rounds across 2 weeks: Friday 14:00 IRST (Day 0) through Thursday of Week+1 21:00 IRST (Day 13)
  private val ROUND_SLOTS_13: List<RoundSlotSpec> = listOf(
    roundSlotForOffset(0),  // R1  Fri W1 14:00
    roundSlotForOffset(1),  // R2  Sat W1 13:00
    roundSlotForOffset(2),  // R3  Sun W1 12:00
    roundSlotForOffset(3),  // R4  Mon W1 16:00
    roundSlotForOffset(4),  // R5  Tue W1 17:30
    roundSlotForOffset(5),  // R6  Wed W1 20:00
    roundSlotForOffset(6),  // R7  Thu W1 21:00
    roundSlotForOffset(7),  // R8  Fri W2 14:00
    roundSlotForOffset(8),  // R9  Sat W2 13:00
    roundSlotForOffset(9),  // R10 Sun W2 12:00
    roundSlotForOffset(10), // R11 Mon W2 16:00
    roundSlotForOffset(11), // R12 Tue W2 17:30
    roundSlotForOffset(13), // R13 Thu W2 21:00 (finale)
  )

  fun normalizeLeagueMatchForSchedule(match: MatchDto): MatchDto {
    if (match.matchType != "league" || match.status != "scheduled") return match
    val roundIdx = (match.roundNumber - 1).coerceIn(0, ROUND_SLOTS_13.lastIndex)
    val slot = ROUND_SLOTS_13[roundIdx]
    val tz = TimeZone.getTimeZone("Asia/Tehran")
    val cal = Calendar.getInstance(tz).apply {
      timeInMillis = if (match.scheduledAtMs > 0L) match.scheduledAtMs else System.currentTimeMillis()
      set(Calendar.HOUR_OF_DAY, slot.hourIrst)
      set(Calendar.MINUTE, slot.minuteIrst)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val expectedMs = cal.timeInMillis
    val expectedJalali = JalaliCalendar.formatJalaliSlash(expectedMs)
    if (match.kickoffIrst == slot.labelIrst &&
      match.scheduledAtMs == expectedMs &&
      match.kickoffJalali == expectedJalali
    ) {
      return match
    }
    return match.copy(
      scheduledAtMs = expectedMs,
      kickoffJalali = expectedJalali,
      kickoffIrst = slot.labelIrst,
    )
  }

  fun computeFriday00DrawWindow(nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
    val tz = TimeZone.getTimeZone("Asia/Tehran")
    val cal = Calendar.getInstance(tz).apply {
      timeInMillis = nowMs
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }
    val drawStart = maxOf(cal.timeInMillis, nowMs)
    return drawStart to (drawStart + DRAW_DURATION_MS)
  }

  fun isMatchHiddenByDrawCountdown(league: LeagueDto?, nowMs: Long = System.currentTimeMillis()): Boolean =
    league != null && league.active && league.drawRevealAtMs > 0L && nowMs < league.drawRevealAtMs

  fun roundTitleFa(roundNumber: Int): String =
    when (roundNumber) {
      1 -> "هفته اول"
      2 -> "هفته دوم"
      3 -> "هفته سوم"
      4 -> "هفته چهارم"
      5 -> "هفته پنجم"
      6 -> "هفته ششم"
      7 -> "هفته هفتم"
      8 -> "هفته هشتم"
      9 -> "هفته نهم"
      10 -> "هفته دهم"
      11 -> "هفته یازدهم"
      12 -> "هفته دوازدهم"
      13 -> "هفته سیزدهم"
      else -> "هفته ${JalaliCalendar.toPersianDigits(roundNumber.toString())}"
    }

  fun generate13WeekRoundRobin(
    leagueCode: String,
    clubs: List<ClubDto>,
    baseTimestampMs: Long = System.currentTimeMillis(),
  ): List<MatchDto> {
    val ordered = clubs.filter { it.leagueCode == leagueCode }.sortedBy { it.id }
    if (ordered.size < 2) return emptyList()
    val n = ordered.size - (ordered.size % 2)
    if (n < 2) return emptyList()
    val totalRounds = (n - 1).coerceAtMost(13)
    val half = n / 2

    val rotating = ordered.take(n).toMutableList()
    val result = mutableListOf<MatchDto>()
    val tz = TimeZone.getTimeZone("Asia/Tehran")
    val baseCal = Calendar.getInstance(tz).apply {
      timeInMillis = baseTimestampMs
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }

    for (roundIdx in 0 until totalRounds) {
      val roundNum = roundIdx + 1
      val slot = ROUND_SLOTS_13[roundIdx % ROUND_SLOTS_13.size]
      val roundCal = (baseCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, slot.dayOffsetFromFriday)
        set(Calendar.HOUR_OF_DAY, slot.hourIrst)
        set(Calendar.MINUTE, slot.minuteIrst)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val kickoffMs = roundCal.timeInMillis
      val jalaliDate = JalaliCalendar.formatJalaliSlash(kickoffMs)

      for (pairIdx in 0 until half) {
        val t1 = rotating[pairIdx]
        val t2 = rotating[n - 1 - pairIdx]
        val flipHome = (roundIdx + pairIdx) % 2 == 1
        val home = if (flipHome) t2 else t1
        val away = if (flipHome) t1 else t2
        val docId = "lg_${leagueCode}_r${roundNum.toString().padStart(2, '0')}_m${pairIdx + 1}"
        result += MatchDto(
          id = docId,
          realm = REALM_FCM_GLOBAL,
          seasonNumber = 1,
          leagueCode = leagueCode,
          matchType = "league",
          roundNumber = roundNum,
          homeClubId = home.id,
          awayClubId = away.id,
          homeClubName = home.nameFa,
          awayClubName = away.nameFa,
          homeOwnerUid = home.ownerUid,
          awayOwnerUid = away.ownerUid,
          scheduledAtMs = kickoffMs,
          kickoffJalali = jalaliDate,
          kickoffIrst = slot.labelIrst,
          status = "scheduled",
        )
      }
      val last = rotating.removeAt(n - 1)
      rotating.add(1, last)
    }
    return result
  }

  fun computeLeagueStandings(
    leagueClubs: List<ClubDto>,
    leagueMatches: List<MatchDto>,
  ): List<ClubDto> {
    val completedLeague = leagueMatches.filter {
      it.matchType == "league" && it.status == "completed" && it.homeScore != null && it.awayScore != null
    }
    if (completedLeague.isEmpty()) {
      return leagueClubs.sortedWith(
        compareByDescending<ClubDto> { it.pts }
          .thenByDescending { it.goalDifference }
          .thenByDescending { it.gf }
          .thenBy { it.nameFa },
      )
    }
    val clubIds = leagueClubs.map { it.id }.toSet()
    val stats = mutableMapOf<String, IntArray>()
    clubIds.forEach { stats[it] = IntArray(7) }
    completedLeague.forEach { m ->
      val hs = m.homeScore ?: return@forEach
      val ascore = m.awayScore ?: return@forEach
      stats[m.homeClubId]?.let { h ->
        h[0] += 1; h[4] += hs; h[5] += ascore
        when {
          hs > ascore -> { h[1] += 1; h[6] += 3 }
          hs == ascore -> { h[2] += 1; h[6] += 1 }
          else -> { h[3] += 1 }
        }
      }
      stats[m.awayClubId]?.let { a ->
        a[0] += 1; a[4] += ascore; a[5] += hs
        when {
          ascore > hs -> { a[1] += 1; a[6] += 3 }
          ascore == hs -> { a[2] += 1; a[6] += 1 }
          else -> { a[3] += 1 }
        }
      }
    }
    return leagueClubs.map { club ->
      val s = stats[club.id] ?: IntArray(7)
      club.copy(
        played = maxOf(club.played, s[0]),
        wins = maxOf(club.wins, s[1]),
        draws = maxOf(club.draws, s[2]),
        losses = maxOf(club.losses, s[3]),
        gf = maxOf(club.gf, s[4]),
        ga = maxOf(club.ga, s[5]),
        pts = maxOf(club.pts, s[6]),
      )
    }.sortedWith(
      compareByDescending<ClubDto> { it.pts }
        .thenByDescending { it.goalDifference }
        .thenByDescending { it.gf }
        .thenBy { it.nameFa },
    )
  }

  data class LeaguePlayerStatEntry(
    val player: PlayerDto,
    val clubNameFa: String,
    val count: Int,
  )

  fun computeTopScorers(
    leagueClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    leagueMatches: List<MatchDto>,
  ): List<LeaguePlayerStatEntry> {
    val leagueClubIds = leagueClubs.map { it.id }.toSet()
    val clubNames = leagueClubs.associate { it.id to it.nameFa }
    val goalCounts = mutableMapOf<String, Int>()
    leagueMatches
      .filter { it.status == "completed" && it.matchType == "league" }
      .forEach { m -> m.scorerPlayerIds.orEmpty().forEach { pid -> goalCounts[pid] = (goalCounts[pid] ?: 0) + 1 } }
    return allPlayers
      .filter { it.clubId in leagueClubIds }
      .map { p -> LeaguePlayerStatEntry(p, clubNames[p.clubId] ?: p.clubNameFa.orEmpty(), maxOf(p.goalsCount, goalCounts[p.id] ?: 0)) }
      .filter { it.count > 0 }
      .sortedWith(compareByDescending<LeaguePlayerStatEntry> { it.count }.thenByDescending { it.player.ovr })
      .take(25)
  }

  fun computeTopAssists(
    leagueClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    leagueMatches: List<MatchDto>,
  ): List<LeaguePlayerStatEntry> {
    val leagueClubIds = leagueClubs.map { it.id }.toSet()
    val clubNames = leagueClubs.associate { it.id to it.nameFa }
    val assistCounts = mutableMapOf<String, Int>()
    leagueMatches
      .filter { it.status == "completed" && it.matchType == "league" }
      .forEach { m -> m.assistPlayerIds.orEmpty().forEach { pid -> assistCounts[pid] = (assistCounts[pid] ?: 0) + 1 } }
    return allPlayers
      .filter { it.clubId in leagueClubIds }
      .map { p -> LeaguePlayerStatEntry(p, clubNames[p.clubId] ?: p.clubNameFa.orEmpty(), maxOf(p.assistsCount, assistCounts[p.id] ?: 0)) }
      .filter { it.count > 0 }
      .sortedWith(compareByDescending<LeaguePlayerStatEntry> { it.count }.thenByDescending { it.player.ovr })
      .take(25)
  }

  fun nextLeagueScheduleSlot(): Pair<String, String> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
    val spec = leagueKickoffTimeSpecForDayOfWeek(cal.get(Calendar.DAY_OF_WEEK))
    return JalaliCalendar.todayJalaliSlash() to spec.labelIrst
  }

  fun isFridayIrstCheckWindow(): Boolean =
    Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran")).get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
}
