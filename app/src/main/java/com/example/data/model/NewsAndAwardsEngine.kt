package com.example.data.model

import java.security.MessageDigest
import kotlin.math.abs

data class SeasonAwardCandidate(
  val player: PlayerDto,
  val club: ClubDto?,
  val score: Double,
  val goals: Int,
  val assists: Int,
  val matchesPlayed: Int,
)

data class LeagueSeasonSummary(
  val league: LeagueSeed,
  val isSeasonFinished: Boolean,
  val champion: ClubDto?,
  val runnerUp: ClubDto?,
  val thirdPlace: ClubDto?,
  val topScorer: GameDomainLogic.LeaguePlayerStatEntry?,
  val topAssist: GameDomainLogic.LeaguePlayerStatEntry?,
  val bestPlayer: SeasonAwardCandidate?,
  val totalLeagueMatches: Int,
  val completedLeagueMatches: Int,
)

object NewsAndAwardsEngine {

  private fun shortHash(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(20)
  }

  fun buildTransferNewsDocId(uniqueEventKey: String): String =
    "nw_tr_${shortHash(uniqueEventKey)}"

  fun buildMatchNewsDocId(matchId: String): String =
    "nw_m_${matchId.replace("[^A-Za-z0-9_-]".toRegex(), "_")}"

  fun buildChampionNewsDocId(seasonNumber: Int, leagueCode: String): String =
    "nw_ch_s${seasonNumber}_${leagueCode}"

  fun evaluateTransferImportance(
    player: PlayerDto,
    sellerClub: ClubDto?,
    buyerClub: ClubDto?,
    allClubs: List<ClubDto>,
    offeredCoins: Long,
    offeredDiamonds: Int,
  ): String {
    var score = 0
    if (player.ovr >= 85) score += 45
    else if (player.ovr >= 82) score += 28
    else if (player.ovr >= 78) score += 14

    if (player.popularityScore >= 85) score += 25
    else if (player.popularityScore >= 75) score += 14

    if (player.age <= 22 && player.potentialOvr >= 86) score += 20
    if (offeredDiamonds >= 50) score += 35
    else if (offeredDiamonds > 0) score += 18
    if (offeredCoins >= 70_000L) score += 30
    else if (offeredCoins >= 30_000L) score += 16

    if ((player.goalsCount + player.assistsCount) >= 8) score += 14

    fun clubImpact(club: ClubDto?): Int {
      if (club == null) return 0
      var pts = 0
      if (club.trophiesCount > 0) pts += 15
      val sameLeague = allClubs.filter { it.leagueCode == club.leagueCode }
        .sortedWith(compareByDescending<ClubDto> { it.pts }.thenByDescending { it.goalDifference }.thenByDescending { it.gf })
      val rank = sameLeague.indexOfFirst { it.id == club.id } + 1
      if (rank in 1..4 && club.played >= 3) pts += 18
      return pts
    }

    score += clubImpact(sellerClub) + clubImpact(buyerClub)

    return if (score >= 60) "important" else "normal"
  }

  fun evaluateMatchImportance(
    match: MatchDto,
    homeClub: ClubDto?,
    awayClub: ClubDto?,
    standings: List<ClubDto>,
  ): Boolean {
    if (match.matchType != "league") return false
    val hs = match.homeScore ?: return false
    val awayS = match.awayScore ?: return false

    if (abs(hs - awayS) >= 3 || (hs + awayS) >= 5) return true

    val homeRank = standings.indexOfFirst { it.id == match.homeClubId } + 1
    val awayRank = standings.indexOfFirst { it.id == match.awayClubId } + 1

    val bothStartedSeason = (homeClub?.played ?: 0) >= 2 && (awayClub?.played ?: 0) >= 2
    if (bothStartedSeason && homeRank in 1..4 && awayRank in 1..4) return true
    if (bothStartedSeason && homeRank in 1..2 && awayRank in 1..6 && awayS >= hs) return true

    val size = standings.size
    if (bothStartedSeason && size >= 10) {
      val bottomStart = (size - 3).coerceAtLeast(1)
      if (homeRank >= bottomStart && awayRank >= bottomStart && abs(homeRank - awayRank) <= 2) return true
      val upsetAway = homeRank in 1..3 && awayRank >= (size / 2 + 2) && awayS > hs
      val upsetHome = awayRank in 1..3 && homeRank >= (size / 2 + 2) && hs > awayS
      if (upsetAway || upsetHome) return true
    }

    val classicSlugs = setOf(
      "laliga_rma__laliga_fcb", "laliga_fcb__laliga_rma",
      "pgpl_per__pgpl_est", "pgpl_est__pgpl_per",
      "epl_mci__epl_liv", "epl_liv__epl_mci",
      "epl_ars__epl_tot", "epl_tot__epl_ars",
      "sa_int__sa_acm", "sa_acm__sa_int",
      "bun_bay__bun_bvb", "bun_bvb__bun_bay",
      "spl_hil__spl_nas", "spl_nas__spl_hil",
      "l1_psg__l1_om", "l1_om__l1_psg",
    )
    if ("${match.homeClubId}__${match.awayClubId}" in classicSlugs) return true

    return match.roundNumber >= 11 && ((homeClub?.pts ?: 0) >= 18 || (awayClub?.pts ?: 0) >= 18) && abs((homeClub?.pts ?: 0) - (awayClub?.pts ?: 0)) <= 4
  }

  fun computeLeagueSeasonSummary(
    league: LeagueSeed,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
  ): LeagueSeasonSummary {
    val leagueClubs = allClubs.filter { it.leagueCode == league.code }
    val leagueMatches = allMatches.filter { it.leagueCode == league.code && it.matchType == "league" }
    val completedMatches = leagueMatches.filter { it.status == "completed" && it.homeScore != null && it.awayScore != null }
    val expectedMinMatches = 91
    val isFinished = leagueMatches.size >= expectedMinMatches && completedMatches.size >= leagueMatches.size

    if (completedMatches.isEmpty()) {
      return LeagueSeasonSummary(
        league = league,
        isSeasonFinished = false,
        champion = null,
        runnerUp = null,
        thirdPlace = null,
        topScorer = null,
        topAssist = null,
        bestPlayer = null,
        totalLeagueMatches = leagueMatches.size,
        completedLeagueMatches = 0,
      )
    }

    val standings = GameDomainLogic.computeLeagueStandings(leagueClubs, leagueMatches)
    val topScorers = GameDomainLogic.computeTopScorers(leagueClubs, allPlayers, leagueMatches)
    val topAssists = GameDomainLogic.computeTopAssists(leagueClubs, allPlayers, leagueMatches)

    val rankByClubId = standings.mapIndexed { idx, c -> c.id to (idx + 1) }.toMap()
    val clubById = standings.associateBy { it.id }

    val goalsFromMatches = mutableMapOf<String, Int>()
    val assistsFromMatches = mutableMapOf<String, Int>()
    val playedMatchesByClub = mutableMapOf<String, Int>()
    completedMatches.forEach { m ->
      playedMatchesByClub[m.homeClubId] = (playedMatchesByClub[m.homeClubId] ?: 0) + 1
      playedMatchesByClub[m.awayClubId] = (playedMatchesByClub[m.awayClubId] ?: 0) + 1
      m.scorerPlayerIds.orEmpty().forEach { pid -> goalsFromMatches[pid] = (goalsFromMatches[pid] ?: 0) + 1 }
      m.assistPlayerIds.orEmpty().forEach { pid -> assistsFromMatches[pid] = (assistsFromMatches[pid] ?: 0) + 1 }
    }

    val leagueClubIds = leagueClubs.map { it.id }.toSet()
    val bestCandidate = allPlayers
      .filter { it.clubId in leagueClubIds }
      .map { player ->
        val goals = maxOf(player.goalsCount, goalsFromMatches[player.id] ?: 0)
        val assists = maxOf(player.assistsCount, assistsFromMatches[player.id] ?: 0)
        val club = clubById[player.clubId]
        val clubMatches = playedMatchesByClub[player.clubId] ?: (club?.played ?: 0)
        val clubRank = rankByClubId[player.clubId] ?: 14
        val rankBonus = ((15 - clubRank).coerceAtLeast(1)) * 2.5
        val teamPtsBonus = (club?.pts ?: 0) * 0.6
        val contributionScore = (goals * 6.0) + (assists * 4.2) + rankBonus + teamPtsBonus +
          (clubMatches * 0.8) + (player.ovr * 0.25)
        SeasonAwardCandidate(
          player = player,
          club = club,
          score = contributionScore,
          goals = goals,
          assists = assists,
          matchesPlayed = clubMatches,
        )
      }
      .filter { it.goals > 0 || it.assists > 0 || it.matchesPlayed > 0 }
      .sortedWith(
        compareByDescending<SeasonAwardCandidate> { it.score }
          .thenByDescending { it.goals + it.assists }
          .thenBy { rankByClubId[it.player.clubId] ?: 99 }
          .thenByDescending { it.player.ovr }
      )
      .firstOrNull()

    return LeagueSeasonSummary(
      league = league,
      isSeasonFinished = isFinished,
      champion = if (isFinished) standings.getOrNull(0) else standings.getOrNull(0),
      runnerUp = if (isFinished) standings.getOrNull(1) else standings.getOrNull(1),
      thirdPlace = if (isFinished) standings.getOrNull(2) else standings.getOrNull(2),
      topScorer = topScorers.firstOrNull(),
      topAssist = topAssists.firstOrNull(),
      bestPlayer = bestCandidate,
      totalLeagueMatches = leagueMatches.size,
      completedLeagueMatches = completedMatches.size,
    )
  }
}
