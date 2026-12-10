package com.example.data.repository

import com.example.data.model.*
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.toFriendlyPersianFirestoreMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class ClubMaintenanceRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  private fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")

  suspend fun giveEnergyDrink(playerId: String, cost: Long): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val playerRef = db.collection("players").document(playerId)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val player = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("بازیکن یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < cost) throw IllegalStateException("موجودی FC Coin برای نوشیدنی انرژی کافی نیست.")
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, cost, isAdmin)
        val nextEnergy = (player.energy + 30).coerceAtMost(100)
        tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(playerRef, mapOf("energy" to nextEnergy, "updatedAt" to FieldValue.serverTimestamp()))
        economyRepo.addLedgerEntry(tx, uid, -cost, nextCoins, "energy", "نوشیدنی انرژی برای ${player.nameFa}", "coin", "expense")
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun giveEnergyDrinkTier(playerId: String, tier: Int): Result<EnergyDrinkOptionSpec> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val playerRef = db.collection("players").document(playerId)
    return try {
      val appliedSpec = db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val player = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("بازیکن یافت نشد.")
        if (player.energy >= 100) {
          throw IllegalStateException("انرژی این بازیکن در حال حاضر ۱۰۰٪ و کامل است.")
        }
        val spec = EnergyDrinkEngine.optionForTier(player.energy, tier)
          ?: throw IllegalStateException("گزینه انرژی‌زای انتخاب‌شده برای این سطح انرژی مجاز نیست.")

        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (spec.isDiamondCurrency) {
          if (!isAdmin && user.diamondBalance < spec.diamondCost) {
            throw IllegalStateException("موجودی الماس کافی نیست (${spec.diamondCost} الماس لازم است).")
          }
          val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterSpend(user.diamondBalance, spec.diamondCost, isAdmin)
          tx.update(userRef, mapOf("diamondBalance" to nextDiamonds, "updatedAt" to FieldValue.serverTimestamp()))
          tx.update(playerRef, mapOf("energy" to spec.expectedEnergyAfter, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(
            tx = tx,
            uid = uid,
            delta = -spec.diamondCost,
            balanceAfter = nextDiamonds,
            category = "energy",
            descriptionFa = "انرژی‌زا (${spec.gainLabelFa}) برای ${player.nameFa}",
            currencyType = "diamond",
            entryType = "expense",
          )
        } else {
          if (!isAdmin && user.fcTokenBalance < spec.coinCost) {
            throw IllegalStateException("موجودی FC Coin کافی نیست (${spec.coinCost} FC Coin لازم است).")
          }
          val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, spec.coinCost, isAdmin)
          tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
          tx.update(playerRef, mapOf("energy" to spec.expectedEnergyAfter, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(
            tx = tx,
            uid = uid,
            delta = -spec.coinCost,
            balanceAfter = nextCoins,
            category = "energy",
            descriptionFa = "انرژی‌زا (${spec.gainLabelFa}) برای ${player.nameFa}",
            currencyType = "coin",
            entryType = "expense",
          )
        }
        spec
      }.await()
      Result.success(appliedSpec)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun renewContract(playerId: String, years: Int, cost: Long): Result<Unit> {
    val uid = requireUid()
    val safeYears = years.coerceIn(1, 5)
    val userRef = db.collection("users").document(uid)
    val playerRef = db.collection("players").document(playerId)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val player = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("بازیکن یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < cost) throw IllegalStateException("موجودی FC Coin برای تمدید قرارداد کافی نیست.")
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, cost, isAdmin)
        val expiresAt = System.currentTimeMillis() + safeYears * 13L * 86_400_000L
        tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(
          playerRef,
          mapOf(
            "contractYears" to safeYears,
            "contractExpiresAtMs" to expiresAt,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        economyRepo.addLedgerEntry(tx, uid, -cost, nextCoins, "contract", "تمدید $safeYears ساله قرارداد ${player.nameFa}", "coin", "expense")
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun releasePlayerFree(playerId: String): Result<Unit> {
    val path = "players/$playerId"
    return try {
      requireUid()
      db.collection("players").document(playerId).update(
        mapOf(
          "clubId" to "",
          "clubNameFa" to "بازیکن آزاد",
          "leagueCode" to "",
          "shirtNumber" to JerseyNumberEngine.UNASSIGNED_JERSEY_NUMBER,
          "freeAgent" to true,
          "onTransferList" to false,
          "listedPrice" to 0L,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updatePlayerShirtNumber(
    clubId: String,
    playerId: String,
    desiredNumber: Int,
  ): Result<JerseySwapPlan> {
    if (desiredNumber !in JerseyNumberEngine.MIN_JERSEY_NUMBER..JerseyNumberEngine.MAX_JERSEY_NUMBER) {
      return Result.failure(IllegalArgumentException("شماره پیراهن باید بین ۱ تا ۹۹ باشد."))
    }
    val clubRef = db.collection("clubs").document(clubId)
    val targetRef = db.collection("players").document(playerId)
    return try {
      val uid = requireUid()
      val squadRefs = db.collection("players")
        .whereEqualTo("realm", REALM_FCM_GLOBAL)
        .whereEqualTo("clubId", clubId)
        .get()
        .await()
        .documents
        .map { it.reference }
      val allRefs = (squadRefs + targetRef).distinctBy { it.path }

      val plan = db.runTransaction { tx ->
        val club = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه یافت نشد.")
        if (club.ownerUid != uid) {
          throw IllegalStateException("فقط مربی مالک باشگاه مجاز به تغییر شماره بازیکنان تیم خود است.")
        }
        val freshSquad = allRefs.mapNotNull { ref ->
          tx.get(ref).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val targetFresh = freshSquad.find { it.id == playerId }
          ?: throw IllegalStateException("بازیکن در این باشگاه یافت نشد.")
        if (targetFresh.clubId != clubId || targetFresh.freeAgent) {
          throw IllegalStateException("فقط امکان ویرایش شماره بازیکنان فعلی باشگاه شما وجود دارد.")
        }
        val computed = JerseyNumberEngine.computeAtomicUpdatePlan(targetFresh, desiredNumber, freshSquad).getOrThrow()

        tx.update(
          targetRef,
          mapOf("shirtNumber" to computed.targetNewNumber, "updatedAt" to FieldValue.serverTimestamp()),
        )
        if (computed.displacedPlayerId != null && computed.displacedNewNumber != null) {
          tx.update(
            db.collection("players").document(computed.displacedPlayerId),
            mapOf("shirtNumber" to computed.displacedNewNumber, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        computed.additionalRepairs.forEach { (extraId, freeNum) ->
          tx.update(
            db.collection("players").document(extraId),
            mapOf("shirtNumber" to freeNum, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        computed
      }.await()
      Result.success(plan)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, targetRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun renameAndUpgradeStadium(
    club: ClubDto,
    newName: String?,
    upgradeType: String?,
    cost: Long,
  ): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val clubRef = db.collection("clubs").document(club.id)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val freshClub = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه یافت نشد.")
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (!newName.isNullOrBlank()) {
          updates["stadiumName"] = newName.trim().take(70)
        }
        var desc = "تغییر نام ورزشگاه"
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!upgradeType.isNullOrBlank() && cost > 0L) {
          if (!isAdmin && user.fcTokenBalance < cost) throw IllegalStateException("موجودی FC Coin کافی نیست.")
          val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, cost, isAdmin)
          tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
          when (upgradeType) {
            "stadium" -> {
              val nextLv = (freshClub.stadiumLevel + 1).coerceAtMost(10)
              updates["stadiumLevel"] = nextLv
              updates["stadiumCapacity"] = freshClub.stadiumCapacity + 5000
              updates["fansCount"] = freshClub.fansCount + 2500
              updates["fansMood"] = (freshClub.fansMood + 5).coerceAtMost(100)
              desc = "ارتقای ورزشگاه به سطح $nextLv"
            }
            "facility" -> {
              val nextLv = (freshClub.facilityLevel + 1).coerceAtMost(10)
              updates["facilityLevel"] = nextLv
              desc = "ارتقای امکانات باشگاه به سطح $nextLv"
            }
            "academy" -> {
              val nextLv = (freshClub.academyLevel + 1).coerceAtMost(10)
              updates["academyLevel"] = nextLv
              desc = "ارتقای آکادمی جوانان به سطح $nextLv"
            }
          }
          economyRepo.addLedgerEntry(tx, uid, -cost, nextCoins, "stadium", desc, "coin", "expense")
        }
        tx.update(clubRef, updates)
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, clubRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
