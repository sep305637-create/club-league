package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.local.SessionStore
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
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed interface DeviceSessionResult {
  data class Active(val profile: UserProfileDto) : DeviceSessionResult
  data class Conflict(val existingDeviceLabel: String, val profile: UserProfileDto) : DeviceSessionResult
  data class Disabled(val profile: UserProfileDto) : DeviceSessionResult
  data class Banned(val profile: UserProfileDto) : DeviceSessionResult
}

class GameWorldRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  val sessionStore: SessionStore,
) {
  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
    auth = FirebaseAuth.getInstance(),
    sessionStore = SessionStore(context.applicationContext),
  )

  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val bootstrapMutex = Mutex()
  @Volatile private var worldBootstrappedThisSession = false

  private val allowedLeagueCodes: Set<String> by lazy { LeaguesCatalog.LEAGUES.map { it.code }.toSet() }
  private val allowedClubIds: Set<String> by lazy { LeaguesCatalog.LEAGUES.flatMap { it.clubs }.map { it.slug }.toSet() }
  private val seedHelper: GameWorldSeedHelper by lazy { GameWorldSeedHelper(db, allowedClubIds) }
  private val identityHelper: UserIdentityMigrationHelper by lazy { UserIdentityMigrationHelper(db) }

  internal fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا باید با حساب گوگل وارد شوید.")

  fun currentAuthEmail(): String? = auth.currentUser?.email

  internal fun deviceLabel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120)

  private fun <T> unwrapSnapshots(
    path: String,
    uidSnapshot: String,
    flowProvider: () -> Flow<T>,
  ): Flow<T> = flow {
    emitAll(
      flowProvider().catch { error ->
        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val toLog = fsErr ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uidSnapshot) {
          handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw error
      }
    )
  }.flowOn(Dispatchers.Default)

  suspend fun ensureWorldBootstrapped(): Result<Unit> = withContext(Dispatchers.IO) {
    if (worldBootstrappedThisSession || sessionStore.isWorldSeeded()) {
      worldBootstrappedThisSession = true
      return@withContext Result.success(Unit)
    }
    bootstrapMutex.withLock {
      if (worldBootstrappedThisSession || sessionStore.isWorldSeeded()) {
        worldBootstrappedThisSession = true
        return@withLock Result.success(Unit)
      }
      try {
        seedHelper.seedMissingWorldEntities(requireUid())
        sessionStore.markWorldSeeded()
        worldBootstrappedThisSession = true
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "world_bootstrap")
        Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
      }
    }
  }

  suspend fun signInOrRegisterUserProfile(
    preferredName: String?,
    forceTakeover: Boolean,
  ): Result<DeviceSessionResult> = withContext(Dispatchers.IO) {
    val uid = auth.currentUser?.uid
      ?: return@withContext Result.failure(Exception("ابتدا باید با حساب گوگل وارد شوید."))
    val path = "users/$uid"
    try {
      val deviceId = sessionStore.getOrCreateDeviceId()
      val label = deviceLabel().ifBlank { "Android Device" }
      val accountKey = (auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: uid).trim().lowercase()
      val (result, createdNewAccount) = identityHelper.signInOrMigrateUser(
        uid = uid,
        preferredName = preferredName,
        authEmail = auth.currentUser?.email,
        fallbackAuthName = auth.currentUser?.displayName,
        deviceId = deviceId,
        deviceLabel = label,
        forceTakeover = forceTakeover,
        canCreateNewAccount = { sessionStore.canCreateNewAccountOnPhone(accountKey) },
      )
      if (result is DeviceSessionResult.Active) {
        sessionStore.saveActiveUserId(uid)
        if (createdNewAccount) {
          sessionStore.recordCreatedAccountOnPhone(accountKey)
        }
        ioScope.launch {
          val status = when {
            result.profile.needsPersianName -> "migrated"
            forceTakeover -> "takeover"
            else -> "active"
          }
          recordLoginHistory(uid, deviceId, label, status)
        }
      }
      Result.success(result)
    } catch (e: CancellationException) {
      throw e
    } catch (e: PhoneAccountCreationBlockedException) {
      runCatching { sessionStore.clearSession() }
      runCatching { auth.signOut() }
      Result.failure(Exception("امکان تکمیل ورود با این حساب کاربری وجود ندارد."))
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  private suspend fun recordLoginHistory(uid: String, deviceId: String, label: String, status: String) {
    val histId = "lh_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    runCatching {
      db.collection("users").document(uid).collection("login_history").document(histId).set(
        mapOf(
          "uid" to uid, "deviceId" to deviceId, "deviceLabel" to label, "status" to status,
          "jalaliDate" to JalaliCalendar.todayJalaliSlash(), "iranTime" to JalaliCalendar.iranTimeNow(),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }
  }

  fun observeUserProfile(uid: String): Flow<UserProfileDto?> =
    unwrapSnapshots("users/$uid", uid) {
      db.collection("users").document(uid).snapshots().map { snap ->
        if (!snap.exists()) null
        else snap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
    }

  fun observeLoginHistory(uid: String): Flow<List<LoginHistoryDto>> =
    unwrapSnapshots("users/$uid/login_history", uid) {
      db.collection("users").document(uid).collection("login_history").snapshots().map { qs ->
        qs.toObjects(LoginHistoryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  fun observeLedger(uid: String): Flow<List<LedgerEntryDto>> =
    unwrapSnapshots("users/$uid/ledger", uid) {
      db.collection("users").document(uid).collection("ledger").snapshots().map { qs ->
        qs.toObjects(LedgerEntryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  fun observeSeasons(): Flow<List<SeasonDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("seasons", uid) {
      db.collection("seasons").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(SeasonDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.seasonNumber }
      }
    }
  }

  fun observeEconomyConfig(): Flow<EconomyConfigDto> {
    val uid = auth.currentUser?.uid ?: return flowOf(EconomyConfigDto())
    return unwrapSnapshots("economy_config", uid) {
      db.collection("economy_config").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(EconomyConfigDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).firstOrNull()
          ?: EconomyConfigDto()
      }
    }
  }

  fun observeLeagues(): Flow<List<LeagueDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("leagues", uid) {
      db.collection("leagues").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(LeagueDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.code in allowedLeagueCodes }
          .sortedByDescending { it.qualityTier }
      }
    }
  }

  fun observeClubs(): Flow<List<ClubDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("clubs", uid) {
      db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.id in allowedClubIds && it.leagueCode in allowedLeagueCodes }
          .sortedWith(compareByDescending<ClubDto> { it.pts }.thenByDescending { it.goalDifference }.thenByDescending { it.gf }.thenBy { it.nameFa })
      }
    }
  }

  fun observePlayers(): Flow<List<PlayerDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("players", uid) {
      db.collection("players").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.freeAgent || (it.clubId in allowedClubIds && (it.leagueCode == null || it.leagueCode in allowedLeagueCodes)) }
          .map { seedHelper.enrichLegacyPlayerFromCatalog(it) }
          .sortedByDescending { it.ovr }
      }
    }
  }

  fun observeAppMaintenanceStatus(): Flow<AppStatusConfigDto> = flow {
    emitAll(
      db.collection("app_status").document("maintenance").snapshots().map { snap ->
        if (!snap.exists()) AppStatusConfigDto()
        else snap.toObject(AppStatusConfigDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: AppStatusConfigDto()
      }.catch {
        emit(AppStatusConfigDto())
      }
    )
  }.flowOn(Dispatchers.Default)

  fun observeMatches(): Flow<List<MatchDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("matches", uid) {
      db.collection("matches").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(MatchDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter {
            (it.leagueCode == null || it.leagueCode in allowedLeagueCodes || it.leagueCode == SuperCupEngine.SUPER_CUP_LEAGUE_CODE) &&
              it.homeClubId in allowedClubIds && it.awayClubId in allowedClubIds
          }
          .map { GameDomainLogic.normalizeFriendlyMatchForSchedule(GameDomainLogic.normalizeLeagueMatchForSchedule(it)) }
          .sortedBy { it.scheduledAtMs }
      }
    }
  }

  fun observeCoachesPublic(): Flow<List<CoachPublicDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return unwrapSnapshots("coaches_public", uid) {
      db.collection("coaches_public").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(CoachPublicDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.globalRankScore }
      }
    }
  }

  fun observeAllUsersForAdmin(): Flow<List<UserProfileDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    if (!AdminAccessPolicy.isGameAdminEmail(auth.currentUser?.email)) {
      return flowOf(emptyList())
    }
    return unwrapSnapshots("users", uid) {
      db.collection("users").snapshots().map { qs ->
        qs.toObjects(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedWith(compareBy<UserProfileDto> { it.banned }.thenBy { it.displayName })
      }
    }
  }

  suspend fun atomicClaimClub(clubId: String): Result<Unit> {
    var path = "clubs/$clubId"
    return try {
      val uid = requireUid()
      val isAdmin = AdminAccessPolicy.isGameAdminEmail(auth.currentUser?.email)
      if (AdminAccessPolicy.isProtectedReimsClub(clubId) && !isAdmin) {
        return Result.failure(Exception("باشگاه ریمس در دسترس نیست."))
      }
      val userRef = db.collection("users").document(uid)
      val clubRef = db.collection("clubs").document(clubId)
      val coachPubRef = db.collection("coaches_public").document(uid)

      val claimedLeagueCode = db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل کاربری یافت نشد.")
        if (!user.clubId.isNullOrBlank()) throw IllegalStateException("شما هم‌اکنون مالک باشگاه ${user.clubNameFa ?: ""} هستید.")
        val club = tx.get(clubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("باشگاه انتخاب‌شده یافت نشد.")
        if (!AdminAccessPolicy.canClaimClub(club.id, user, auth.currentUser?.email)) {
          throw IllegalStateException("باشگاه ریمس در دسترس نیست.")
        }
        if (club.ownerUid.isNotBlank()) throw IllegalStateException("این باشگاه قبلاً توسط مربی دیگری انتخاب شده است.")
        val coachPubSnap = tx.get(coachPubRef)

        tx.update(clubRef, mapOf("ownerUid" to uid, "ownerName" to user.displayName, "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(userRef, mapOf("clubId" to club.id, "clubNameFa" to club.nameFa, "leagueCode" to club.leagueCode, "updatedAt" to FieldValue.serverTimestamp()))
        if (coachPubSnap.exists()) {
          tx.update(coachPubRef, mapOf("clubId" to club.id, "clubNameFa" to club.nameFa, "leagueCode" to club.leagueCode, "lookingForClub" to false, "updatedAt" to FieldValue.serverTimestamp()))
        } else {
          tx.set(
            coachPubRef,
            CoachPublicDto(
              uid = uid, displayName = user.displayName, clubId = club.id, clubNameFa = club.nameFa,
              leagueCode = club.leagueCode, careerMatches = user.careerMatches, careerWins = user.careerWins,
              careerDraws = user.careerDraws, careerLosses = user.careerLosses, careerTitles = user.careerTitles,
              globalRankScore = user.globalRankScore, lookingForClub = false,
            ).toWriteMap(),
          )
        }
        club.leagueCode
      }.await()

      ioScope.launch {
        runCatching {
          val leagueClubs = db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL).get().await()
            .toObjects(ClubDto::class.java).filter { it.leagueCode == claimedLeagueCode && it.id in allowedClubIds }
          val realCount = leagueClubs.count { it.ownerUid.isNotBlank() }.coerceIn(0, 14)
          val shouldActivate = realCount >= 11
          val leagueSnap = db.collection("leagues").document(claimedLeagueCode).get().await()
          val prevDrawStart = leagueSnap.getLong("drawStartedAtMs") ?: 0L
          val (drawStart, drawReveal) = if (shouldActivate && prevDrawStart <= 0L) {
            GameDomainLogic.computeFriday00DrawWindow()
          } else {
            prevDrawStart to (leagueSnap.getLong("drawRevealAtMs") ?: 0L)
          }
          val updates = mutableMapOf<String, Any>(
            "realUsersCount" to realCount,
            "active" to shouldActivate,
            "lastCheckedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (shouldActivate && prevDrawStart <= 0L) {
            updates["drawStartedAtMs"] = drawStart
            updates["drawRevealAtMs"] = drawReveal
            updates["currentSeasonNumber"] = 1
            updates["seasonFinished"] = false
          }
          db.collection("leagues").document(claimedLeagueCode).update(updates).await()
          if (shouldActivate) seedHelper.ensureLeague13WeekScheduleIfActive(claimedLeagueCode, leagueClubs)
        }
        runCatching {
          val clubRoster = PlayersCatalog.playersForClub(clubId)
          if (clubRoster.isNotEmpty()) {
            val existingClubPlayers = db.collection("players").whereEqualTo("realm", REALM_FCM_GLOBAL)
              .whereEqualTo("clubId", clubId).get().await().documents.map { it.id }.toSet()
            val missingSquad = clubRoster.filter { it.id !in existingClubPlayers }
            if (missingSquad.isNotEmpty()) {
              val nowMs = System.currentTimeMillis()
              val batch = db.batch()
              missingSquad.forEach { batch.set(db.collection("players").document(it.id), it.toFirestoreMap(nowMs)) }
              batch.commit().await()
            }
          }
          seedHelper.syncOwnedClubCatalogPlayers(clubId)
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun checkFridayLeagueActivation(leagueCode: String): Result<Boolean> {
    val path = "leagues/$leagueCode"
    return try {
      requireUid()
      val clubs = db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL).get().await()
        .toObjects(ClubDto::class.java).filter { it.leagueCode == leagueCode && it.id in allowedClubIds }
      val realCount = clubs.count { it.ownerUid.isNotBlank() }.coerceIn(0, 14)
      val shouldActivate = realCount >= 11
      val leagueSnap = db.collection("leagues").document(leagueCode).get().await()
      val prevDrawStart = leagueSnap.getLong("drawStartedAtMs") ?: 0L
      val updates = mutableMapOf<String, Any>(
        "realUsersCount" to realCount,
        "active" to shouldActivate,
        "lastCheckedAtMs" to System.currentTimeMillis(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (shouldActivate && prevDrawStart <= 0L) {
        val (drawStart, drawReveal) = GameDomainLogic.computeFriday00DrawWindow()
        updates["drawStartedAtMs"] = drawStart
        updates["drawRevealAtMs"] = drawReveal
        updates["currentSeasonNumber"] = 1
        updates["seasonFinished"] = false
      }
      db.collection("leagues").document(leagueCode).update(updates).await()
      if (shouldActivate) seedHelper.ensureLeague13WeekScheduleIfActive(leagueCode, clubs)
      Result.success(shouldActivate)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun syncActiveLeagueSchedule(leagueCode: String): Result<Int> {
    val path = "matches"
    return try {
      requireUid()
      val clubs = db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL).get().await()
        .toObjects(ClubDto::class.java).filter { it.leagueCode == leagueCode && it.id in allowedClubIds }
      val realCount = clubs.count { it.ownerUid.isNotBlank() }.coerceIn(0, 14)
      val leagueSnap = db.collection("leagues").document(leagueCode).get().await()
      val alreadyActive = leagueSnap.getBoolean("active") == true
      if (!alreadyActive && realCount < 11) return Result.success(0)
      if (!alreadyActive && realCount >= 11) {
        val (drawStart, drawReveal) = GameDomainLogic.computeFriday00DrawWindow()
        db.collection("leagues").document(leagueCode).update(
          mapOf(
            "realUsersCount" to realCount,
            "active" to true,
            "lastCheckedAtMs" to System.currentTimeMillis(),
            "drawStartedAtMs" to drawStart,
            "drawRevealAtMs" to drawReveal,
            "currentSeasonNumber" to 1,
            "seasonFinished" to false,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(seedHelper.ensureLeague13WeekScheduleIfActive(leagueCode, clubs))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updatePersianUsername(displayName: String): Result<UserProfileDto> = withContext(Dispatchers.IO) {
    val uid = auth.currentUser?.uid ?: return@withContext Result.failure(Exception("کاربر وارد نشده است."))
    try {
      val updated = identityHelper.updatePersianUsername(uid, displayName)
      Result.success(updated)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updateUserAvatar(persistableAvatarUrl: String?): Result<Unit> = withContext(Dispatchers.IO) {
    val uid = auth.currentUser?.uid ?: return@withContext Result.failure(Exception("کاربر وارد نشده است."))
    if (persistableAvatarUrl != null && (!com.example.util.AvatarCodec.isPersistableAvatarUrl(persistableAvatarUrl) || persistableAvatarUrl.length > 30_000)) {
      return@withContext Result.failure(Exception("فرمت یا حجم تصویر پروفایل معتبر نیست."))
    }
    try {
      val value: Any = persistableAvatarUrl ?: FieldValue.delete()
      val batch = db.batch()
      batch.update(db.collection("users").document(uid), mapOf("avatarUrl" to value, "updatedAt" to FieldValue.serverTimestamp()))
      batch.update(db.collection("coaches_public").document(uid), mapOf("avatarUrl" to value, "updatedAt" to FieldValue.serverTimestamp()))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updatePrivacySettings(showClubStats: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
    val uid = auth.currentUser?.uid ?: return@withContext Result.failure(Exception("کاربر وارد نشده است."))
    try {
      val updates = mapOf(
        "privacyShowClubStats" to showClubStats,
        "privacyAllowFriendRequests" to false,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      val batch = db.batch()
      batch.update(db.collection("users").document(uid), updates)
      batch.update(db.collection("coaches_public").document(uid), updates)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updateDisplayNameAndAvatar(displayName: String, avatarUrl: String?): Result<Unit> =
    updatePersianUsername(displayName).map { }

  suspend fun markTutorialCompleted(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(Exception("کاربر وارد نشده است."))
    return try {
      db.collection("users").document(uid).update(mapOf("tutorialCompleted" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
      Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun temporarilyDisableAccount(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(Exception("کاربر وارد نشده است."))
    return try {
      db.collection("users").document(uid).update(mapOf("temporarilyDisabled" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
      Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun updateEconomyConfig(config: EconomyConfigDto): Result<Unit> {
    return try {
      requireUid()
      db.collection("economy_config").document("default").set(config.toWriteMap()).await()
      Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "economy_config/default")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
