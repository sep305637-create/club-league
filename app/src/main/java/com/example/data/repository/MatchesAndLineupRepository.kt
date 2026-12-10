package com.example.data.repository

import com.example.data.model.*
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.toFriendlyPersianFirestoreMessage
import com.example.util.JalaliCalendar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MatchesAndLineupRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  private fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")

  suspend fun saveClubDefaultLineup(
    clubId: String,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ): Result<Unit> {
    val path = "clubs/$clubId"
    return try {
      requireUid()
      val cleanXi = lineupIds.distinct().take(11)
      val cleanBench = benchIds.distinct().filter { it !in cleanXi.toSet() }.take(12)
      val updates = mutableMapOf<String, Any>(
        "defaultFormation" to formation,
        "defaultTactic" to TacticType.fromKey(tactic).key,
        "defaultStrategy" to TeamStrategy.fromKey(strategy).key,
        "defaultLineupIds" to cleanXi,
        "defaultBenchIds" to cleanBench,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!penaltyTakerId.isNullOrBlank()) updates["defaultPenaltyTakerId"] = penaltyTakerId
      if (!freeKickTakerId.isNullOrBlank()) updates["defaultFreeKickTakerId"] = freeKickTakerId
      db.collection("clubs").document(clubId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun savePerMatchLineup(
    match: MatchDto,
    isHome: Boolean,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ): Result<Unit> {
    val path = "matches/${match.id}"
    return try {
      requireUid()
      val cleanXi = lineupIds.distinct().take(11)
      val cleanBench = benchIds.distinct().filter { it !in cleanXi.toSet() }.take(12)
      val prefix = if (isHome) "home" else "away"
      val map = mutableMapOf<String, Any>(
        "${prefix}Formation" to formation,
        "${prefix}Tactic" to TacticType.fromKey(tactic).key,
        "${prefix}Strategy" to TeamStrategy.fromKey(strategy).key,
        "${prefix}LineupIds" to cleanXi,
        "${prefix}BenchIds" to cleanBench,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!penaltyTakerId.isNullOrBlank()) map["${prefix}PenaltyTakerId"] = penaltyTakerId
      if (!freeKickTakerId.isNullOrBlank()) map["${prefix}FreeKickTakerId"] = freeKickTakerId
      db.collection("matches").document(match.id).update(map).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun scheduleFriendlyMatch(homeClub: ClubDto, awayClub: ClubDto, cost: Long): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val matchId = "fr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    val matchRef = db.collection("matches").document(matchId)
    val schedule = GameDomainLogic.computeFriendlySchedule(
      homeClubId = homeClub.id,
      awayClubId = awayClub.id,
      homeClubName = homeClub.nameFa,
      awayClubName = awayClub.nameFa,
    )
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < cost) throw IllegalStateException("موجودی FC Coin کافی نیست.")
        val nextC = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, cost, isAdmin)
        tx.update(userRef, mapOf("fcTokenBalance" to nextC, "updatedAt" to FieldValue.serverTimestamp()))
        economyRepo.addLedgerEntry(tx, uid, -cost, nextC, "match", "ثبت بازی دوستانه برابر ${awayClub.nameFa}", "coin", "expense")
        tx.set(
          matchRef,
          mapOf(
            "realm" to REALM_FCM_GLOBAL, "seasonNumber" to 1, "leagueCode" to homeClub.leagueCode,
            "matchType" to "friendly", "roundNumber" to 1, "homeClubId" to homeClub.id, "awayClubId" to awayClub.id,
            "homeClubName" to homeClub.nameFa, "awayClubName" to awayClub.nameFa,
            "homeOwnerUid" to homeClub.ownerUid, "awayOwnerUid" to awayClub.ownerUid,
            "scheduledAtMs" to schedule.scheduledAtMs, "kickoffJalali" to schedule.kickoffJalali,
            "kickoffIrst" to schedule.kickoffIrst, "status" to "scheduled",
            "homeFormation" to homeClub.defaultFormation, "homeTactic" to TacticType.fromKey(homeClub.defaultTactic).key,
            "homeStrategy" to TeamStrategy.fromKey(homeClub.defaultStrategy).key,
            "awayFormation" to awayClub.defaultFormation, "awayTactic" to TacticType.fromKey(awayClub.defaultTactic).key,
            "awayStrategy" to TeamStrategy.fromKey(awayClub.defaultStrategy).key,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, matchRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun syncFriendlyMatchKickoffIfNeeded(match: MatchDto): Result<Boolean> {
    if (match.matchType != "friendly" || match.status != "scheduled") return Result.success(false)
    val path = "matches/${match.id}"
    return try {
      val uid = requireUid()
      if (match.homeOwnerUid != uid && match.awayOwnerUid != uid) return Result.success(false)
      val snap = db.collection("matches").document(match.id).get().await()
      val rawMatch = snap.toObject(MatchDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: return Result.success(false)
      val normalized = GameDomainLogic.normalizeFriendlyMatchForSchedule(rawMatch)
      if (normalized.kickoffIrst == rawMatch.kickoffIrst &&
        normalized.kickoffJalali == rawMatch.kickoffJalali &&
        normalized.scheduledAtMs == rawMatch.scheduledAtMs
      ) {
        return Result.success(false)
      }
      db.collection("matches").document(match.id).update(
        mapOf(
          "kickoffIrst" to normalized.kickoffIrst,
          "kickoffJalali" to normalized.kickoffJalali,
          "scheduledAtMs" to normalized.scheduledAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun processAutomaticMatchLifecycle(
    match: MatchDto,
    homeClub: ClubDto,
    awayClub: ClubDto,
    homePlayers: List<PlayerDto>,
    awayPlayers: List<PlayerDto>,
    allClubs: List<ClubDto> = emptyList(),
  ): Result<Boolean> {
    val uid = requireUid()
    val effectiveHomeOwnerUid = match.homeOwnerUid.ifBlank { homeClub.ownerUid }
    val effectiveAwayOwnerUid = match.awayOwnerUid.ifBlank { awayClub.ownerUid }
    val isParticipant = effectiveHomeOwnerUid == uid || effectiveAwayOwnerUid == uid
    val canDriveMatch = isParticipant || match.matchType in listOf("league", "knockout")
    if (!canDriveMatch && !isParticipant) return Result.success(false)

    val matchRef = db.collection("matches").document(match.id)
    val userRef = db.collection("users").document(uid)
    val payoutRef = db.collection("match_payouts").document("${match.id}_$uid")

    return try {
      val now = System.currentTimeMillis()
      val outcome = MatchEngine.simulateMatchOutcome(
        homeClub = homeClub,
        awayClub = awayClub,
        homePlayers = homePlayers,
        awayPlayers = awayPlayers,
        match = match,
        seed = MatchEventCodec.deterministicSeed(match.id, match.scheduledAtMs),
      )

      val myClubs = buildList {
        if (homeClub.ownerUid == uid) add(homeClub to homePlayers)
        if (awayClub.ownerUid == uid) add(awayClub to awayPlayers)
      }
      val myPlayerDocs = myClubs.flatMap { (_, squad) ->
        squad.filter { !it.retired }.map { p -> db.collection("players").document(p.id) }
      }.distinctBy { it.path }

      val settledMatch = db.runTransaction { tx ->
        val fresh = tx.get(matchRef).toObject(MatchDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction null
        val alreadyPaid = if (isParticipant) tx.get(payoutRef).exists() else true
        val user = if (isParticipant && !alreadyPaid) {
          tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null
        val freshPlayers = if (isParticipant && !alreadyPaid) {
          myPlayerDocs.mapNotNull { ref ->
            tx.get(ref).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          }
        } else emptyList()

        val kickoffMs = fresh.scheduledAtMs
        val revealMs = fresh.revealAtMs ?: (kickoffMs + GameDomainLogic.REVEAL_LOCK_MS)
        var effectiveHomeScore = fresh.homeScore ?: outcome.homeScore
        var effectiveAwayScore = fresh.awayScore ?: outcome.awayScore
        val isKnockoutElimination = fresh.matchType == "knockout" && fresh.cupStage in listOf("qf", "sf", "final")
        val computedPenalties = if (isKnockoutElimination && outcome.homeScore == outcome.awayScore) {
          SuperCupEngine.computePenaltyShootout(fresh.id, kickoffMs)
        } else null
        var effectivePenHome = fresh.penaltyHomeScore ?: computedPenalties?.first
        var effectivePenAway = fresh.penaltyAwayScore ?: computedPenalties?.second
        var updatedMatchForNews: MatchDto? = null

        when (fresh.status) {
          "scheduled" -> {
            if (kickoffMs <= 0L || now < kickoffMs || !canDriveMatch) {
              return@runTransaction null
            }
            val payload = mutableMapOf<String, Any>(
              "computedAtMs" to kickoffMs,
              "revealAtMs" to (kickoffMs + GameDomainLogic.REVEAL_LOCK_MS),
              "homeScore" to outcome.homeScore,
              "awayScore" to outcome.awayScore,
              "scorerPlayerIds" to outcome.scorerPlayerIds,
              "assistPlayerIds" to outcome.assistPlayerIds,
              "scorerNames" to outcome.scorerNames,
              "assistNames" to outcome.assistNames,
              "reportSummary" to outcome.reportSummary,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (computedPenalties != null) {
              payload["penaltyHomeScore"] = computedPenalties.first
              payload["penaltyAwayScore"] = computedPenalties.second
            }
            if (now < kickoffMs + GameDomainLogic.REVEAL_LOCK_MS) {
              payload["status"] = "in_progress"
              tx.update(matchRef, payload)
              return@runTransaction null
            } else {
              payload["status"] = "completed"
              tx.update(matchRef, payload)
              effectiveHomeScore = outcome.homeScore
              effectiveAwayScore = outcome.awayScore
              effectivePenHome = computedPenalties?.first
              effectivePenAway = computedPenalties?.second
              updatedMatchForNews = fresh.copy(
                status = "completed",
                homeScore = outcome.homeScore,
                awayScore = outcome.awayScore,
                penaltyHomeScore = computedPenalties?.first,
                penaltyAwayScore = computedPenalties?.second,
                scorerPlayerIds = outcome.scorerPlayerIds,
                assistPlayerIds = outcome.assistPlayerIds,
                scorerNames = outcome.scorerNames,
                assistNames = outcome.assistNames,
                reportSummary = outcome.reportSummary,
              )
            }
          }
          "in_progress" -> {
            if (now < revealMs || !canDriveMatch) {
              return@runTransaction null
            }
            tx.update(
              matchRef,
              mapOf(
                "status" to "completed",
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            effectiveHomeScore = fresh.homeScore ?: outcome.homeScore
            effectiveAwayScore = fresh.awayScore ?: outcome.awayScore
            updatedMatchForNews = fresh.copy(
              status = "completed",
              homeScore = effectiveHomeScore,
              awayScore = effectiveAwayScore,
              penaltyHomeScore = effectivePenHome,
              penaltyAwayScore = effectivePenAway,
            )
          }
          "completed" -> {
            if (!isParticipant || alreadyPaid) return@runTransaction null
            effectiveHomeScore = fresh.homeScore ?: outcome.homeScore
            effectiveAwayScore = fresh.awayScore ?: outcome.awayScore
          }
          else -> return@runTransaction null
        }

        // One-time idempotent settlement per user participant (career stats, rewards, player energy/goals/assists/injuries)
        if (isParticipant && !alreadyPaid) {
          val freshHomeOwner = fresh.homeOwnerUid.ifBlank { homeClub.ownerUid }
          val freshAwayOwner = fresh.awayOwnerUid.ifBlank { awayClub.ownerUid }
          val isHome = freshHomeOwner == uid
          val isAway = freshAwayOwner == uid
          val isLeagueMatch = fresh.matchType == "league"
          val isKnockoutMatch = fresh.matchType == "knockout"
          val penHome = effectivePenHome
          val penAway = effectivePenAway
          val penWinHome = isKnockoutElimination && effectiveHomeScore == effectiveAwayScore && penHome != null && penAway != null && penHome > penAway
          val penWinAway = isKnockoutElimination && effectiveHomeScore == effectiveAwayScore && penHome != null && penAway != null && penAway > penHome
          val won = (isHome && (effectiveHomeScore > effectiveAwayScore || penWinHome)) ||
            (isAway && (effectiveAwayScore > effectiveHomeScore || penWinAway))
          val draw = effectiveHomeScore == effectiveAwayScore && !penWinHome && !penWinAway
          val rewardCoins = when {
            isLeagueMatch -> {
              val rewards = LeagueRewardsCatalog.forLeague(fresh.leagueCode)
              when {
                won -> rewards.winCoins
                draw -> rewards.drawCoins
                else -> 0L
              }
            }
            isKnockoutMatch -> {
              when {
                won -> SuperCupEngine.WIN_COINS
                draw -> SuperCupEngine.DRAW_COINS
                else -> 0L
              }
            }
            else -> 0L
          }

          tx.set(
            payoutRef,
            mapOf(
              "matchId" to fresh.id,
              "uid" to uid,
              "leagueCode" to (fresh.leagueCode ?: ""),
              "coinsPaid" to rewardCoins,
              "diamondsPaid" to 0,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )

          if (user != null) {
            val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
            val nextCoins = AdminAccessPolicy.effectiveCoinsAfterIncome(user.fcTokenBalance, rewardCoins, isAdmin)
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
              economyRepo.addLedgerEntry(
                tx = tx,
                uid = uid,
                delta = rewardCoins,
                balanceAfter = nextCoins,
                category = "match_reward",
                descriptionFa = "پاداش مسابقه ${fresh.homeClubName} - ${fresh.awayClubName}",
                currencyType = "coin",
                entryType = "income",
              )
            }
          }

          val updateByPlayerId = outcome.playerUpdates.associateBy { it.playerId }
          freshPlayers.forEach { p ->
            val pRef = db.collection("players").document(p.id)
            if (p.injuryMatchesRemaining > 0) {
              // Prior injury ticks down by 1 match upon club completing this match
              val nextRem = (p.injuryMatchesRemaining - 1).coerceAtLeast(0)
              val nextInjStatus = if (nextRem == 0) "healthy" else "minor"
              val recoveredEnergy = (p.energy + 8).coerceIn(0, 100)
              tx.update(
                pRef,
                mapOf(
                  "injuryMatchesRemaining" to nextRem,
                  "injuryStatus" to nextInjStatus,
                  "energy" to recoveredEnergy,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
            } else {
              val upd = updateByPlayerId[p.id]
              if (upd != null) {
                val pUpdates = mutableMapOf<String, Any>(
                  "energy" to upd.nextEnergy.coerceIn(0, 100),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (upd.newInjuryMatches in 1..2) {
                  pUpdates["injuryMatchesRemaining"] = upd.newInjuryMatches
                  pUpdates["injuryStatus"] = upd.newInjuryStatus
                }
                if (upd.goalsScoredDelta > 0) {
                  pUpdates["goalsCount"] = p.goalsCount + upd.goalsScoredDelta
                }
                if (upd.assistsDelta > 0) {
                  pUpdates["assistsCount"] = p.assistsCount + upd.assistsDelta
                }
                tx.update(pRef, pUpdates)
              }
            }
          }
        }

        updatedMatchForNews
      }.await()

      if (settledMatch != null && settledMatch.matchType == "league") {
        val leagueClubs = allClubs.filter { it.leagueCode == settledMatch.leagueCode }
        val standings = if (leagueClubs.isNotEmpty()) {
          GameDomainLogic.computeLeagueStandings(leagueClubs, listOf(settledMatch))
        } else emptyList()
        val hClub = leagueClubs.firstOrNull { it.id == settledMatch.homeClubId }
        val aClub = leagueClubs.firstOrNull { it.id == settledMatch.awayClubId }
        if (NewsAndAwardsEngine.evaluateMatchImportance(settledMatch, hClub, aClub, standings)) {
          val hs = settledMatch.homeScore ?: 0
          val awayS = settledMatch.awayScore ?: 0
          val newsId = NewsAndAwardsEngine.buildMatchNewsDocId(settledMatch.id)
          val newsRef = db.collection("news").document(newsId)
          val cleanBody = MatchEventCodec.humanSummaryText(settledMatch.reportSummary)
            .ifBlank { "این مسابقه حساس لیگ با نتیجه‌ای تماشایی به پایان رسید." }
          runCatching {
            db.runTransaction { tx ->
              if (tx.get(newsRef).exists()) return@runTransaction
              val payload = mutableMapOf<String, Any>(
                "realm" to REALM_FCM_GLOBAL,
                "newsType" to "match",
                "importance" to "important",
                "eventKey" to newsId,
                "clubId" to if (hs >= awayS) settledMatch.homeClubId else settledMatch.awayClubId,
                "titleFa" to "نتیجه مهم | ${settledMatch.homeClubName} ${JalaliCalendar.toPersianDigits(hs.toString())} - ${JalaliCalendar.toPersianDigits(awayS.toString())} ${settledMatch.awayClubName}",
                "body" to cleanBody,
                "sourceName" to "گزارشگر رسمی کلاب لیگ",
                "publishedJalali" to JalaliCalendar.todayJalaliSlash(),
                "publishedAtMs" to System.currentTimeMillis(),
                "likesCount" to 0,
                "authorUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
              settledMatch.leagueCode?.takeIf { it.isNotBlank() }?.let { payload["leagueCode"] = it }
              tx.set(newsRef, payload)
            }.await()
          }
        }
      }
      Result.success(settledMatch != null)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
