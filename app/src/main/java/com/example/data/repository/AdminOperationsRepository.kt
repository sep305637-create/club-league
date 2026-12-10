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

data class CustomFreeAgentSpec(
  val nameFa: String,
  val nameOriginal: String,
  val nationalityFa: String,
  val age: Int,
  val primaryPosition: String,
  val detailedPosition: String,
  val preferredFootFa: String,
  val ovr: Int,
  val pace: Int,
  val shooting: Int,
  val passing: Int,
  val defending: Int,
  val physical: Int,
  val dribbling: Int,
  val goalkeeping: Int,
  val ballControl: Int,
  val stamina: Int,
  val tackling: Int,
  val positioning: Int,
  val reactions: Int,
  val coinPrice: Long,
  val diamondPrice: Int,
)

class AdminOperationsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  private fun requireAdminUid(): String {
    val user = auth.currentUser ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")
    if (!AdminAccessPolicy.isGameAdminEmail(user.email)) {
      throw IllegalStateException("این عملیات مجاز نیست.")
    }
    return user.uid
  }

  suspend fun publishAnnouncement(
    titleFa: String,
    body: String,
    importance: String = "important",
  ): Result<Unit> {
    val cleanTitle = titleFa.trim()
    val cleanBody = body.trim()
    if (cleanTitle.length < 2 || cleanBody.length < 2) {
      return Result.failure(Exception("عنوان و متن اطلاعیه باید حداقل ۲ کاراکتر باشد."))
    }
    return try {
      val uid = requireAdminUid()
      val newsId = "nw_ann_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}"
      val safeImp = if (importance == "normal") "normal" else "important"
      db.collection("news").document(newsId).set(
        mapOf(
          "realm" to REALM_FCM_GLOBAL,
          "newsType" to "announcement",
          "importance" to safeImp,
          "eventKey" to newsId,
          "titleFa" to cleanTitle.take(200),
          "body" to cleanBody.take(2500),
          "sourceName" to AdminAccessPolicy.OFFICIAL_ANNOUNCEMENT_SOURCE,
          "publishedJalali" to JalaliCalendar.todayJalaliSlash(),
          "publishedAtMs" to System.currentTimeMillis(),
          "likesCount" to 0,
          "authorUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "news")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun deleteNewsItem(newsId: String): Result<Unit> =
    try {
      requireAdminUid()
      db.collection("news").document(newsId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "news/$newsId")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }

  suspend fun createCustomFreeAgent(spec: CustomFreeAgentSpec): Result<Unit> {
    val cleanFa = spec.nameFa.trim()
    val cleanOrig = spec.nameOriginal.trim().ifBlank { cleanFa }
    val cleanNat = spec.nationalityFa.trim().ifBlank { "بین‌المللی" }
    if (cleanFa.length < 2) return Result.failure(Exception("نام بازیکن باید حداقل ۲ کاراکتر باشد."))
    val safeAge = spec.age.coerceIn(17, 45)
    val safeOvr = spec.ovr.coerceIn(40, 99)
    val safePos = if (spec.primaryPosition in listOf("GK", "DF", "MF", "FW")) spec.primaryPosition else "MF"
    val safeFoot = if (spec.preferredFootFa in listOf("راست", "چپ", "هر دو")) spec.preferredFootFa else "راست"
    val minPrice = spec.coinPrice.coerceIn(500L, 450_000L)
    val maxPrice = (minPrice * 145L / 100L).coerceIn(minPrice, 500_000L)
    val safeDia = spec.diamondPrice.coerceIn(0, 500)
    val playerId = "fa_adm_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}"

    return try {
      requireAdminUid()
      db.collection("players").document(playerId).set(
        mapOf(
          "realm" to REALM_FCM_GLOBAL,
          "clubId" to "",
          "clubNameFa" to "بازیکن آزاد",
          "leagueCode" to "free_agent",
          "nameFa" to cleanFa.take(100),
          "nameOriginal" to cleanOrig.take(100),
          "age" to safeAge,
          "nationalityFa" to cleanNat.take(60),
          "primaryPosition" to safePos,
          "detailedPosition" to spec.detailedPosition.ifBlank { safePos }.take(12),
          "preferredFootFa" to safeFoot,
          "shirtNumber" to JerseyNumberEngine.UNASSIGNED_JERSEY_NUMBER,
          "ovr" to safeOvr,
          "ovrExact" to safeOvr.toDouble(),
          "pace" to spec.pace.coerceIn(1, 99),
          "shooting" to spec.shooting.coerceIn(1, 99),
          "passing" to spec.passing.coerceIn(1, 99),
          "defending" to spec.defending.coerceIn(1, 99),
          "physical" to spec.physical.coerceIn(1, 99),
          "dribbling" to spec.dribbling.coerceIn(1, 99),
          "goalkeeping" to spec.goalkeeping.coerceIn(1, 99),
          "paceExact" to spec.pace.coerceIn(1, 99).toDouble(),
          "shootingExact" to spec.shooting.coerceIn(1, 99).toDouble(),
          "passingExact" to spec.passing.coerceIn(1, 99).toDouble(),
          "defendingExact" to spec.defending.coerceIn(1, 99).toDouble(),
          "physicalExact" to spec.physical.coerceIn(1, 99).toDouble(),
          "dribblingExact" to spec.dribbling.coerceIn(1, 99).toDouble(),
          "goalkeepingExact" to spec.goalkeeping.coerceIn(1, 99).toDouble(),
          "ballControl" to spec.ballControl.coerceIn(1, 99).toDouble(),
          "stamina" to spec.stamina.coerceIn(1, 99).toDouble(),
          "tackling" to spec.tackling.coerceIn(1, 99).toDouble(),
          "positioning" to spec.positioning.coerceIn(1, 99).toDouble(),
          "reactions" to spec.reactions.coerceIn(1, 99).toDouble(),
          "talentRating" to safeOvr,
          "potentialOvr" to (safeOvr + 2).coerceAtMost(99),
          "diamondPrice" to safeDia,
          "salaryTokens" to (safeOvr * 4L).coerceAtLeast(100L),
          "seasonProgressApplied" to 0,
          "popularityScore" to safeOvr,
          "verificationStatus" to "verified",
          "injuryStatus" to "healthy",
          "injuryMatchesRemaining" to 0,
          "energy" to 100,
          "trainingGrowthUsed" to 0,
          "trainingGrowthCap" to 5,
          "contractYears" to 0,
          "contractExpiresAtMs" to 0L,
          "freeAgent" to true,
          "createdByAdmin" to true,
          "retired" to false,
          "onTransferList" to false,
          "marketValueMin" to minPrice,
          "marketValueMax" to maxPrice,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "players/$playerId")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun deleteFreeAgent(player: PlayerDto): Result<Unit> {
    if (!player.freeAgent || player.clubId.isNotBlank()) {
      return Result.failure(Exception("فقط بازیکنان آزاد قابل حذف مستقیم از لیست آزاد هستند."))
    }
    return try {
      requireAdminUid()
      db.collection("players").document(player.id).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "players/${player.id}")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun giftOrAdjustCurrencyToUsers(
    recipientUids: List<String>,
    coinDelta: Long,
    diamondDelta: Long,
    noteFa: String = "",
  ): Result<Int> {
    val cleanUids = recipientUids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    if (cleanUids.isEmpty()) return Result.failure(Exception("حداقل یک کاربر باید انتخاب شود."))
    if (coinDelta == 0L && diamondDelta == 0L) {
      return Result.failure(Exception("مقدار سکه یا الماس نباید صفر باشد."))
    }
    return try {
      requireAdminUid()
      var updatedCount = 0
      for (targetUid in cleanUids) {
        val userRef = db.collection("users").document(targetUid)
        db.runTransaction { tx ->
          val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return@runTransaction
          val isTargetAdmin = AdminAccessPolicy.isGameAdmin(user)
          val nextCoins = if (isTargetAdmin) {
            maxOf(user.fcTokenBalance + coinDelta, AdminAccessPolicy.ADMIN_INFINITE_COINS)
          } else {
            (user.fcTokenBalance + coinDelta).coerceAtLeast(0L)
          }
          val nextDiamonds = if (isTargetAdmin) {
            maxOf(user.diamondBalance + diamondDelta, AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS)
          } else {
            (user.diamondBalance + diamondDelta).coerceAtLeast(0L)
          }
          tx.update(
            userRef,
            mapOf(
              "fcTokenBalance" to nextCoins,
              "diamondBalance" to nextDiamonds,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          val customNote = noteFa.trim().take(120)
          if (coinDelta != 0L) {
            val desc = customNote.ifBlank {
              if (coinDelta > 0) "هدیه رسمی کلاب لیگ (${coinDelta} سکه)" else "اصلاح موجودی سکه (${coinDelta})"
            }
            economyRepo.addLedgerEntry(
              tx = tx,
              uid = targetUid,
              delta = coinDelta,
              balanceAfter = nextCoins,
              category = "admin_gift",
              descriptionFa = desc,
              currencyType = "coin",
              entryType = if (coinDelta >= 0L) "income" else "expense",
            )
          }
          if (diamondDelta != 0L) {
            val desc = customNote.ifBlank {
              if (diamondDelta > 0) "هدیه رسمی کلاب لیگ (${diamondDelta} الماس)" else "اصلاح موجودی الماس (${diamondDelta})"
            }
            economyRepo.addLedgerEntry(
              tx = tx,
              uid = targetUid,
              delta = diamondDelta,
              balanceAfter = nextDiamonds,
              category = "admin_gift",
              descriptionFa = desc,
              currencyType = "diamond",
              entryType = if (diamondDelta >= 0L) "income" else "expense",
            )
          }
        }.await()
        updatedCount++
      }
      Result.success(updatedCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun setUserBanStatus(
    targetUid: String,
    banned: Boolean,
    reasonFa: String? = null,
  ): Result<Unit> {
    if (targetUid.isBlank()) return Result.failure(Exception("شناسه کاربر معتبر نیست."))
    return try {
      val adminUid = requireAdminUid()
      if (targetUid == adminUid && banned) {
        return Result.failure(Exception("امکان مسدود کردن حساب مدیریت وجود ندارد."))
      }
      val userRef = db.collection("users").document(targetUid)
      val coachPubRef = db.collection("coaches_public").document(targetUid)
      val cleanReason = reasonFa?.trim()?.take(200)?.takeIf { it.isNotBlank() }
      db.runTransaction { tx ->
        val userSnap = tx.get(userRef)
        if (!userSnap.exists()) throw IllegalStateException("کاربر یافت نشد.")
        val targetEmail = userSnap.getString("privateEmail")
        if (AdminAccessPolicy.isGameAdminEmail(targetEmail) && banned) {
          throw IllegalStateException("امکان مسدود کردن این حساب وجود ندارد.")
        }
        val coachSnap = tx.get(coachPubRef)
        val userUpdates = mutableMapOf<String, Any>(
          "banned" to banned,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (banned) {
          userUpdates["bannedReason"] = cleanReason ?: "حساب کاربری به دلیل نقض قوانین کلاب لیگ مسدود شده است."
        } else {
          userUpdates["bannedReason"] = FieldValue.delete()
        }
        tx.update(userRef, userUpdates)
        if (coachSnap.exists()) {
          tx.update(
            coachPubRef,
            mapOf("banned" to banned, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updateAppMaintenanceStatus(
    enabled: Boolean,
    minRequiredVersionCode: Int,
    messageFa: String,
    updateUrl: String,
  ): Result<Unit> =
    try {
      val adminUid = requireAdminUid()
      val safeVersion = minRequiredVersionCode.coerceAtLeast(1)
      val cleanMsg = messageFa.trim().ifBlank {
        "بازی به دلیل بروزرسانی جدید به صورت موقت غیرفعال شده است. لطفاً آخرین نسخه را از مایکت دریافت کنید."
      }.take(450)
      val cleanUrl = updateUrl.trim().ifBlank { "https://myket.ir/app/ir.aliibnabitalib.schoolapp" }.take(280)
      db.collection("app_status").document("maintenance").set(
        mapOf(
          "maintenanceEnabled" to enabled,
          "minRequiredVersionCode" to safeVersion,
          "messageFa" to cleanMsg,
          "updateUrl" to cleanUrl,
          "updatedByUid" to adminUid,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "app_status/maintenance")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
}
