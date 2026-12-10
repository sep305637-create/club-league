package com.example.data.repository

import com.example.data.model.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

internal class GameWorldSeedHelper(
  private val db: FirebaseFirestore,
  private val allowedClubIds: Set<String>,
) {
  suspend fun seedMissingWorldEntities(uid: String) {
    coroutineScope {
      val seasonTask = async {
        val seasonRef = db.collection("seasons").document("season_1")
        if (!seasonRef.get().await().exists()) {
          seasonRef.set(
            mapOf(
              "realm" to REALM_FCM_GLOBAL,
              "seasonNumber" to 1,
              "status" to "active",
              "transferWindow" to "opening",
              "startedAtMs" to System.currentTimeMillis(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }
      val econTask = async {
        val econRef = db.collection("economy_config").document("default")
        if (!econRef.get().await().exists()) {
          econRef.set(EconomyConfigDto().toWriteMap()).await()
        }
      }
      val leaguesTask = async {
        val existingLeagueCodes = db.collection("leagues").whereEqualTo("realm", REALM_FCM_GLOBAL)
          .get().await().documents.map { it.id }.toSet()
        val missingLeagues = LeaguesCatalog.LEAGUES.filter { it.code !in existingLeagueCodes }
        if (missingLeagues.isNotEmpty()) {
          val batch = db.batch()
          for (lg in missingLeagues) {
            batch.set(
              db.collection("leagues").document(lg.code),
              mapOf(
                "realm" to REALM_FCM_GLOBAL,
                "code" to lg.code,
                "nameFa" to lg.nameFa,
                "nameOriginal" to lg.nameOriginal,
                "countryFa" to lg.countryFa,
                "qualityTier" to lg.qualityTier,
                "capacity" to 14,
                "minActiveUsers" to 11,
                "active" to false,
                "realUsersCount" to 0,
                "lastCheckedAtMs" to System.currentTimeMillis(),
                "seasonFinished" to false,
                "drawStartedAtMs" to 0L,
                "drawRevealAtMs" to 0L,
                "currentSeasonNumber" to 1,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          batch.commit().await()
        }
      }
      val clubsTask = async {
        val allCatalogClubs = LeaguesCatalog.LEAGUES.flatMap { lg -> lg.clubs.map { lg.code to it } }
        val existingClubIds = db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL)
          .get().await().documents.map { it.id }.toSet()
        val missingEntries = allCatalogClubs.filter { (_, club) -> club.slug !in existingClubIds }
        for (chunk in missingEntries.chunked(45)) {
          val batch = db.batch()
          for ((leagueCode, club) in chunk) {
            batch.set(
              db.collection("clubs").document(club.slug),
              mapOf(
                "realm" to REALM_FCM_GLOBAL,
                "leagueCode" to leagueCode,
                "nameFa" to club.nameFa,
                "nameOriginal" to club.nameOriginal,
                "shortCode" to club.shortCode,
                "membershipVerified" to true,
                "verificationNote" to club.verificationNote,
                "ownerUid" to "",
                "ownerName" to "",
                "stadiumName" to "ورزشگاه خانگی ${club.nameFa}",
                "stadiumLevel" to 1,
                "stadiumCapacity" to 15000,
                "facilityLevel" to 1,
                "academyLevel" to 1,
                "trainingClubLevel" to 1,
                "fansCount" to 10000,
                "fansMood" to 70,
                "winStreak" to 0,
                "lossStreak" to 0,
                "played" to 0,
                "wins" to 0,
                "draws" to 0,
                "losses" to 0,
                "gf" to 0,
                "ga" to 0,
                "pts" to 0,
                "trophiesCount" to 0,
                "defaultFormation" to "4-3-3",
                "defaultTactic" to "possession",
                "defaultStrategy" to "balanced",
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          batch.commit().await()
        }
      }
      val playersTask = async {
        val allCatalogPlayers = PlayersCatalog.ALL_PLAYERS
        val sentinelIds = listOfNotNull(
          allCatalogPlayers.firstOrNull()?.id,
          allCatalogPlayers.getOrNull(allCatalogPlayers.size / 2)?.id,
          allCatalogPlayers.lastOrNull()?.id,
        ).distinct()
        val sentinelChecks = sentinelIds.map { id ->
          async { db.collection("players").document(id).get().await().exists() }
        }.awaitAll()
        if (sentinelChecks.any { !it }) {
          val existingPlayerIds = db.collection("players").whereEqualTo("realm", REALM_FCM_GLOBAL)
            .get().await().documents.map { it.id }.toSet()
          val missingPlayers = allCatalogPlayers.filter { it.id !in existingPlayerIds }
          val nowMs = System.currentTimeMillis()
          for (chunk in missingPlayers.chunked(350)) {
            val batch = db.batch()
            for (player in chunk) {
              batch.set(db.collection("players").document(player.id), player.toFirestoreMap(nowMs))
            }
            batch.commit().await()
          }
        }
      }
      val userClubTask = async {
        runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
      }

      seasonTask.await()
      econTask.await()
      leaguesTask.await()
      clubsTask.await()
      playersTask.await()
      val userSnap = userClubTask.await()
      val ownedClubId = userSnap?.getString("clubId").orEmpty()
      if (ownedClubId.isNotBlank()) {
        runCatching { syncOwnedClubCatalogPlayers(ownedClubId) }
      }
    }
  }

  suspend fun syncOwnedClubCatalogPlayers(clubId: String) {
    val existing = db.collection("players")
      .whereEqualTo("realm", REALM_FCM_GLOBAL)
      .whereEqualTo("clubId", clubId)
      .get()
      .await()
      .documents
    val batch = db.batch()
    var hasUpdates = false
    for (doc in existing) {
      val dto = doc.toObject(PlayerDto::class.java) ?: continue
      if (dto.ovrExact == null && dto.trainingGrowthUsed == 0 && dto.seasonProgressApplied == 0) {
        val seed = PlayersCatalog.findById(dto.id) ?: continue
        batch.update(
          doc.reference,
          mapOf(
            "age" to seed.age,
            "detailedPosition" to seed.detailedPosition,
            "shirtNumber" to seed.shirtNumber,
            "ovr" to seed.ovr,
            "ovrExact" to seed.ovrExact,
            "pace" to seed.pace,
            "shooting" to seed.shooting,
            "passing" to seed.passing,
            "defending" to seed.defending,
            "physical" to seed.physical,
            "dribbling" to seed.dribbling,
            "goalkeeping" to seed.goalkeeping,
            "paceExact" to seed.paceExact,
            "shootingExact" to seed.shootingExact,
            "passingExact" to seed.passingExact,
            "defendingExact" to seed.defendingExact,
            "physicalExact" to seed.physicalExact,
            "dribblingExact" to seed.dribblingExact,
            "goalkeepingExact" to seed.goalkeepingExact,
            "ballControl" to seed.ballControl,
            "stamina" to seed.stamina,
            "tackling" to seed.tackling,
            "positioning" to seed.positioning,
            "reactions" to seed.reactions,
            "diamondPrice" to seed.diamondPrice,
            "salaryTokens" to seed.salaryTokens,
            "popularityScore" to seed.popularityScore,
            "marketValueMin" to seed.marketValueMin,
            "marketValueMax" to seed.marketValueMax.coerceAtMost(500_000L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        hasUpdates = true
      }
    }
    // Repair legacy duplicate or unassigned jersey numbers within this owned club without overwriting valid unique numbers
    val usedNumbers = HashSet<Int>()
    val needsRepair = mutableListOf<Pair<com.google.firebase.firestore.DocumentSnapshot, PlayerDto>>()
    for (doc in existing) {
      val dto = doc.toObject(PlayerDto::class.java) ?: continue
      if (dto.freeAgent) continue
      val current = if (dto.shirtNumber in JerseyNumberEngine.MIN_JERSEY_NUMBER..JerseyNumberEngine.MAX_JERSEY_NUMBER) dto.shirtNumber else null
      if (current != null && usedNumbers.add(current)) {
        continue
      } else {
        needsRepair += doc to dto
      }
    }
    for ((doc, dto) in needsRepair) {
      val preferred = PlayersCatalog.findById(dto.id)?.shirtNumber?.let { listOf(it) }.orEmpty() +
        JerseyNumberEngine.preferredNumberPoolForPosition(dto.primaryPosition, dto.effectiveDetailedPosition)
      val freeNum = JerseyNumberEngine.findFirstFreeNumber(usedNumbers, preferred) ?: continue
      usedNumbers.add(freeNum)
      batch.update(doc.reference, mapOf("shirtNumber" to freeNum, "updatedAt" to FieldValue.serverTimestamp()))
      hasUpdates = true
    }
    if (hasUpdates) batch.commit().await()
  }

  suspend fun ensureLeague13WeekScheduleIfActive(leagueCode: String, leagueClubsSnapshot: List<ClubDto>? = null): Int {
    val clubs = leagueClubsSnapshot ?: db.collection("clubs").whereEqualTo("realm", REALM_FCM_GLOBAL).get().await()
      .toObjects(ClubDto::class.java).filter { it.leagueCode == leagueCode && it.id in allowedClubIds }
    if (clubs.size < 2) return 0
    val fixtures = GameDomainLogic.generate13WeekRoundRobin(leagueCode, clubs)
    if (fixtures.isEmpty()) return 0
    val existingSnap = db.collection("matches").whereEqualTo("realm", REALM_FCM_GLOBAL)
      .whereEqualTo("leagueCode", leagueCode).get().await()
    val existingDtos = existingSnap.toObjects(MatchDto::class.java)
    val existingIds = existingDtos.map { it.id }.toSet()
    val missing = fixtures.filter { it.id !in existingIds }
    for (chunk in missing.chunked(45)) {
      val batch = db.batch()
      for (m in chunk) {
        batch.set(
          db.collection("matches").document(m.id),
          mapOf(
            "realm" to REALM_FCM_GLOBAL, "seasonNumber" to m.seasonNumber, "leagueCode" to leagueCode,
            "matchType" to "league", "roundNumber" to m.roundNumber, "homeClubId" to m.homeClubId,
            "awayClubId" to m.awayClubId, "homeClubName" to m.homeClubName, "awayClubName" to m.awayClubName,
            "homeOwnerUid" to m.homeOwnerUid, "awayOwnerUid" to m.awayOwnerUid, "scheduledAtMs" to m.scheduledAtMs,
            "kickoffJalali" to m.kickoffJalali, "kickoffIrst" to m.kickoffIrst, "status" to "scheduled",
            "homeFormation" to (m.homeFormation ?: "4-3-3"), "homeTactic" to (m.homeTactic ?: "possession"),
            "homeStrategy" to (m.homeStrategy ?: "balanced"), "awayFormation" to (m.awayFormation ?: "4-3-3"),
            "awayTactic" to (m.awayTactic ?: "possession"), "awayStrategy" to (m.awayStrategy ?: "balanced"),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
    }
    // Sync any legacy scheduled league matches whose kickoff hour differs from official weekday IRST slots
    val staleScheduled = existingDtos.mapNotNull { existing ->
      if (existing.matchType != "league" || existing.status != "scheduled") return@mapNotNull null
      val normalized = GameDomainLogic.normalizeLeagueMatchForSchedule(existing)
      if (normalized == existing) null else normalized
    }
    for (chunk in staleScheduled.chunked(45)) {
      val batch = db.batch()
      for (m in chunk) {
        batch.update(
          db.collection("matches").document(m.id),
          mapOf(
            "scheduledAtMs" to m.scheduledAtMs,
            "kickoffJalali" to m.kickoffJalali,
            "kickoffIrst" to m.kickoffIrst,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
    }
    return missing.size + staleScheduled.size
  }

  fun enrichLegacyPlayerFromCatalog(dto: PlayerDto): PlayerDto {
    val seed = PlayersCatalog.findById(dto.id)
    val keepLiveProgress = dto.trainingGrowthUsed > 0 || dto.seasonProgressApplied > 0
    if (dto.ovrExact != null && dto.ballControl != null) {
      if (dto.ovr >= 85 && (dto.diamondPrice == 0 || (seed != null && !keepLiveProgress && dto.marketValueMax < seed.marketValueMax))) {
        val tier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == dto.leagueCode }?.qualityTier ?: 0.90
        val refreshed = TrainingAndValuationEngine.computeSmartValuation(dto, tier)
        return dto.copy(
          diamondPrice = maxOf(dto.diamondPrice, refreshed.diamondPrice),
          marketValueMin = maxOf(dto.marketValueMin, refreshed.minCoinValue),
          marketValueMax = maxOf(dto.marketValueMax, refreshed.maxCoinValue).coerceAtMost(495_000L),
        )
      }
      return dto
    }
    if (seed == null) return dto
    return dto.copy(
      age = if (keepLiveProgress) dto.age else seed.age,
      detailedPosition = dto.detailedPosition.ifBlank { seed.detailedPosition },
      shirtNumber = when {
        dto.freeAgent -> JerseyNumberEngine.UNASSIGNED_JERSEY_NUMBER
        dto.shirtNumber in JerseyNumberEngine.MIN_JERSEY_NUMBER..JerseyNumberEngine.MAX_JERSEY_NUMBER -> dto.shirtNumber
        else -> seed.shirtNumber
      },
      ovr = if (keepLiveProgress) dto.ovr else seed.ovr,
      ovrExact = if (keepLiveProgress) dto.effectiveOvrExact else seed.ovrExact,
      paceExact = dto.paceExact ?: seed.paceExact,
      shootingExact = dto.shootingExact ?: seed.shootingExact,
      passingExact = dto.passingExact ?: seed.passingExact,
      defendingExact = dto.defendingExact ?: seed.defendingExact,
      physicalExact = dto.physicalExact ?: seed.physicalExact,
      dribblingExact = dto.dribblingExact ?: seed.dribblingExact,
      goalkeepingExact = dto.goalkeepingExact ?: seed.goalkeepingExact,
      ballControl = dto.ballControl ?: seed.ballControl,
      stamina = dto.stamina ?: seed.stamina,
      tackling = dto.tackling ?: seed.tackling,
      positioning = dto.positioning ?: seed.positioning,
      reactions = dto.reactions ?: seed.reactions,
      talentRating = if (dto.talentRating > 0) dto.talentRating else seed.talentRating,
      potentialOvr = if (dto.potentialOvr > 0) dto.potentialOvr else seed.potentialOvr,
      diamondPrice = if (dto.diamondPrice > 0) dto.diamondPrice else seed.diamondPrice,
      salaryTokens = if (dto.salaryTokens > 0L) dto.salaryTokens else seed.salaryTokens,
      popularityScore = if (keepLiveProgress) dto.popularityScore else seed.popularityScore,
      marketValueMin = if (keepLiveProgress) dto.marketValueMin else seed.marketValueMin,
      marketValueMax = if (keepLiveProgress) dto.marketValueMax else seed.marketValueMax,
    )
  }
}
