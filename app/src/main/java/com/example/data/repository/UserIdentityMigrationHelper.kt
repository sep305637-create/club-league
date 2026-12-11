package com.example.data.repository

import com.example.data.model.*
import com.example.util.AvatarCodec
import com.example.util.JalaliCalendar
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal class PhoneAccountCreationBlockedException : IllegalStateException()

internal class UserIdentityMigrationHelper(
  private val db: FirebaseFirestore,
) {
  private suspend fun pickAvailablePublicId(uid: String, current: String?, startAttempt: Int = 0): String {
    if (PersianIdentityValidator.isValidPermanentPublicId(current)) return current!!
    for (attempt in startAttempt..12) {
      val cand = PersianIdentityValidator.generateCandidatePublicId(uid, attempt)
      val snap = db.collection("public_ids").document(cand).get().await()
      if (!snap.exists() || snap.getString("uid") == uid) return cand
    }
    return PersianIdentityValidator.generateCandidatePublicId("${uid}_${System.nanoTime()}", 99)
  }

  private suspend fun pickAvailableTempPersianName(uid: String, startAttempt: Int = 0): UsernameValidationResult {
    for (attempt in startAttempt..15) {
      val candidate = PersianIdentityValidator.generateUniqueTempPersianName(uid, attempt)
      val v = PersianIdentityValidator.validatePersianUsername(candidate)
      if (v.isValid) {
        val snap = db.collection("usernames").document(v.reservationDocId).get().await()
        if (!snap.exists() || snap.getString("uid") == uid) return v
      }
    }
    val fallback = PersianIdentityValidator.generateUniqueTempPersianName(uid, (System.currentTimeMillis() % 1000).toInt())
    return PersianIdentityValidator.validatePersianUsername(fallback)
  }

  suspend fun signInOrMigrateUser(
    uid: String,
    preferredName: String?,
    authEmail: String?,
    fallbackAuthName: String?,
    deviceId: String,
    deviceLabel: String,
    forceTakeover: Boolean,
    canCreateNewAccount: suspend () -> Boolean = { true },
  ): Pair<DeviceSessionResult, Boolean> {
    val userRef = db.collection("users").document(uid)
    val coachPubRef = db.collection("coaches_public").document(uid)
    val preSnap = withTimeoutOrNull(3500L) { userRef.get().await() }
      ?: runCatching { userRef.get(Source.CACHE).await() }.getOrNull()?.takeIf { it.exists() }
      ?: userRef.get().await()

    val isLegacyPreGame = preSnap.exists() && (
      !preSnap.contains("fcTokenBalance") ||
        !preSnap.contains("activeDeviceId") ||
        !preSnap.contains("careerMatches") ||
        preSnap.contains("fullName") ||
        preSnap.contains("studentCode")
      )

    val isCreatingNewProfile = !preSnap.exists() || isLegacyPreGame
    if (isCreatingNewProfile && !canCreateNewAccount()) {
      throw PhoneAccountCreationBlockedException()
    }

    val existingDto = if (!isCreatingNewProfile) {
      preSnap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: throw IllegalStateException("پروفایل کاربری یافت نشد.")
    } else null

    val isAdmin = AdminAccessPolicy.isGameAdminEmail(authEmail)
    if (existingDto != null) {
      if (existingDto.banned && !isAdmin) {
        return DeviceSessionResult.Banned(existingDto) to false
      }
      if (existingDto.temporarilyDisabled && !forceTakeover) {
        return DeviceSessionResult.Disabled(existingDto) to false
      }
      if (existingDto.activeDeviceId.isNotBlank() && existingDto.activeDeviceId != deviceId && !forceTakeover) {
        return DeviceSessionResult.Conflict(existingDto.activeDeviceLabel ?: "دستگاه دیگر", existingDto) to false
      }
    }

    var publicId = existingDto?.publicId?.takeIf { PersianIdentityValidator.isValidPermanentPublicId(it) }
      ?: PersianIdentityValidator.generateCandidatePublicId(uid, 0)

    val cleanPreferred = preferredName?.trim()?.takeIf { it.isNotBlank() }
    var resolvedUsername: UsernameValidationResult
    var needsPersianFlag: Boolean
    val userSelectedCustomName: Boolean

    if (cleanPreferred != null && (existingDto == null || cleanPreferred != existingDto.displayName)) {
      val v = PersianIdentityValidator.validatePersianUsername(cleanPreferred)
      if (!v.isValid) throw IllegalStateException(v.errorMessageFa ?: "نام کاربری معتبر نیست.")
      resolvedUsername = v
      needsPersianFlag = false
      userSelectedCustomName = true
    } else if (existingDto != null) {
      val curV = PersianIdentityValidator.validatePersianUsername(existingDto.displayName)
      if (curV.isValid) {
        resolvedUsername = curV
        needsPersianFlag = existingDto.needsPersianName
        userSelectedCustomName = false
      } else {
        resolvedUsername = PersianIdentityValidator.validatePersianUsername(
          PersianIdentityValidator.generateUniqueTempPersianName(uid, 0),
        )
        needsPersianFlag = true
        userSelectedCustomName = false
      }
    } else {
      val candidateRaw = preSnap.getString("fullName")?.trim()?.takeIf { it.isNotBlank() }
        ?: fallbackAuthName?.trim()?.takeIf { it.isNotBlank() }
      val candV = candidateRaw?.let { PersianIdentityValidator.validatePersianUsername(it) }
      if (candV?.isValid == true) {
        resolvedUsername = candV
        needsPersianFlag = false
        userSelectedCustomName = false
      } else {
        resolvedUsername = PersianIdentityValidator.validatePersianUsername(
          PersianIdentityValidator.generateUniqueTempPersianName(uid, 0),
        )
        needsPersianFlag = true
        userSelectedCustomName = false
      }
    }

    for (txPass in 0..1) {
      val pubIdRef = db.collection("public_ids").document(publicId)
      val newNameRef = db.collection("usernames").document(resolvedUsername.reservationDocId)
      val oldNormKey = existingDto?.normalizedUsername?.takeIf { it.isNotBlank() && it != resolvedUsername.normalizedKey }
      val oldNameRef = oldNormKey?.let {
        db.collection("usernames").document(PersianIdentityValidator.reservationDocIdForKey(it))
      }

      val txOutcome = runCatching {
        db.runTransaction { tx ->
          val userSnap = tx.get(userRef)
          val coachSnap = tx.get(coachPubRef)
          val pubSnap = tx.get(pubIdRef)
          val newNameSnap = tx.get(newNameRef)
          val oldNameSnap = oldNameRef?.let { tx.get(it) }

          if (pubSnap.exists() && pubSnap.getString("uid") != uid) {
            throw CollisionRetryException(publicIdTaken = true, usernameTaken = false)
          }
          if (newNameSnap.exists() && newNameSnap.getString("uid") != uid) {
            if (userSelectedCustomName) {
              throw IllegalStateException("این نام کاربری هم‌اکنون در اختیار کاربر دیگری است.")
            } else {
              throw CollisionRetryException(publicIdTaken = false, usernameTaken = true)
            }
          }

          if (!pubSnap.exists()) {
            tx.set(pubIdRef, mapOf("uid" to uid, "publicId" to publicId, "createdAt" to FieldValue.serverTimestamp()))
          }
          tx.set(
            newNameRef,
            mapOf(
              "uid" to uid,
              "normalizedKey" to resolvedUsername.normalizedKey,
              "displayName" to resolvedUsername.cleanDisplayName,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          if (oldNameSnap != null && oldNameSnap.exists() && oldNameSnap.getString("uid") == uid) {
            tx.delete(oldNameRef)
          }

          val todayJalali = JalaliCalendar.todayJalaliSlash()
          if (!userSnap.exists() || isLegacyPreGame) {
            val rawOldAvatar = userSnap.getString("avatarUrl")
            val cleanAvatar = rawOldAvatar?.takeIf { AvatarCodec.isPersistableAvatarUrl(it) }
            val profile = UserProfileDto(
              id = uid,
              uid = uid,
              displayName = resolvedUsername.cleanDisplayName,
              normalizedUsername = resolvedUsername.normalizedKey,
              publicId = publicId,
              needsPersianName = needsPersianFlag,
              joinedJalali = todayJalali,
              privateEmail = authEmail,
              privacyShowClubStats = true,
              privacyAllowFriendRequests = true,
              avatarUrl = cleanAvatar,
              activeDeviceId = deviceId,
              activeDeviceLabel = deviceLabel,
              role = "manager",
              fcTokenBalance = if (isAdmin) AdminAccessPolicy.ADMIN_INFINITE_COINS else 10000L,
              diamondBalance = if (isAdmin) AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS else 5L,
            )
            tx.set(userRef, profile.toCreateMap())
            tx.set(
              coachPubRef,
              CoachPublicDto(
                id = uid,
                uid = uid,
                displayName = resolvedUsername.cleanDisplayName,
                normalizedUsername = resolvedUsername.normalizedKey,
                publicId = publicId,
                joinedJalali = todayJalali,
                privacyShowClubStats = true,
                privacyAllowFriendRequests = false,
                avatarUrl = cleanAvatar,
                lookingForClub = true,
                banned = false,
              ).toWriteMap(),
            )
            profile
          } else {
            val current = userSnap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!
            val joined = current.joinedJalali.ifBlank {
              current.createdAt?.let { JalaliCalendar.formatJalaliSlash(it.toDate().time) } ?: todayJalali
            }
            val cleanAvatar = current.avatarUrl?.takeIf { AvatarCodec.isPersistableAvatarUrl(it) }
            val resolvedEmail = authEmail ?: current.privateEmail
            val effectiveCoins = if (isAdmin) maxOf(current.fcTokenBalance, AdminAccessPolicy.ADMIN_INFINITE_COINS) else current.fcTokenBalance
            val effectiveDiamonds = if (isAdmin) maxOf(current.diamondBalance, AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS) else current.diamondBalance

            val userUpdates = mutableMapOf<String, Any>(
              "displayName" to resolvedUsername.cleanDisplayName,
              "normalizedUsername" to resolvedUsername.normalizedKey,
              "publicId" to publicId,
              "needsPersianName" to needsPersianFlag,
              "joinedJalali" to joined,
              "activeDeviceId" to deviceId,
              "activeDeviceLabel" to deviceLabel,
              "temporarilyDisabled" to false,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            // Backfill fields required by current Firestore rules for accounts created by older app versions.
            // Preserve existing game progress and balances; only supply defaults when a required field is absent or malformed.
            if (userSnap.get("uid") !is String) userUpdates["uid"] = uid
            if (userSnap.get("role") !is String) userUpdates["role"] = "manager"
            if (userSnap.get("chatMutedUntilMs") !is Long && userSnap.get("chatMutedUntilMs") !is Int) {
              userUpdates["chatMutedUntilMs"] = 0L
            }
            if (userSnap.get("lastDailyPackAtMs") !is Long && userSnap.get("lastDailyPackAtMs") !is Int) {
              userUpdates["lastDailyPackAtMs"] = 0L
            }
            if (userSnap.get("careerMatches") !is Long && userSnap.get("careerMatches") !is Int) userUpdates["careerMatches"] = 0
            if (userSnap.get("careerWins") !is Long && userSnap.get("careerWins") !is Int) userUpdates["careerWins"] = 0
            if (userSnap.get("careerDraws") !is Long && userSnap.get("careerDraws") !is Int) userUpdates["careerDraws"] = 0
            if (userSnap.get("careerLosses") !is Long && userSnap.get("careerLosses") !is Int) userUpdates["careerLosses"] = 0
            if (userSnap.get("careerTitles") !is Long && userSnap.get("careerTitles") !is Int) userUpdates["careerTitles"] = 0
            if (userSnap.get("globalRankScore") !is Long && userSnap.get("globalRankScore") !is Int) userUpdates["globalRankScore"] = 0
            if (userSnap.get("tutorialCompleted") !is Boolean) userUpdates["tutorialCompleted"] = false
            if (userSnap.getTimestamp("createdAt") == null) userUpdates["createdAt"] = FieldValue.serverTimestamp()

            if (isAdmin && current.fcTokenBalance < AdminAccessPolicy.ADMIN_INFINITE_COINS) {
              userUpdates["fcTokenBalance"] = effectiveCoins
            }
            if (isAdmin && current.diamondBalance < AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS) {
              userUpdates["diamondBalance"] = effectiveDiamonds
            }
            if (!resolvedEmail.isNullOrBlank()) userUpdates["privateEmail"] = resolvedEmail
            if (current.avatarUrl != null && cleanAvatar == null) {
              userUpdates["avatarUrl"] = FieldValue.delete()
            }
            tx.update(userRef, userUpdates)

            val pubUpdates = CoachPublicDto(
              id = uid,
              uid = uid,
              displayName = resolvedUsername.cleanDisplayName,
              normalizedUsername = resolvedUsername.normalizedKey,
              publicId = publicId,
              joinedJalali = joined,
              privacyShowClubStats = current.privacyShowClubStats,
              privacyAllowFriendRequests = false,
              avatarUrl = cleanAvatar,
              clubId = current.clubId,
              clubNameFa = current.clubNameFa,
              leagueCode = current.leagueCode,
              careerMatches = current.careerMatches,
              careerWins = current.careerWins,
              careerDraws = current.careerDraws,
              careerLosses = current.careerLosses,
              careerTitles = current.careerTitles,
              globalRankScore = current.globalRankScore,
              lookingForClub = current.clubId.isNullOrBlank(),
              banned = current.banned,
            ).toWriteMap()
            if (!coachSnap.exists()) {
              tx.set(coachPubRef, pubUpdates)
            } else {
              val pubMut = pubUpdates.toMutableMap()
              if (cleanAvatar == null) pubMut["avatarUrl"] = FieldValue.delete()
              tx.update(coachPubRef, pubMut)
            }

            current.copy(
              displayName = resolvedUsername.cleanDisplayName,
              normalizedUsername = resolvedUsername.normalizedKey,
              publicId = publicId,
              needsPersianName = needsPersianFlag,
              joinedJalali = joined,
              privateEmail = resolvedEmail,
              avatarUrl = cleanAvatar,
              activeDeviceId = deviceId,
              activeDeviceLabel = deviceLabel,
              temporarilyDisabled = false,
              fcTokenBalance = effectiveCoins,
              diamondBalance = effectiveDiamonds,
            )
          }
        }.await()
      }

      if (txOutcome.isSuccess) {
        return DeviceSessionResult.Active(txOutcome.getOrThrow()) to isCreatingNewProfile
      }
      val err = txOutcome.exceptionOrNull()
      if (txPass == 0 && err is CollisionRetryException) {
        if (err.publicIdTaken) {
          publicId = pickAvailablePublicId(uid, null, startAttempt = 1)
        }
        if (err.usernameTaken) {
          resolvedUsername = pickAvailableTempPersianName(uid, startAttempt = 1)
          needsPersianFlag = true
        }
        continue
      }
      throw (err ?: IllegalStateException("خطا در تکمیل ورود حساب."))
    }
    throw IllegalStateException("تداخل در تخصیص شناسه اختصاصی؛ لطفاً دوباره تلاش کنید.")
  }

  private class CollisionRetryException(
    val publicIdTaken: Boolean,
    val usernameTaken: Boolean,
  ) : RuntimeException()

  suspend fun updatePersianUsername(uid: String, rawName: String): UserProfileDto {
    val validation = PersianIdentityValidator.validatePersianUsername(rawName)
    if (!validation.isValid) {
      throw IllegalStateException(validation.errorMessageFa ?: "نام کاربری فارسی معتبر نیست.")
    }
    val userRef = db.collection("users").document(uid)
    val coachPubRef = db.collection("coaches_public").document(uid)
    val newNameRef = db.collection("usernames").document(validation.reservationDocId)

    val preUser = userRef.get().await().toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      ?: throw IllegalStateException("پروفایل کاربری یافت نشد.")
    val oldDocId = preUser.normalizedUsername
      .takeIf { it.isNotBlank() && it != validation.normalizedKey }
      ?.let { PersianIdentityValidator.reservationDocIdForKey(it) }
    val oldNameRef = oldDocId?.let { db.collection("usernames").document(it) }
    val clubRef = preUser.clubId?.takeIf { it.isNotBlank() }?.let { db.collection("clubs").document(it) }

    return db.runTransaction { tx ->
      val userSnap = tx.get(userRef)
      val current = userSnap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: throw IllegalStateException("پروفایل کاربری یافت نشد.")
      val coachSnap = tx.get(coachPubRef)
      val newNameSnap = tx.get(newNameRef)
      val oldNameSnap = oldNameRef?.let { tx.get(it) }
      val clubSnap = clubRef?.let { tx.get(it) }

      if (newNameSnap.exists() && newNameSnap.getString("uid") != uid) {
        throw IllegalStateException("این نام کاربری قبلاً انتخاب شده است.")
      }

      if (oldNameSnap != null && oldNameSnap.exists() && oldNameSnap.getString("uid") == uid) {
        tx.delete(oldNameRef)
      }
      tx.set(
        newNameRef,
        mapOf(
          "uid" to uid,
          "normalizedKey" to validation.normalizedKey,
          "displayName" to validation.cleanDisplayName,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      tx.update(
        userRef,
        mapOf(
          "displayName" to validation.cleanDisplayName,
          "normalizedUsername" to validation.normalizedKey,
          "needsPersianName" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (coachSnap.exists()) {
        tx.update(
          coachPubRef,
          mapOf(
            "displayName" to validation.cleanDisplayName,
            "normalizedUsername" to validation.normalizedKey,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        val cleanAvatar = current.avatarUrl?.takeIf { AvatarCodec.isPersistableAvatarUrl(it) }
        tx.set(
          coachPubRef,
          CoachPublicDto(
            id = uid,
            uid = uid,
            displayName = validation.cleanDisplayName,
            normalizedUsername = validation.normalizedKey,
            publicId = current.publicId,
            joinedJalali = current.joinedJalali.ifBlank { JalaliCalendar.todayJalaliSlash() },
            privacyShowClubStats = current.privacyShowClubStats,
            privacyAllowFriendRequests = false,
            avatarUrl = cleanAvatar,
            clubId = current.clubId,
            clubNameFa = current.clubNameFa,
            leagueCode = current.leagueCode,
            careerMatches = current.careerMatches,
            careerWins = current.careerWins,
            careerDraws = current.careerDraws,
            careerLosses = current.careerLosses,
            careerTitles = current.careerTitles,
            globalRankScore = current.globalRankScore,
            lookingForClub = current.clubId.isNullOrBlank(),
            banned = current.banned,
          ).toWriteMap(),
        )
      }
      if (clubSnap != null && clubSnap.exists() && clubSnap.getString("ownerUid") == uid) {
        tx.update(clubRef, mapOf("ownerName" to validation.cleanDisplayName, "updatedAt" to FieldValue.serverTimestamp()))
      }

      current.copy(
        displayName = validation.cleanDisplayName,
        normalizedUsername = validation.normalizedKey,
        needsPersianName = false,
      )
    }.await()
  }
}
