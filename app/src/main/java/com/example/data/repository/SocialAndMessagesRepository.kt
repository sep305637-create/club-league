package com.example.data.repository

import com.example.data.model.*
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.toFriendlyPersianFirestoreMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialAndMessagesRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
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

  fun observeNews(): Flow<List<NewsItemDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return safeSnapshots("news", uid) {
      db.collection("news").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(NewsItemDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.publishedAtMs }
      }
    }
  }

  fun observeCoachingOffers(uid: String): Flow<List<CoachingOfferDto>> =
    safeSnapshots("coaching_offers", uid) {
      db.collection("coaching_offers").whereArrayContains("participantUids", uid).snapshots().map { qs ->
        qs.toObjects(CoachingOfferDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  fun observeFriendlyRequests(uid: String): Flow<List<FriendlyRequestDto>> =
    safeSnapshots("friendly_requests", uid) {
      db.collection("friendly_requests").whereArrayContains("participantUids", uid).snapshots().map { qs ->
        qs.toObjects(FriendlyRequestDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  suspend fun sendFriendlyRequest(fromClub: ClubDto, toClub: ClubDto, fromOwnerName: String, offeredFee: Long): Result<Unit> {
    val uid = requireUid()
    if (fromClub.id == toClub.id) return Result.failure(Exception("امکان ارسال درخواست دوستانه به باشگاه خودتان وجود ندارد."))
    if (toClub.ownerUid.isBlank()) return Result.failure(Exception("این باشگاه هنوز مربی انسانی ندارد."))
    val isAdmin = AdminAccessPolicy.isGameAdminEmail(auth.currentUser?.email)
    val userRef = db.collection("users").document(uid)
    val reqRef = db.collection("friendly_requests").document("freq_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
    return try {
      val cleanFee = offeredFee.coerceIn(0L, 50000L)
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        if (!isAdmin && cleanFee > 0L && user.fcTokenBalance < cleanFee) {
          throw IllegalStateException("موجودی FC Coin کافی نیست.")
        }
        if (cleanFee > 0L) {
          val nextC = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, cleanFee, isAdmin)
          tx.update(userRef, mapOf("fcTokenBalance" to nextC, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, -cleanFee, nextC, "friendly", "پیشنهاد دوستانه به ${toClub.nameFa}", "coin", "expense")
        }
        tx.set(
          reqRef,
          mapOf(
            "participantUids" to listOf(uid, toClub.ownerUid),
            "fromClubId" to fromClub.id, "fromClubName" to fromClub.nameFa, "fromOwnerUid" to uid,
            "fromOwnerName" to fromOwnerName.trim().take(60), "toClubId" to toClub.id, "toClubName" to toClub.nameFa,
            "toOwnerUid" to toClub.ownerUid, "toOwnerName" to toClub.ownerName.ifBlank { toClub.nameFa }.take(60),
            "offeredFee" to cleanFee, "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, reqRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun respondToFriendlyRequest(req: FriendlyRequestDto, accept: Boolean): Result<Unit> {
    val uid = requireUid()
    val reqRef = db.collection("friendly_requests").document(req.id)
    val matchId = "fr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    val matchRef = db.collection("matches").document(matchId)
    return try {
      db.runTransaction { tx ->
        val fresh = tx.get(reqRef).toObject(FriendlyRequestDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("درخواست یافت نشد.")
        if (fresh.status != "pending") throw IllegalStateException("به این درخواست قبلاً پاسخ داده شده است.")
        if (!accept) {
          tx.update(reqRef, mapOf("status" to "rejected", "updatedAt" to FieldValue.serverTimestamp()))
          return@runTransaction
        }
        tx.update(reqRef, mapOf("status" to "accepted", "matchId" to matchId, "updatedAt" to FieldValue.serverTimestamp()))
        val schedule = GameDomainLogic.computeFriendlySchedule(
          homeClubId = fresh.fromClubId,
          awayClubId = fresh.toClubId,
          homeClubName = fresh.fromClubName,
          awayClubName = fresh.toClubName,
        )
        tx.set(
          matchRef,
          mapOf(
            "realm" to REALM_FCM_GLOBAL, "seasonNumber" to 1, "matchType" to "friendly", "roundNumber" to 1,
            "homeClubId" to fresh.fromClubId, "awayClubId" to fresh.toClubId,
            "homeClubName" to fresh.fromClubName, "awayClubName" to fresh.toClubName,
            "homeOwnerUid" to fresh.fromOwnerUid, "awayOwnerUid" to uid,
            "scheduledAtMs" to schedule.scheduledAtMs, "kickoffJalali" to schedule.kickoffJalali,
            "kickoffIrst" to schedule.kickoffIrst, "status" to "scheduled",
            "homeFormation" to "4-3-3", "homeTactic" to "possession", "homeStrategy" to "balanced",
            "awayFormation" to "4-3-3", "awayTactic" to "possession", "awayStrategy" to "balanced",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun likeNews(news: NewsItemDto): Result<Unit> =
    try {
      requireUid()
      db.collection("news").document(news.id)
        .update(mapOf("likesCount" to (news.likesCount + 1), "updatedAt" to FieldValue.serverTimestamp())).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "news/${news.id}")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }

  suspend fun submitAbuseReport(reportedUid: String, reason: String): Result<Unit> {
    val uid = requireUid()
    val clean = reason.trim()
    if (clean.length < 4) return Result.failure(Exception("علت گزارش باید حداقل ۴ کاراکتر باشد."))
    return try {
      db.collection("abuse_reports").document("rep_${System.currentTimeMillis()}").set(
        mapOf("reporterUid" to uid, "reportedUid" to reportedUid, "reason" to clean.take(400), "status" to "pending", "createdAt" to FieldValue.serverTimestamp())
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "abuse_reports")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun sendCoachingOffer(club: ClubDto, targetUserId: String): Result<Unit> {
    val uid = requireUid()
    return try {
      db.collection("coaching_offers").document("co_${System.currentTimeMillis()}").set(
        mapOf(
          "participantUids" to listOf(uid, targetUserId), "clubId" to club.id, "clubNameFa" to club.nameFa,
          "fromOwnerUid" to uid, "targetUserId" to targetUserId, "status" to "pending",
          "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "coaching_offers")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
