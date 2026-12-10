package com.example.data.model

import com.example.util.JalaliCalendar
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

data class SuperCupQuotaSpec(
  val leagueCode: String,
  val leagueNameFa: String,
  val quota: Int,
)

data class SuperCupLeagueFinishStatus(
  val leagueCode: String,
  val leagueNameFa: String,
  val isFinished: Boolean,
  val completedMatches: Int,
  val totalMatches: Int,
)

data class SuperCupStandingRow(
  val rank: Int,
  val club: ClubDto,
  val leagueNameFa: String,
  val played: Int,
  val wins: Int,
  val draws: Int,
  val losses: Int,
  val gf: Int,
  val ga: Int,
  val pts: Int,
) {
  val gd: Int get() = gf - ga
  val isQualifiedTop8: Boolean get() = rank in 1..8
}

data class SuperCupBracketNode(
  val slotCode: String,
  val stage: String,
  val roundNumber: Int,
  val homeClub: ClubDto?,
  val awayClub: ClubDto?,
  val match: MatchDto?,
  val winnerClubId: String?,
  val statusLabelFa: String,
  val penaltyLabelFa: String? = null,
)

data class SuperCupBracketState(
  val allLeaguesFinished: Boolean,
  val leagueStatuses: List<SuperCupLeagueFinishStatus>,
  val qualifiedClubs: List<ClubDto>,
  val swissStandings: List<SuperCupStandingRow>,
  val swissRoundsCompleted: Int,
  val qfNodes: List<SuperCupBracketNode>,
  val sfNodes: List<SuperCupBracketNode>,
  val finalNode: SuperCupBracketNode,
  val champion: ClubDto?,
  val runnerUp: ClubDto?,
  val currentStageTitleFa: String,
  val topScorer: GameDomainLogic.LeaguePlayerStatEntry?,
  val topAssist: GameDomainLogic.LeaguePlayerStatEntry?,
)

object SuperCupEngine {
  const val SUPER_CUP_LEAGUE_CODE = "supercup"
  const val SUPER_CUP_NAME_FA = "سوپرکاپ کلاب لیگ"
  const val TOTAL_QUALIFIED_TEAMS = 20
  const val SWISS_ROUNDS = 7
  const val KNOCKOUT_KICKOFF_IRST = "۲۲:۰۰"
  const val KNOCKOUT_HOUR_IRST = 22

  const val CHAMPION_COINS = 200_000L
  const val CHAMPION_DIAMONDS = 50
  const val RUNNER_UP_COINS = 80_000L
  const val RUNNER_UP_DIAMONDS = 30
  const val WIN_COINS = 10_000L
  const val DRAW_COINS = 5_000L
  const val TOP_SCORER_COINS = 20_000L
  const val TOP_SCORER_DIAMONDS = 6
  const val TOP_ASSIST_COINS = 10_000L
  const val TOP_ASSIST_DIAMONDS = 3

  val QUOTAS: List<SuperCupQuotaSpec> = listOf(
    SuperCupQuotaSpec("epl", "لیگ برتر انگلیس", 3),
    SuperCupQuotaSpec("laliga", "لالیگای اسپانیا", 3),
    SuperCupQuotaSpec("seriea", "سری آ ایتالیا", 3),
    SuperCupQuotaSpec("bundesliga", "بوندسلیگای آلمان", 3),
    SuperCupQuotaSpec("ligue1", "لیگ یک فرانسه", 3),
    SuperCupQuotaSpec("spl", "لیگ حرفه‌ای عربستان", 3),
    SuperCupQuotaSpec("pgpl", "لیگ برتر ایران", 2),
  )

  fun quotaSummaryFa(): String =
    "۲۰ تیم از ۷ لیگ (۳ تیم برتر از انگلیس، اسپانیا، ایتالیا، آلمان، فرانسه و عربستان + ۲ تیم برتر از لیگ ایران)"

  fun evaluateLeagueFinishStatuses(
    leagues: List<LeagueDto>,
    clubs: List<ClubDto>,
    players: List<PlayerDto>,
    matches: List<MatchDto>,
  ): List<SuperCupLeagueFinishStatus> {
    val leagueDtoByCode = leagues.associateBy { it.code }
    return LeaguesCatalog.LEAGUES.map { seed ->
      val dto = leagueDtoByCode[seed.code]
      val summary = NewsAndAwardsEngine.computeLeagueSeasonSummary(seed, clubs, players, matches)
      val finished = (dto?.seasonFinished == true) || summary.isSeasonFinished
      SuperCupLeagueFinishStatus(
        leagueCode = seed.code,
        leagueNameFa = seed.nameFa,
        isFinished = finished,
        completedMatches = summary.completedLeagueMatches,
        totalMatches = maxOf(summary.totalLeagueMatches, 91),
      )
    }
  }

  fun areAll7LeaguesFinished(
    leagues: List<LeagueDto>,
    clubs: List<ClubDto>,
    players: List<PlayerDto>,
    matches: List<MatchDto>,
  ): Boolean = evaluateLeagueFinishStatuses(leagues, clubs, players, matches).all { it.isFinished }

  fun selectQualified20Clubs(
    clubs: List<ClubDto>,
    allMatches: List<MatchDto>,
  ): List<ClubDto> {
    val selected = mutableListOf<ClubDto>()
    val seedRankMap = mutableMapOf<String, Int>()
    QUOTAS.forEach { spec ->
      val leagueClubs = clubs.filter { it.leagueCode == spec.leagueCode }
      val leagueMatches = allMatches.filter { it.leagueCode == spec.leagueCode && it.matchType == "league" }
      val table = GameDomainLogic.computeLeagueStandings(leagueClubs, leagueMatches)
      table.take(spec.quota).forEachIndexed { idx, club ->
        selected += club
        seedRankMap[club.id] = idx + 1
      }
    }
    val tierByLeague = LeaguesCatalog.LEAGUES.associate { it.code to it.qualityTier }
    return selected.sortedWith(
      compareBy<ClubDto> { seedRankMap[it.id] ?: 99 }
        .thenByDescending { tierByLeague[it.leagueCode] ?: 0.0 }
        .thenByDescending { it.pts }
        .thenByDescending { it.goalDifference }
        .thenBy { it.id },
    )
  }

  fun isSuperCupMatch(match: MatchDto): Boolean =
    match.matchType == "knockout" && (match.leagueCode == SUPER_CUP_LEAGUE_CODE || match.id.startsWith("sc_"))

  fun computeSwissStandings(
    qualifiedClubs: List<ClubDto>,
    superCupMatches: List<MatchDto>,
  ): List<SuperCupStandingRow> {
    val leagueNameByCode = LeaguesCatalog.LEAGUES.associate { it.code to it.nameFa }
    val stats = qualifiedClubs.associate { it.id to IntArray(7) }.toMutableMap()
    val completedSwiss = superCupMatches.filter {
      isSuperCupMatch(it) &&
        (it.cupStage == "swiss" || it.roundNumber in 1..SWISS_ROUNDS) &&
        it.status == "completed" &&
        it.homeScore != null &&
        it.awayScore != null
    }
    completedSwiss.forEach { m ->
      val hs = m.homeScore ?: return@forEach
      val awayS = m.awayScore ?: return@forEach
      stats[m.homeClubId]?.let { h ->
        h[0] += 1; h[4] += hs; h[5] += awayS
        when {
          hs > awayS -> { h[1] += 1; h[6] += 3 }
          hs == awayS -> { h[2] += 1; h[6] += 1 }
          else -> { h[3] += 1 }
        }
      }
      stats[m.awayClubId]?.let { a ->
        a[0] += 1; a[4] += awayS; a[5] += hs
        when {
          awayS > hs -> { a[1] += 1; a[6] += 3 }
          awayS == hs -> { a[2] += 1; a[6] += 1 }
          else -> { a[3] += 1 }
        }
      }
    }
    val initialOrder = qualifiedClubs.mapIndexed { idx, c -> c.id to idx }.toMap()
    val sorted = qualifiedClubs.sortedWith(
      compareByDescending<ClubDto> { stats[it.id]?.get(6) ?: 0 }
        .thenByDescending { val s = stats[it.id]; (s?.get(4) ?: 0) - (s?.get(5) ?: 0) }
        .thenByDescending { stats[it.id]?.get(4) ?: 0 }
        .thenBy { initialOrder[it.id] ?: 99 }
        .thenBy { it.nameFa },
    )
    return sorted.mapIndexed { idx, club ->
      val s = stats[club.id] ?: IntArray(7)
      SuperCupStandingRow(
        rank = idx + 1,
        club = club,
        leagueNameFa = leagueNameByCode[club.leagueCode] ?: club.leagueCode,
        played = s[0],
        wins = s[1],
        draws = s[2],
        losses = s[3],
        gf = s[4],
        ga = s[5],
        pts = s[6],
      )
    }
  }

  fun computeDay2200Irst(anchorMs: Long, dayOffsetFromSaturday: Int): Long {
    val tz = TimeZone.getTimeZone("Asia/Tehran")
    val satCal = Calendar.getInstance(tz).apply {
      timeInMillis = anchorMs
      set(Calendar.HOUR_OF_DAY, KNOCKOUT_HOUR_IRST)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) {
        while (get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) {
          add(Calendar.DAY_OF_YEAR, 1)
        }
      } else if (timeInMillis < anchorMs) {
        add(Calendar.DAY_OF_YEAR, 7)
      }
      add(Calendar.DAY_OF_YEAR, dayOffsetFromSaturday)
    }
    return satCal.timeInMillis
  }

  fun generateSwissRoundMatches(
    roundNumber: Int,
    qualifiedClubs: List<ClubDto>,
    existingSwissMatches: List<MatchDto>,
    seasonNumber: Int = 1,
    scheduleAnchorMs: Long = System.currentTimeMillis(),
  ): List<MatchDto> {
    if (roundNumber !in 1..SWISS_ROUNDS || qualifiedClubs.size != TOTAL_QUALIFIED_TEAMS) return emptyList()
    val standings = computeSwissStandings(qualifiedClubs, existingSwissMatches).map { it.club }
    val playedPairs = HashSet<String>()
    val homeCounts = qualifiedClubs.associate { it.id to 0 }.toMutableMap()
    existingSwissMatches.filter { isSuperCupMatch(it) && it.roundNumber in 1 until roundNumber }.forEach { m ->
      playedPairs.add(pairKey(m.homeClubId, m.awayClubId))
      homeCounts[m.homeClubId] = (homeCounts[m.homeClubId] ?: 0) + 1
    }

    val paired = findSwissRoundPairing(
      ordered = standings,
      playedPairs = playedPairs,
      used = BooleanArray(standings.size),
      acc = mutableListOf(),
    ) ?: return emptyList()

    val r1SatMs = existingSwissMatches
      .firstOrNull { isSuperCupMatch(it) && it.roundNumber == 1 }
      ?.scheduledAtMs
      ?: computeDay2200Irst(scheduleAnchorMs, 0)
    val kickoffMs = if (roundNumber == 1) r1SatMs else r1SatMs + (roundNumber - 1) * 86_400_000L
    val jalali = JalaliCalendar.formatJalaliSlash(kickoffMs)

    return paired.mapIndexed { idx, (a, b) ->
      val aHomes = homeCounts[a.id] ?: 0
      val bHomes = homeCounts[b.id] ?: 0
      val home = if (aHomes <= bHomes) a else b
      val away = if (aHomes <= bHomes) b else a
      MatchDto(
        id = "sc_s${seasonNumber}_sw_r${roundNumber}_m${idx + 1}",
        realm = REALM_FCM_GLOBAL,
        seasonNumber = seasonNumber,
        leagueCode = SUPER_CUP_LEAGUE_CODE,
        matchType = "knockout",
        cupStage = "swiss",
        roundNumber = roundNumber,
        homeClubId = home.id,
        awayClubId = away.id,
        homeClubName = home.nameFa,
        awayClubName = away.nameFa,
        homeOwnerUid = home.ownerUid,
        awayOwnerUid = away.ownerUid,
        scheduledAtMs = kickoffMs,
        kickoffJalali = jalali,
        kickoffIrst = KNOCKOUT_KICKOFF_IRST,
        status = "scheduled",
        homeFormation = home.defaultFormation,
        homeTactic = home.defaultTactic,
        homeStrategy = home.defaultStrategy,
        awayFormation = away.defaultFormation,
        awayTactic = away.defaultTactic,
        awayStrategy = away.defaultStrategy,
      )
    }
  }

  private fun findSwissRoundPairing(
    ordered: List<ClubDto>,
    playedPairs: Set<String>,
    used: BooleanArray,
    acc: MutableList<Pair<ClubDto, ClubDto>>,
  ): List<Pair<ClubDto, ClubDto>>? {
    val firstIdx = (0 until ordered.size).firstOrNull { !used[it] } ?: return acc.toList()
    val first = ordered[firstIdx]
    used[firstIdx] = true
    val candidates = (firstIdx + 1 until ordered.size).filter { j ->
      !used[j] &&
        first.leagueCode != ordered[j].leagueCode &&
        pairKey(first.id, ordered[j].id) !in playedPairs
    }
    for (j in candidates) {
      used[j] = true
      acc += first to ordered[j]
      val res = findSwissRoundPairing(ordered, playedPairs, used, acc)
      if (res != null) return res
      acc.removeAt(acc.size - 1)
      used[j] = false
    }
    used[firstIdx] = false
    return null
  }

  private fun pairKey(a: String, b: String): String = if (a <= b) "${a}__${b}" else "${b}__${a}"

  fun computePenaltyShootout(matchId: String, scheduledAtMs: Long): Pair<Int, Int> {
    val seed = abs(MatchEventCodec.deterministicSeed(matchId, scheduledAtMs))
    val winnerWonBy = (seed % 3L).toInt()
    val loserGoals = when ((seed / 7L % 4L).toInt()) {
      0 -> 2
      1 -> 3
      2 -> 4
      else -> 3
    }
    val winnerGoals = (loserGoals + if (winnerWonBy == 0) 1 else 2).coerceAtMost(7)
    val homeWins = ((seed / 13L) % 2L) == 0L
    return if (homeWins) winnerGoals to loserGoals else loserGoals to winnerGoals
  }

  fun effectiveKnockoutWinnerClubId(match: MatchDto): String? {
    if (match.status != "completed") return null
    val hs = match.homeScore ?: return null
    val awayS = match.awayScore ?: return null
    if (hs > awayS) return match.homeClubId
    if (awayS > hs) return match.awayClubId
    val ph = match.penaltyHomeScore
    val pa = match.penaltyAwayScore
    if (ph != null && pa != null && ph != pa) {
      return if (ph > pa) match.homeClubId else match.awayClubId
    }
    val (fallbackPh, fallbackPa) = computePenaltyShootout(match.id, match.scheduledAtMs)
    return if (fallbackPh >= fallbackPa) match.homeClubId else match.awayClubId
  }

  fun generateNextMissingKnockoutMatches(
    qualifiedClubs: List<ClubDto>,
    superCupMatches: List<MatchDto>,
    seasonNumber: Int = 1,
    scheduleAnchorMs: Long = System.currentTimeMillis(),
  ): List<MatchDto> {
    val scMatches = superCupMatches.filter { isSuperCupMatch(it) }
    val swissMatches = scMatches.filter { it.cupStage == "swiss" || it.roundNumber in 1..SWISS_ROUNDS }
    val r1Exists = swissMatches.any { it.roundNumber == 1 }
    if (!r1Exists) {
      return generateSwissRoundMatches(1, qualifiedClubs, emptyList(), seasonNumber, scheduleAnchorMs)
    }
    for (r in 1 until SWISS_ROUNDS) {
      val prev = swissMatches.filter { it.roundNumber == r }
      val nextExists = swissMatches.any { it.roundNumber == r + 1 }
      if (!nextExists && prev.size >= 10 && prev.all { it.status == "completed" }) {
        return generateSwissRoundMatches(r + 1, qualifiedClubs, swissMatches, seasonNumber, scheduleAnchorMs)
      }
    }
    val r7 = swissMatches.filter { it.roundNumber == SWISS_ROUNDS }
    if (r7.size < 10 || !r7.all { it.status == "completed" }) return emptyList()

    val r1SatMs = swissMatches.firstOrNull { it.roundNumber == 1 }?.scheduledAtMs ?: computeDay2200Irst(scheduleAnchorMs, 0)
    val standings = computeSwissStandings(qualifiedClubs, swissMatches).map { it.club }
    if (standings.size < 8) return emptyList()

    val qfMatches = scMatches.filter { it.cupStage == "qf" || it.roundNumber == 8 }
    if (qfMatches.isEmpty()) {
      val qfPairs = listOf(
        standings[0] to standings[7], // 1 vs 8 (Left 1)
        standings[3] to standings[4], // 4 vs 5 (Left 2)
        standings[1] to standings[6], // 2 vs 7 (Right 1)
        standings[2] to standings[5], // 3 vs 6 (Right 2)
      )
      val qfMs = r1SatMs + 7 * 86_400_000L
      val jalali = JalaliCalendar.formatJalaliSlash(qfMs)
      return qfPairs.mapIndexed { idx, (home, away) ->
        buildKnockoutMatchDto("sc_s${seasonNumber}_qf_${idx + 1}", seasonNumber, "qf", 8, home, away, qfMs, jalali)
      }
    }

    val clubById = qualifiedClubs.associateBy { it.id }
    val sfMatches = scMatches.filter { it.cupStage == "sf" || it.roundNumber == 9 }
    if (sfMatches.isEmpty() && qfMatches.size >= 4 && qfMatches.all { it.status == "completed" }) {
      val qfSorted = (1..4).mapNotNull { i -> qfMatches.firstOrNull { it.id == "sc_s${seasonNumber}_qf_$i" } }
      val w = qfSorted.mapNotNull { m -> effectiveKnockoutWinnerClubId(m)?.let { clubById[it] } }
      if (w.size == 4) {
        val sfMs = r1SatMs + 8 * 86_400_000L
        val jalali = JalaliCalendar.formatJalaliSlash(sfMs)
        return listOf(
          buildKnockoutMatchDto("sc_s${seasonNumber}_sf_1", seasonNumber, "sf", 9, w[0], w[1], sfMs, jalali),
          buildKnockoutMatchDto("sc_s${seasonNumber}_sf_2", seasonNumber, "sf", 9, w[2], w[3], sfMs, jalali),
        )
      }
    }

    val finalMatches = scMatches.filter { it.cupStage == "final" || it.roundNumber == 10 }
    if (finalMatches.isEmpty() && sfMatches.size >= 2 && sfMatches.all { it.status == "completed" }) {
      val sf1 = sfMatches.firstOrNull { it.id == "sc_s${seasonNumber}_sf_1" }
      val sf2 = sfMatches.firstOrNull { it.id == "sc_s${seasonNumber}_sf_2" }
      val w1 = sf1?.let { effectiveKnockoutWinnerClubId(it) }?.let { clubById[it] }
      val w2 = sf2?.let { effectiveKnockoutWinnerClubId(it) }?.let { clubById[it] }
      if (w1 != null && w2 != null) {
        val finMs = r1SatMs + 9 * 86_400_000L
        val jalali = JalaliCalendar.formatJalaliSlash(finMs)
        return listOf(
          buildKnockoutMatchDto("sc_s${seasonNumber}_final_1", seasonNumber, "final", 10, w1, w2, finMs, jalali),
        )
      }
    }
    return emptyList()
  }

  private fun buildKnockoutMatchDto(
    id: String,
    seasonNumber: Int,
    cupStage: String,
    roundNumber: Int,
    home: ClubDto,
    away: ClubDto,
    scheduledAtMs: Long,
    jalali: String,
  ): MatchDto =
    MatchDto(
      id = id,
      realm = REALM_FCM_GLOBAL,
      seasonNumber = seasonNumber,
      leagueCode = SUPER_CUP_LEAGUE_CODE,
      matchType = "knockout",
      cupStage = cupStage,
      roundNumber = roundNumber,
      homeClubId = home.id,
      awayClubId = away.id,
      homeClubName = home.nameFa,
      awayClubName = away.nameFa,
      homeOwnerUid = home.ownerUid,
      awayOwnerUid = away.ownerUid,
      scheduledAtMs = scheduledAtMs,
      kickoffJalali = jalali,
      kickoffIrst = KNOCKOUT_KICKOFF_IRST,
      status = "scheduled",
      homeFormation = home.defaultFormation,
      homeTactic = home.defaultTactic,
      homeStrategy = home.defaultStrategy,
      awayFormation = away.defaultFormation,
      awayTactic = away.defaultTactic,
      awayStrategy = away.defaultStrategy,
    )

  fun buildBracketState(
    leagues: List<LeagueDto>,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
    seasonNumber: Int = 1,
  ): SuperCupBracketState {
    val leagueStatuses = evaluateLeagueFinishStatuses(leagues, allClubs, allPlayers, allMatches)
    val allFinished = leagueStatuses.all { it.isFinished }
    val qualified = if (allFinished) selectQualified20Clubs(allClubs, allMatches) else emptyList()
    val clubById = allClubs.associateBy { it.id }
    val scMatches = allMatches.filter { isSuperCupMatch(it) && it.seasonNumber == seasonNumber }
    val swissStandings = if (qualified.isNotEmpty()) computeSwissStandings(qualified, scMatches) else emptyList()
    val swissRoundsDone = (1..SWISS_ROUNDS).count { r ->
      val rm = scMatches.filter { it.roundNumber == r }
      rm.size >= 10 && rm.all { it.status == "completed" }
    }

    fun statusFa(match: MatchDto?): String = when (match?.status) {
      "completed" -> "تمام‌شده"
      "in_progress" -> "در حال برگزاری"
      else -> "در انتظار"
    }

    fun penLabel(match: MatchDto?): String? {
      if (match?.status != "completed") return null
      val hs = match.homeScore ?: return null
      val awayS = match.awayScore ?: return null
      if (hs != awayS) return null
      val ph = match.penaltyHomeScore
      val pa = match.penaltyAwayScore
      return if (ph != null && pa != null) {
        "پنالتی ${JalaliCalendar.toPersianDigits(ph.toString())} - ${JalaliCalendar.toPersianDigits(pa.toString())}"
      } else null
    }

    val top8 = if (swissRoundsDone == SWISS_ROUNDS) swissStandings.take(8).map { it.club } else emptyList()
    val qfDefaultPairs = if (top8.size == 8) {
      listOf(top8[0] to top8[7], top8[3] to top8[4], top8[1] to top8[6], top8[2] to top8[5])
    } else List(4) { null to null }

    val qfNodes = (1..4).map { idx ->
      val m = scMatches.firstOrNull { it.id == "sc_s${seasonNumber}_qf_$idx" }
      val home = m?.homeClubId?.let { clubById[it] } ?: qfDefaultPairs[idx - 1].first
      val away = m?.awayClubId?.let { clubById[it] } ?: qfDefaultPairs[idx - 1].second
      SuperCupBracketNode(
        slotCode = "QF$idx",
        stage = "qf",
        roundNumber = 8,
        homeClub = home,
        awayClub = away,
        match = m,
        winnerClubId = m?.let { effectiveKnockoutWinnerClubId(it) },
        statusLabelFa = statusFa(m),
        penaltyLabelFa = penLabel(m),
      )
    }

    val sfNodes = (1..2).map { idx ->
      val m = scMatches.firstOrNull { it.id == "sc_s${seasonNumber}_sf_$idx" }
      val leftNode = qfNodes[(idx - 1) * 2]
      val rightNode = qfNodes[(idx - 1) * 2 + 1]
      val home = m?.homeClubId?.let { clubById[it] } ?: leftNode.winnerClubId?.let { clubById[it] }
      val away = m?.awayClubId?.let { clubById[it] } ?: rightNode.winnerClubId?.let { clubById[it] }
      SuperCupBracketNode(
        slotCode = "SF$idx",
        stage = "sf",
        roundNumber = 9,
        homeClub = home,
        awayClub = away,
        match = m,
        winnerClubId = m?.let { effectiveKnockoutWinnerClubId(it) },
        statusLabelFa = statusFa(m),
        penaltyLabelFa = penLabel(m),
      )
    }

    val finMatch = scMatches.firstOrNull { it.id == "sc_s${seasonNumber}_final_1" }
    val finHome = finMatch?.homeClubId?.let { clubById[it] } ?: sfNodes[0].winnerClubId?.let { clubById[it] }
    val finAway = finMatch?.awayClubId?.let { clubById[it] } ?: sfNodes[1].winnerClubId?.let { clubById[it] }
    val finWinnerId = finMatch?.let { effectiveKnockoutWinnerClubId(it) }
    val finalNode = SuperCupBracketNode(
      slotCode = "FINAL",
      stage = "final",
      roundNumber = 10,
      homeClub = finHome,
      awayClub = finAway,
      match = finMatch,
      winnerClubId = finWinnerId,
      statusLabelFa = statusFa(finMatch),
      penaltyLabelFa = penLabel(finMatch),
    )

    val champion = finWinnerId?.let { clubById[it] }
    val runnerUp = if (champion != null && finMatch != null) {
      val loserId = if (champion.id == finMatch.homeClubId) finMatch.awayClubId else finMatch.homeClubId
      clubById[loserId]
    } else null

    val stageTitle = when {
      !allFinished -> "در انتظار پایان تمام ۷ لیگ"
      champion != null -> "قهرمان مشخص شد: ${champion.nameFa}"
      finalNode.match != null -> "فینال سوپرکاپ"
      sfNodes.any { it.match != null } -> "مرحله نیمه‌نهایی"
      qfNodes.any { it.match != null } -> "مرحله یک‌چهارم نهایی"
      else -> "مرحله گروهی سوئیسی (دور ${JalaliCalendar.toPersianDigits((swissRoundsDone + 1).coerceAtMost(7).toString())} از ۷)"
    }

    val goalCounts = mutableMapOf<String, Int>()
    val assistCounts = mutableMapOf<String, Int>()
    scMatches.filter { it.status == "completed" }.forEach { m ->
      m.scorerPlayerIds.orEmpty().forEach { pid -> goalCounts[pid] = (goalCounts[pid] ?: 0) + 1 }
      m.assistPlayerIds.orEmpty().forEach { pid -> assistCounts[pid] = (assistCounts[pid] ?: 0) + 1 }
    }
    val topScorer = allPlayers
      .filter { (goalCounts[it.id] ?: 0) > 0 }
      .map { p -> GameDomainLogic.LeaguePlayerStatEntry(p, clubById[p.clubId]?.nameFa ?: p.clubNameFa.orEmpty(), goalCounts[p.id] ?: 0) }
      .maxWithOrNull(compareBy<GameDomainLogic.LeaguePlayerStatEntry> { it.count }.thenBy { it.player.ovr })
    val topAssist = allPlayers
      .filter { (assistCounts[it.id] ?: 0) > 0 }
      .map { p -> GameDomainLogic.LeaguePlayerStatEntry(p, clubById[p.clubId]?.nameFa ?: p.clubNameFa.orEmpty(), assistCounts[p.id] ?: 0) }
      .maxWithOrNull(compareBy<GameDomainLogic.LeaguePlayerStatEntry> { it.count }.thenBy { it.player.ovr })

    return SuperCupBracketState(
      allLeaguesFinished = allFinished,
      leagueStatuses = leagueStatuses,
      qualifiedClubs = qualified,
      swissStandings = swissStandings,
      swissRoundsCompleted = swissRoundsDone,
      qfNodes = qfNodes,
      sfNodes = sfNodes,
      finalNode = finalNode,
      champion = champion,
      runnerUp = runnerUp,
      currentStageTitleFa = stageTitle,
      topScorer = topScorer,
      topAssist = topAssist,
    )
  }
}
