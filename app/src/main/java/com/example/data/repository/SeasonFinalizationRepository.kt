package com.example.data.repository

import com.example.data.model.*
import com.example.util.JalaliCalendar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class SeasonFinalizationRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  suspend fun settleUnclaimedLeagueMatchReward(match: MatchDto): Boolean {
    val uid = auth.currentUser?.uid ?: return false
    if (match.status != "completed" || match.matchType !in listOf("league", "knockout")) return false
    val isHome = match.homeOwnerUid == uid
    val isAway = match.awayOwnerUid == uid
    if (!isHome && !isAway) return false

    val payoutRef = db.collection("match_payouts").document("${match.id}_$uid")
    val matchRef = db.collection("matches").document(match.id)
    val userRef = db.collection("users").document(uid)
    val rewards = LeagueRewardsCatalog.forLeague(match.leagueCode)

    return runCatching {
      db.runTransaction { tx ->
        val payoutSnap = tx.get(payoutRef)
        if (payoutSnap.exists()) return@runTransaction false
        val freshMatch = tx.get(matchRef).toObject(MatchDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction false
        if (freshMatch.status != "completed" || freshMatch.matchType !in listOf("league", "knockout")) return@runTransaction false
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction false

        val hs = freshMatch.homeScore ?: return@runTransaction false
        val awayS = freshMatch.awayScore ?: return@runTransaction false
        val isKnockoutElimination = freshMatch.matchType == "knockout" && freshMatch.cupStage in listOf("qf", "sf", "final")
        val penH = freshMatch.penaltyHomeScore
        val penA = freshMatch.penaltyAwayScore
        val penWinHome = isKnockoutElimination && hs == awayS && penH != null && penA != null && penH > penA
        val penWinAway = isKnockoutElimination && hs == awayS && penH != null && penA != null && penA > penH
        val won = (isHome && (hs > awayS || penWinHome)) || (isAway && (awayS > hs || penWinAway))
        val draw = hs == awayS && !penWinHome && !penWinAway
        val rewardCoins = if (freshMatch.matchType == "knockout") {
          when {
            won -> SuperCupEngine.WIN_COINS
            draw -> SuperCupEngine.DRAW_COINS
            else -> 0L
          }
        } else {
          when {
            won -> rewards.winCoins
            draw -> rewards.drawCoins
            else -> 0L
          }
        }
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterIncome(user.fcTokenBalance, rewardCoins, isAdmin)

        tx.set(
          payoutRef,
          mapOf(
            "matchId" to freshMatch.id,
            "uid" to uid,
            "leagueCode" to (freshMatch.leagueCode ?: ""),
            "coinsPaid" to rewardCoins,
            "diamondsPaid" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        tx.update(
          userRef,
          mapOf(
            "fcTokenBalance" to nextCoins,
            "careerMatches" to (user.careerMatches + 1),
            "careerWins" to (user.careerWins + if (won) 1 else 0),
            "careerDraws" to (user.careerDraws + if (draw) 1 else 0),
            "careerLosses" to (user.careerLosses + if (!won && !draw) 1 else 0),
            "globalRankScore" to (user.globalRankScore + if (won) 25 else if (draw) 10 else 2),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (rewardCoins > 0L) {
          val compTitle = if (freshMatch.matchType == "knockout") SuperCupEngine.SUPER_CUP_NAME_FA else rewards.leagueNameFa
          economyRepo.addLedgerEntry(
            tx = tx,
            uid = uid,
            delta = rewardCoins,
            balanceAfter = nextCoins,
            category = "match_reward",
            descriptionFa = "پاداش رسمی ($compTitle): ${freshMatch.homeClubName} - ${freshMatch.awayClubName}",
            currencyType = "coin",
            entryType = "income",
          )
        }
        true
      }.await()
    }.getOrDefault(false)
  }

  suspend fun finalizeLeagueSeasonAndOwnAwards(
    league: LeagueSeed,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
    seasonNumber: Int = 1,
  ): LeagueSeasonSummary? {
    val uid = auth.currentUser?.uid ?: return null
    val summary = NewsAndAwardsEngine.computeLeagueSeasonSummary(league, allClubs, allPlayers, allMatches)
    if (!summary.isSeasonFinished) return summary

    val champ = summary.champion
    val second = summary.runnerUp
    val third = summary.thirdPlace
    val scorer = summary.topScorer
    val assist = summary.topAssist
    val best = summary.bestPlayer

    // 1. Idempotent deterministic Champion News doc (nw_ch_s1_<leagueCode>)
    if (champ != null) {
      val newsId = NewsAndAwardsEngine.buildChampionNewsDocId(seasonNumber, league.code)
      val newsRef = db.collection("news").document(newsId)
      runCatching {
        db.runTransaction { tx ->
          if (tx.get(newsRef).exists()) return@runTransaction
          val sb = StringBuilder()
          sb.append("قهرمان: ${champ.nameFa} (${JalaliCalendar.toPersianDigits(champ.pts.toString())} امتیاز)")
          if (second != null) sb.append(" | نایب‌قهرمان: ${second.nameFa} (${JalaliCalendar.toPersianDigits(second.pts.toString())} امتیاز)")
          if (third != null) sb.append(" | سوم: ${third.nameFa} (${JalaliCalendar.toPersianDigits(third.pts.toString())} امتیاز)")
          if (scorer != null) sb.append(" | آقای گل: ${scorer.player.nameFa} (${JalaliCalendar.toPersianDigits(scorer.count.toString())} گل)")
          if (assist != null) sb.append(" | آقای پاس گل: ${assist.player.nameFa} (${JalaliCalendar.toPersianDigits(assist.count.toString())} پاس گل)")
          if (best != null) sb.append(" | بهترین بازیکن فصل: ${best.player.nameFa}")

          tx.set(
            newsRef,
            mapOf(
              "realm" to REALM_FCM_GLOBAL,
              "newsType" to "champion",
              "importance" to "important",
              "eventKey" to newsId,
              "leagueCode" to league.code,
              "clubId" to champ.id,
              "playerId" to (best?.player?.id ?: ""),
              "playerName" to (best?.player?.nameFa ?: ""),
              "titleFa" to "قهرمان ${league.nameFa} (فصل ${JalaliCalendar.toPersianDigits(seasonNumber.toString())}): ${champ.nameFa}",
              "body" to sb.toString(),
              "sourceName" to "کمیته مسابقات کلاب لیگ",
              "publishedJalali" to JalaliCalendar.todayJalaliSlash(),
              "publishedAtMs" to System.currentTimeMillis(),
              "likesCount" to 0,
              "authorUid" to uid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }.await()
      }
    }

    // 2. Claim current user's own earned season awards idempotently via /season_awards/{id}
    val rewards = LeagueRewardsCatalog.forLeague(league.code)
    val myClaims = mutableListOf<Triple<String, Pair<Long, Int>, String>>()
    if (champ?.ownerUid == uid) {
      myClaims += Triple("champion", rewards.championCoins to rewards.championDiamonds, "جایزه قهرمانی ${league.nameFa}")
    } else if (second?.ownerUid == uid) {
      myClaims += Triple("runner_up", rewards.runnerUpCoins to rewards.runnerUpDiamonds, "جایزه نایب‌قهرمانی ${league.nameFa}")
    } else if (third?.ownerUid == uid) {
      myClaims += Triple("third", rewards.thirdCoins to rewards.thirdDiamonds, "جایزه مقام سوم ${league.nameFa}")
    }

    if (scorer != null) {
      val scorerClubOwner = allClubs.firstOrNull { it.id == scorer.player.clubId }?.ownerUid
      if (scorerClubOwner == uid) {
        myClaims += Triple("top_scorer", rewards.topScorerCoins to rewards.topScorerDiamonds, "جایزه آقای گلی ${league.nameFa} (${scorer.player.nameFa})")
      }
    }
    if (assist != null) {
      val assistClubOwner = allClubs.firstOrNull { it.id == assist.player.clubId }?.ownerUid
      if (assistClubOwner == uid) {
        myClaims += Triple("top_assist", rewards.topAssistCoins to rewards.topAssistDiamonds, "جایزه آقای پاس گلی ${league.nameFa} (${assist.player.nameFa})")
      }
    }

    myClaims.forEach { (role, pair, title) ->
      val (coins, diamonds) = pair
      val awardId = "s${seasonNumber}_${league.code}_${role}_${uid}"
      val awardRef = db.collection("season_awards").document(awardId)
      val userRef = db.collection("users").document(uid)
      val champClubRef = if (role == "champion" && champ != null) db.collection("clubs").document(champ.id) else null
      runCatching {
        db.runTransaction { tx ->
          if (tx.get(awardRef).exists()) return@runTransaction
          val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return@runTransaction
          val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
          val clubSnap = champClubRef?.let { tx.get(it) }
          val nextCoins = AdminAccessPolicy.effectiveCoinsAfterIncome(user.fcTokenBalance, coins, isAdmin)
          val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterIncome(user.diamondBalance, diamonds.toLong(), isAdmin)
          tx.set(
            awardRef,
            mapOf(
              "uid" to uid,
              "seasonNumber" to seasonNumber,
              "leagueCode" to league.code,
              "awardRole" to role,
              "coinsPaid" to coins,
              "diamondsPaid" to diamonds,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          val userUpdates = mutableMapOf<String, Any>(
            "fcTokenBalance" to nextCoins,
            "diamondBalance" to nextDiamonds,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (role == "champion") {
            userUpdates["careerTitles"] = user.careerTitles + 1
            userUpdates["globalRankScore"] = user.globalRankScore + 200
          }
          tx.update(userRef, userUpdates)
          if (champClubRef != null && clubSnap != null) {
            val prevTrophies = (clubSnap.getLong("trophiesCount") ?: 0L).toInt()
            val prevHonors = clubSnap.getString("honorsSummary").orEmpty()
            val newHonor = "قهرمان ${league.nameFa} (فصل ${JalaliCalendar.toPersianDigits(seasonNumber.toString())})"
            val nextHonors = if (prevHonors.isBlank()) newHonor else "$prevHonors • $newHonor".take(490)
            tx.update(
              champClubRef,
              mapOf(
                "trophiesCount" to (prevTrophies + 1),
                "honorsSummary" to nextHonors,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          if (coins > 0L) {
            economyRepo.addLedgerEntry(tx, uid, coins, nextCoins, "season_award", "$title (${coins} سکه)", "coin", "income")
          }
          if (diamonds > 0) {
            economyRepo.addLedgerEntry(tx, uid, diamonds.toLong(), nextDiamonds, "season_award", "$title (${diamonds} الماس)", "diamond", "income")
          }
        }.await()
      }
    }

    runCatching {
      val lgRef = db.collection("leagues").document(league.code)
      val snap = lgRef.get().await()
      if (snap.exists() && snap.getBoolean("seasonFinished") != true) {
        lgRef.update(mapOf("seasonFinished" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
      }
    }
    return summary
  }

  suspend fun syncSuperCupProgressionAndAwards(
    leagues: List<LeagueDto>,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
    seasonNumber: Int = 1,
  ): SuperCupBracketState {
    val uid = auth.currentUser?.uid
    val state = SuperCupEngine.buildBracketState(leagues, allClubs, allPlayers, allMatches, seasonNumber)
    if (uid == null || !state.allLeaguesFinished || state.qualifiedClubs.size < SuperCupEngine.TOTAL_QUALIFIED_TEAMS) {
      return state
    }

    // 1. Idempotently generate next Super Cup round (Swiss R1..R7 or QF/SF/Final)
    val missing = SuperCupEngine.generateNextMissingKnockoutMatches(
      qualifiedClubs = state.qualifiedClubs,
      superCupMatches = allMatches,
      seasonNumber = seasonNumber,
    )
    if (missing.isNotEmpty()) {
      runCatching {
        val batch = db.batch()
        missing.forEach { m ->
          val docRef = db.collection("matches").document(m.id)
          val payload = mutableMapOf<String, Any>(
            "realm" to REALM_FCM_GLOBAL,
            "seasonNumber" to m.seasonNumber,
            "leagueCode" to SuperCupEngine.SUPER_CUP_LEAGUE_CODE,
            "matchType" to "knockout",
            "cupStage" to (m.cupStage ?: "swiss"),
            "roundNumber" to m.roundNumber,
            "homeClubId" to m.homeClubId,
            "awayClubId" to m.awayClubId,
            "homeClubName" to m.homeClubName,
            "awayClubName" to m.awayClubName,
            "homeOwnerUid" to m.homeOwnerUid,
            "awayOwnerUid" to m.awayOwnerUid,
            "scheduledAtMs" to m.scheduledAtMs,
            "kickoffJalali" to m.kickoffJalali,
            "kickoffIrst" to m.kickoffIrst,
            "status" to "scheduled",
            "homeFormation" to (m.homeFormation ?: "4-3-3"),
            "homeTactic" to TacticType.fromKey(m.homeTactic).key,
            "homeStrategy" to TeamStrategy.fromKey(m.homeStrategy).key,
            "awayFormation" to (m.awayFormation ?: "4-3-3"),
            "awayTactic" to TacticType.fromKey(m.awayTactic).key,
            "awayStrategy" to TeamStrategy.fromKey(m.awayStrategy).key,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          batch.set(docRef, payload)
        }
        batch.commit().await()
      }
    }

    // 2. Final Super Cup champion news + idempotent user awards (NO 3rd place prize)
    val champ = state.champion ?: return state
    val runnerUp = state.runnerUp
    val newsId = NewsAndAwardsEngine.buildChampionNewsDocId(seasonNumber, SuperCupEngine.SUPER_CUP_LEAGUE_CODE)
    runCatching {
      val newsRef = db.collection("news").document(newsId)
      db.runTransaction { tx ->
        if (tx.get(newsRef).exists()) return@runTransaction
        val sb = StringBuilder("قهرمان سوپرکاپ: ${champ.nameFa}")
        if (runnerUp != null) sb.append(" | نایب‌قهرمان: ${runnerUp.nameFa}")
        state.topScorer?.let { sb.append(" | آقای گل: ${it.player.nameFa} (${JalaliCalendar.toPersianDigits(it.count.toString())} گل)") }
        state.topAssist?.let { sb.append(" | آقای پاس گل: ${it.player.nameFa} (${JalaliCalendar.toPersianDigits(it.count.toString())} پاس گل)") }
        tx.set(
          newsRef,
          mapOf(
            "realm" to REALM_FCM_GLOBAL,
            "newsType" to "champion",
            "importance" to "important",
            "eventKey" to newsId,
            "leagueCode" to SuperCupEngine.SUPER_CUP_LEAGUE_CODE,
            "clubId" to champ.id,
            "playerId" to (state.topScorer?.player?.id ?: ""),
            "playerName" to (state.topScorer?.player?.nameFa ?: ""),
            "titleFa" to "قهرمان سوپرکاپ کلاب لیگ (فصل ${JalaliCalendar.toPersianDigits(seasonNumber.toString())}): ${champ.nameFa}",
            "body" to sb.toString(),
            "sourceName" to "کمیته مسابقات کلاب لیگ",
            "publishedJalali" to JalaliCalendar.todayJalaliSlash(),
            "publishedAtMs" to System.currentTimeMillis(),
            "likesCount" to 0,
            "authorUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
    }

    val claims = mutableListOf<Triple<String, Pair<Long, Int>, String>>()
    if (champ.ownerUid == uid) {
      claims += Triple("champion", SuperCupEngine.CHAMPION_COINS to SuperCupEngine.CHAMPION_DIAMONDS, "جایزه قهرمانی سوپرکاپ کلاب لیگ")
    } else if (runnerUp?.ownerUid == uid) {
      claims += Triple("runner_up", SuperCupEngine.RUNNER_UP_COINS to SuperCupEngine.RUNNER_UP_DIAMONDS, "جایزه نایب‌قهرمانی سوپرکاپ کلاب لیگ")
    }
    state.topScorer?.let { sc ->
      if (allClubs.firstOrNull { it.id == sc.player.clubId }?.ownerUid == uid) {
        claims += Triple("top_scorer", SuperCupEngine.TOP_SCORER_COINS to SuperCupEngine.TOP_SCORER_DIAMONDS, "جایزه آقای گلی سوپرکاپ (${sc.player.nameFa})")
      }
    }
    state.topAssist?.let { ast ->
      if (allClubs.firstOrNull { it.id == ast.player.clubId }?.ownerUid == uid) {
        claims += Triple("top_assist", SuperCupEngine.TOP_ASSIST_COINS to SuperCupEngine.TOP_ASSIST_DIAMONDS, "جایزه آقای پاس گلی سوپرکاپ (${ast.player.nameFa})")
      }
    }
    claims.forEach { (role, pair, title) ->
      val (coins, diamonds) = pair
      val awardId = "s${seasonNumber}_${SuperCupEngine.SUPER_CUP_LEAGUE_CODE}_${role}_${uid}"
      val awardRef = db.collection("season_awards").document(awardId)
      val userRef = db.collection("users").document(uid)
      val champClubRef = if (role == "champion") db.collection("clubs").document(champ.id) else null
      runCatching {
        db.runTransaction { tx ->
          if (tx.get(awardRef).exists()) return@runTransaction
          val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return@runTransaction
          val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
          val clubSnap = champClubRef?.let { tx.get(it) }
          val nextCoins = AdminAccessPolicy.effectiveCoinsAfterIncome(user.fcTokenBalance, coins, isAdmin)
          val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterIncome(user.diamondBalance, diamonds.toLong(), isAdmin)
          tx.set(
            awardRef,
            mapOf(
              "uid" to uid,
              "seasonNumber" to seasonNumber,
              "leagueCode" to SuperCupEngine.SUPER_CUP_LEAGUE_CODE,
              "awardRole" to role,
              "coinsPaid" to coins,
              "diamondsPaid" to diamonds,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          val userUpdates = mutableMapOf<String, Any>(
            "fcTokenBalance" to nextCoins,
            "diamondBalance" to nextDiamonds,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (role == "champion") {
            userUpdates["careerTitles"] = user.careerTitles + 1
            userUpdates["globalRankScore"] = user.globalRankScore + 350
          }
          tx.update(userRef, userUpdates)
          if (champClubRef != null && clubSnap != null) {
            val prevTrophies = (clubSnap.getLong("trophiesCount") ?: 0L).toInt()
            val prevHonors = clubSnap.getString("honorsSummary").orEmpty()
            val newHonor = "قهرمان سوپرکاپ (فصل ${JalaliCalendar.toPersianDigits(seasonNumber.toString())})"
            val nextHonors = if (prevHonors.isBlank()) newHonor else "$prevHonors • $newHonor".take(490)
            tx.update(
              champClubRef,
              mapOf(
                "trophiesCount" to (prevTrophies + 1),
                "honorsSummary" to nextHonors,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          if (coins > 0L) {
            economyRepo.addLedgerEntry(tx, uid, coins, nextCoins, "season_award", "$title (${coins} سکه)", "coin", "income")
          }
          if (diamonds > 0) {
            economyRepo.addLedgerEntry(tx, uid, diamonds.toLong(), nextDiamonds, "season_award", "$title (${diamonds} الماس)", "diamond", "income")
          }
        }.await()
      }
    }
    return state
  }
}
