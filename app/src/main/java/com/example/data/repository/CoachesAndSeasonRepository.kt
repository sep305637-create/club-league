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

class CoachesAndSeasonRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  private fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")

  suspend fun buyFixedCoach(club: ClubDto, spec: FixedCoachSpec, activateNow: Boolean = true): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val clubRef = db.collection("clubs").document(club.id)
    val coachDocId = "fc_${uid.take(12)}_${spec.id}"
    val coachRef = db.collection("coaches").document(coachDocId)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val freshClub = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه یافت نشد.")
        val currentOwned = freshClub.ownedCoachIds.orEmpty()
        if (spec.id in currentOwned) throw IllegalStateException("این مربی هم‌اکنون در کادر فنی شما حضور دارد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && spec.priceCoin > 0L && user.fcTokenBalance < spec.priceCoin) {
          throw IllegalStateException("موجودی FC Coin برای جذب ${spec.nameFa} کافی نیست.")
        }
        if (!isAdmin && spec.priceDiamond > 0 && user.diamondBalance < spec.priceDiamond) {
          throw IllegalStateException("موجودی الماس برای جذب ${spec.nameFa} کافی نیست.")
        }
        val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, spec.priceCoin, isAdmin)
        val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterSpend(user.diamondBalance, spec.priceDiamond.toLong(), isAdmin)
        tx.update(
          userRef,
          mapOf("fcTokenBalance" to nextCoins, "diamondBalance" to nextDiamonds, "updatedAt" to FieldValue.serverTimestamp()),
        )
        val updatedOwned = (currentOwned + spec.id).distinct()
        val clubUpdates = mutableMapOf<String, Any>(
          "ownedCoachIds" to updatedOwned,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (activateNow || freshClub.activeCoachId.isNullOrBlank()) {
          clubUpdates["activeCoachId"] = spec.id
        }
        tx.update(clubRef, clubUpdates)
        tx.set(
          coachRef,
          mapOf(
            "ownerUid" to uid,
            "clubId" to freshClub.id,
            "catalogCoachId" to spec.id,
            "nameFa" to spec.nameFa,
            "nationalityType" to spec.nationalityType,
            "qualityTier" to spec.qualityTier,
            "ovr" to spec.ovr,
            "specialty" to spec.specialty.key,
            "priceCoin" to spec.priceCoin,
            "priceDiamond" to spec.priceDiamond,
            "assistant" to false,
            "active" to activateNow,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (spec.priceCoin > 0L) {
          economyRepo.addLedgerEntry(tx, uid, -spec.priceCoin, nextCoins, "coach", "جذب مربی ${spec.nameFa} (اورال ${spec.ovr})", "coin", "expense")
        }
        if (spec.priceDiamond > 0) {
          economyRepo.addLedgerEntry(tx, uid, -spec.priceDiamond.toLong(), nextDiamonds, "coach", "جذب مربی ویژه ${spec.nameFa} با الماس", "diamond", "expense")
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, coachRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun activateOwnedCoach(club: ClubDto, catalogCoachId: String): Result<Unit> {
    val path = "clubs/${club.id}"
    return try {
      requireUid()
      if (catalogCoachId !in club.ownedCoachIds.orEmpty()) {
        return Result.failure(Exception("ابتدا باید این مربی را جذب کنید."))
      }
      db.collection("clubs").document(club.id).update(
        mapOf("activeCoachId" to catalogCoachId, "updatedAt" to FieldValue.serverTimestamp())
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun dismissOwnedCoach(club: ClubDto, catalogCoachId: String): Result<Unit> {
    val uid = requireUid()
    val clubRef = db.collection("clubs").document(club.id)
    val coachDocRef = db.collection("coaches").document("fc_${uid.take(12)}_${catalogCoachId}")
    return try {
      db.runTransaction { tx ->
        val fresh = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه یافت نشد.")
        val remaining = fresh.ownedCoachIds.orEmpty().filterNot { it == catalogCoachId }
        val nextActive = if (fresh.activeCoachId == catalogCoachId) remaining.firstOrNull().orEmpty() else fresh.activeCoachId.orEmpty()
        tx.update(clubRef, mapOf("ownedCoachIds" to remaining, "activeCoachId" to nextActive, "updatedAt" to FieldValue.serverTimestamp()))
        tx.delete(coachDocRef)
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, coachDocRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun advanceEndOfSeasonAging(club: ClubDto, squad: List<PlayerDto>): Result<Int> {
    val path = "players"
    val leagueTier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == club.leagueCode }?.qualityTier ?: 0.85
    return try {
      requireUid()
      val batch = db.batch()
      for (p in squad) {
        val aged = TrainingAndValuationEngine.applySeasonalProgression(p, leagueTier)
        batch.update(
          db.collection("players").document(p.id),
          mapOf(
            "age" to aged.age,
            "ovr" to aged.ovr,
            "ovrExact" to aged.ovrExact,
            "pace" to aged.pace,
            "shooting" to aged.shooting,
            "passing" to aged.passing,
            "defending" to aged.defending,
            "physical" to aged.physical,
            "dribbling" to aged.dribbling,
            "goalkeeping" to aged.goalkeeping,
            "paceExact" to aged.paceExact,
            "shootingExact" to aged.shootingExact,
            "passingExact" to aged.passingExact,
            "defendingExact" to aged.defendingExact,
            "physicalExact" to aged.physicalExact,
            "dribblingExact" to aged.dribblingExact,
            "goalkeepingExact" to aged.goalkeepingExact,
            "ballControl" to aged.ballControl,
            "stamina" to aged.stamina,
            "tackling" to aged.tackling,
            "positioning" to aged.positioning,
            "reactions" to aged.reactions,
            "diamondPrice" to aged.diamondPrice,
            "salaryTokens" to aged.salaryTokens,
            "popularityScore" to aged.popularityScore,
            "marketValueMin" to aged.marketValueMin,
            "marketValueMax" to aged.marketValueMax.coerceAtMost(500_000L),
            "retired" to aged.retired,
            "seasonProgressApplied" to aged.seasonProgressApplied,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(squad.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
