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
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.roundToInt

class TrainingAndEconomyRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) {
  private fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")

  private fun <T> safeSnapshots(path: String, uid: String, block: () -> Flow<T>): Flow<T> = flow {
    emitAll(
      block().catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        val toLog = fsErr ?: (err as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
          handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw err
      }
    )
  }.flowOn(Dispatchers.Default)

  internal fun addLedgerEntry(
    tx: Transaction,
    uid: String,
    delta: Long,
    balanceAfter: Long,
    category: String,
    descriptionFa: String,
    currencyType: String,
    entryType: String,
  ) {
    val ref = db.collection("users").document(uid).collection("ledger")
      .document("lg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
    tx.set(
      ref,
      mapOf(
        "uid" to uid,
        "delta" to delta,
        "balanceAfter" to balanceAfter.coerceAtLeast(0L),
        "category" to category.take(40),
        "descriptionFa" to descriptionFa.take(200),
        "jalaliDate" to JalaliCalendar.todayJalaliSlash(),
        "currencyType" to currencyType,
        "entryType" to entryType,
        "createdAt" to FieldValue.serverTimestamp(),
      ),
    )
  }

  fun observeMyCoaches(uid: String): Flow<List<CoachDto>> =
    safeSnapshots("coaches", uid) {
      db.collection("coaches").whereEqualTo("ownerUid", uid).snapshots().map { qs ->
        qs.toObjects(CoachDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
    }

  fun observeMyTrainingLogs(uid: String): Flow<List<TrainingLogDto>> =
    safeSnapshots("training_logs", uid) {
      db.collection("training_logs").whereEqualTo("ownerUid", uid).snapshots().map { qs ->
        qs.toObjects(TrainingLogDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  suspend fun claimDailyFreePack(rewardCoins: Long, bonusDiamonds: Long = 1L): Result<Pair<Long, Long>> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    return try {
      val result = db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val now = System.currentTimeMillis()
        if (now - user.lastDailyPackAtMs < 86_400_000L) {
          throw IllegalStateException("پک رایگان روزانه هر ۲۴ ساعت یک‌بار قابل دریافت است.")
        }
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterIncome(user.fcTokenBalance, rewardCoins, isAdmin)
        val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterIncome(user.diamondBalance, bonusDiamonds.coerceAtLeast(0L), isAdmin)
        tx.update(
          userRef,
          mapOf(
            "fcTokenBalance" to nextCoins,
            "diamondBalance" to nextDiamonds,
            "lastDailyPackAtMs" to now,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        addLedgerEntry(tx, uid, rewardCoins, nextCoins, "daily_pack", "پک رایگان روزانه ($rewardCoins FC Coin)", "coin", "income")
        if (bonusDiamonds > 0L) {
          addLedgerEntry(tx, uid, bonusDiamonds, nextDiamonds, "daily_pack", "پاداش الماس پک روزانه ($bonusDiamonds الماس)", "diamond", "income")
        }
        nextCoins to nextDiamonds
      }.await()
      Result.success(result)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun runTrainingSession(
    club: ClubDto,
    players: List<PlayerDto>,
    attributesByPlayerId: Map<String, List<PlayerAttributeKey>>,
    program: TrainingProgram,
    activeCoach: FixedCoachSpec?,
  ): Result<TrainingSessionQuote> {
    val uid = requireUid()
    val leagueTier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == club.leagueCode }?.qualityTier ?: 0.85
    val quote = TrainingAndValuationEngine.computeTrainingQuote(club, players, attributesByPlayerId, program, activeCoach)
    if (!quote.isValid) {
      return Result.failure(Exception(quote.validationErrorFa ?: "اطلاعات تمرین معتبر نیست."))
    }
    val userRef = db.collection("users").document(uid)
    val clubRef = db.collection("clubs").document(club.id)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val freshClub = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه یافت نشد.")
        val freshCoach = CoachesCatalog.findById(freshClub.activeCoachId) ?: activeCoach
        val freshPlayers = players.map { p ->
          val snap = tx.get(db.collection("players").document(p.id))
          snap.toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: throw IllegalStateException("بازیکن ${p.nameFa} یافت نشد.")
        }
        val freshQuote = TrainingAndValuationEngine.computeTrainingQuote(freshClub, freshPlayers, attributesByPlayerId, program, freshCoach)
        if (!freshQuote.isValid) throw IllegalStateException(freshQuote.validationErrorFa ?: "تمرین مجاز نیست.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < freshQuote.totalCoinCost) {
          throw IllegalStateException("موجودی FC Coin برای هزینه تمرین (${freshQuote.totalCoinCost}) کافی نیست.")
        }

        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, freshQuote.totalCoinCost, isAdmin)
        tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
        addLedgerEntry(
          tx, uid, -freshQuote.totalCoinCost, nextCoins, "training",
          "تمرین ${freshPlayers.size} بازیکن (${program.titleFa})", "coin", "expense",
        )

        freshPlayers.forEachIndexed { idx, fp ->
          val preview = freshQuote.playerPreviews[idx]
          if (!preview.eligible) throw IllegalStateException(preview.blockReasonFa ?: "بازیکن واجد شرایط تمرین نیست.")
          val updated = TrainingAndValuationEngine.applyTrainingSessionToPlayer(fp, preview.expectedAttributeDeltas, program, leagueTier)
          val pRef = db.collection("players").document(fp.id)
          tx.update(
            pRef,
            mapOf(
              "ovr" to updated.ovr,
              "ovrExact" to updated.ovrExact,
              "pace" to updated.pace,
              "shooting" to updated.shooting,
              "passing" to updated.passing,
              "defending" to updated.defending,
              "physical" to updated.physical,
              "dribbling" to updated.dribbling,
              "goalkeeping" to updated.goalkeeping,
              "paceExact" to updated.paceExact,
              "shootingExact" to updated.shootingExact,
              "passingExact" to updated.passingExact,
              "defendingExact" to updated.defendingExact,
              "physicalExact" to updated.physicalExact,
              "dribblingExact" to updated.dribblingExact,
              "goalkeepingExact" to updated.goalkeepingExact,
              "ballControl" to updated.ballControl,
              "stamina" to updated.stamina,
              "tackling" to updated.tackling,
              "positioning" to updated.positioning,
              "reactions" to updated.reactions,
              "diamondPrice" to updated.diamondPrice,
              "salaryTokens" to updated.salaryTokens,
              "popularityScore" to updated.popularityScore,
              "marketValueMin" to updated.marketValueMin,
              "marketValueMax" to updated.marketValueMax.coerceAtMost(500_000L),
              "energy" to updated.energy,
              "trainingGrowthUsed" to updated.trainingGrowthUsed,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          val totalDelta = ((preview.expectedAttributeDeltas.values.sum() * 100.0).roundToInt() / 100.0).coerceAtLeast(0.05)
          val attrSummary = preview.expectedAttributeDeltas.keys.joinToString(",") { it.key }.take(120)
          val perPlayerCost = (freshQuote.totalCoinCost / freshPlayers.size.coerceAtLeast(1))
          val logRef = db.collection("training_logs").document("tr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
          tx.set(
            logRef,
            mapOf(
              "ownerUid" to uid,
              "clubId" to freshClub.id,
              "playerId" to fp.id,
              "playerName" to fp.nameFa,
              "attributeTrained" to attrSummary,
              "delta" to totalDelta,
              "costTokens" to perPlayerCost,
              "programKey" to program.key,
              "coachId" to (freshCoach?.id ?: "none"),
              "clubLevel" to freshClub.trainingClubLevel,
              "jalaliDate" to JalaliCalendar.todayJalaliSlash(),
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        freshQuote
      }.await().let { Result.success(it) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, clubRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun upgradeTrainingClubLevel(club: ClubDto): Result<TrainingClubLevelSpec> {
    val uid = requireUid()
    val nextLevel = club.trainingClubLevel + 1
    if (nextLevel > 5) return Result.failure(Exception("باشگاه تمرینی به حداکثر سطح (سطح ۵) رسیده است."))
    val spec = CoachesCatalog.levelSpec(nextLevel)
    val userRef = db.collection("users").document(uid)
    val clubRef = db.collection("clubs").document(club.id)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < spec.upgradeCostCoin) {
          throw IllegalStateException("موجودی FC Coin برای ارتقا به سطح $nextLevel (${spec.upgradeCostCoin}) کافی نیست.")
        }
        if (!isAdmin && user.diamondBalance < spec.upgradeCostDiamond) {
          throw IllegalStateException("برای ارتقا به سطح $nextLevel به ${spec.upgradeCostDiamond} الماس کمیاب نیاز دارید.")
        }
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, spec.upgradeCostCoin, isAdmin)
        val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterSpend(user.diamondBalance, spec.upgradeCostDiamond.toLong(), isAdmin)
        tx.update(
          userRef,
          mapOf("fcTokenBalance" to nextCoins, "diamondBalance" to nextDiamonds, "updatedAt" to FieldValue.serverTimestamp()),
        )
        tx.update(clubRef, mapOf("trainingClubLevel" to nextLevel, "updatedAt" to FieldValue.serverTimestamp()))
        if (spec.upgradeCostCoin > 0L) {
          addLedgerEntry(tx, uid, -spec.upgradeCostCoin, nextCoins, "training_club", "ارتقای باشگاه تمرینی به ${spec.titleFa}", "coin", "expense")
        }
        if (spec.upgradeCostDiamond > 0) {
          addLedgerEntry(tx, uid, -spec.upgradeCostDiamond.toLong(), nextDiamonds, "training_club", "ارتقای ویژه باشگاه تمرینی به سطح ۵", "diamond", "expense")
        }
      }.await()
      Result.success(spec)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, clubRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun paySeasonalSalaries(club: ClubDto, squad: List<PlayerDto>): Result<Long> {
    val uid = requireUid()
    val totalPayroll = squad.sumOf { it.salaryTokens.coerceAtLeast(90L) }
    val userRef = db.collection("users").document(uid)
    val clubRef = db.collection("clubs").document(club.id)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < totalPayroll) throw IllegalStateException("موجودی FC Coin برای پرداخت حقوق ($totalPayroll) کافی نیست.")
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, totalPayroll, isAdmin)
        tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(clubRef, mapOf("seasonSalariesPaidAtMs" to System.currentTimeMillis(), "updatedAt" to FieldValue.serverTimestamp()))
        addLedgerEntry(tx, uid, -totalPayroll, nextCoins, "salary", "پرداخت دستمزد ${squad.size} بازیکن باشگاه", "coin", "expense")
      }.await()
      Result.success(totalPayroll)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, clubRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
