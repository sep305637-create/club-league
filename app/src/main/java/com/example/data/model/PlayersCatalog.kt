package com.example.data.model

import com.google.firebase.firestore.FieldValue

internal data class RawPlayerEntry(
  val slot: Int,
  val pos: String,
  val nameOriginal: String,
  val ovr: Int,
  val age: Int,
  val detailedPos: String = "",
)

internal data class RawClubRoster(
  val clubId: String,
  val clubNameFa: String,
  val leagueCode: String,
  val entries: List<RawPlayerEntry>,
)

data class PlayerSeedRecord(
  val id: String,
  val clubId: String,
  val clubNameFa: String,
  val leagueCode: String,
  val nameFa: String,
  val nameOriginal: String,
  val age: Int,
  val nationalityFa: String,
  val primaryPosition: String,
  val detailedPosition: String,
  val shirtNumber: Int,
  val ovr: Int,
  val ovrExact: Double,
  val pace: Int,
  val shooting: Int,
  val passing: Int,
  val defending: Int,
  val physical: Int,
  val dribbling: Int,
  val goalkeeping: Int,
  val paceExact: Double,
  val shootingExact: Double,
  val passingExact: Double,
  val defendingExact: Double,
  val physicalExact: Double,
  val dribblingExact: Double,
  val goalkeepingExact: Double,
  val ballControl: Double,
  val stamina: Double,
  val tackling: Double,
  val positioning: Double,
  val reactions: Double,
  val talentRating: Int,
  val potentialOvr: Int,
  val diamondPrice: Int,
  val salaryTokens: Long,
  val popularityScore: Int,
  val marketValueMin: Long,
  val marketValueMax: Long,
  val freeAgent: Boolean = false,
) {
  fun toFirestoreMap(nowMs: Long): Map<String, Any> {
    val contractYears = if (freeAgent) 0 else if (age >= 32) 1 else if (age >= 29) 2 else 3
    val expiresAtMs = if (freeAgent) 0L else nowMs + contractYears.toLong() * 14L * 86_400_000L
    return mapOf(
      "realm" to REALM_FCM_GLOBAL,
      "clubId" to clubId,
      "clubNameFa" to clubNameFa,
      "leagueCode" to leagueCode,
      "nameFa" to nameFa,
      "nameOriginal" to nameOriginal,
      "age" to age,
      "nationalityFa" to nationalityFa,
      "primaryPosition" to primaryPosition,
      "detailedPosition" to detailedPosition,
      "shirtNumber" to shirtNumber,
      "ovr" to ovr,
      "ovrExact" to ovrExact,
      "pace" to pace,
      "shooting" to shooting,
      "passing" to passing,
      "defending" to defending,
      "physical" to physical,
      "dribbling" to dribbling,
      "goalkeeping" to goalkeeping,
      "paceExact" to paceExact,
      "shootingExact" to shootingExact,
      "passingExact" to passingExact,
      "defendingExact" to defendingExact,
      "physicalExact" to physicalExact,
      "dribblingExact" to dribblingExact,
      "goalkeepingExact" to goalkeepingExact,
      "ballControl" to ballControl,
      "stamina" to stamina,
      "tackling" to tackling,
      "positioning" to positioning,
      "reactions" to reactions,
      "talentRating" to talentRating,
      "potentialOvr" to potentialOvr,
      "diamondPrice" to diamondPrice,
      "salaryTokens" to salaryTokens,
      "seasonProgressApplied" to 0,
      "popularityScore" to popularityScore,
      "goalsCount" to 0,
      "assistsCount" to 0,
      "verificationStatus" to "verified",
      "injuryStatus" to "healthy",
      "injuryMatchesRemaining" to 0,
      "energy" to 96,
      "trainingGrowthUsed" to 0,
      "trainingGrowthCap" to 5,
      "contractYears" to contractYears,
      "contractExpiresAtMs" to expiresAtMs,
      "freeAgent" to freeAgent,
      "retired" to false,
      "onTransferList" to false,
      "marketValueMin" to marketValueMin,
      "marketValueMax" to marketValueMax.coerceAtMost(500_000L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }

  fun toPlayerDto(): PlayerDto = PlayerDto(
    id = id,
    realm = REALM_FCM_GLOBAL,
    clubId = clubId,
    clubNameFa = clubNameFa,
    leagueCode = leagueCode,
    nameFa = nameFa,
    nameOriginal = nameOriginal,
    age = age,
    nationalityFa = nationalityFa,
    primaryPosition = primaryPosition,
    detailedPosition = detailedPosition,
    shirtNumber = shirtNumber,
    ovr = ovr,
    ovrExact = ovrExact,
    pace = pace,
    shooting = shooting,
    passing = passing,
    defending = defending,
    physical = physical,
    dribbling = dribbling,
    goalkeeping = goalkeeping,
    paceExact = paceExact,
    shootingExact = shootingExact,
    passingExact = passingExact,
    defendingExact = defendingExact,
    physicalExact = physicalExact,
    dribblingExact = dribblingExact,
    goalkeepingExact = goalkeepingExact,
    ballControl = ballControl,
    stamina = stamina,
    tackling = tackling,
    positioning = positioning,
    reactions = reactions,
    talentRating = talentRating,
    potentialOvr = potentialOvr,
    diamondPrice = diamondPrice,
    salaryTokens = salaryTokens,
    popularityScore = popularityScore,
    verificationStatus = "verified",
    energy = 96,
    freeAgent = freeAgent,
    marketValueMin = marketValueMin,
    marketValueMax = marketValueMax.coerceAtMost(500_000L),
  )
}

object PlayersCatalog {
  private val leagueTierMap: Map<String, Double> by lazy {
    LeaguesCatalog.LEAGUES.associate { it.code to it.qualityTier }
  }

  private fun buildClubRecord(roster: RawClubRoster, entry: RawPlayerEntry): PlayerSeedRecord {
    val slotPadded = entry.slot.toString().padStart(2, '0')
    val nat = when (roster.leagueCode) {
      "pgpl" -> "ایران / بین‌المللی"
      "spl" -> "عربستان / بین‌المللی"
      else -> "بین‌المللی"
    }
    return PlayerAttributeBuilder.buildRecord(
      id = "pl_${roster.clubId}_$slotPadded",
      clubId = roster.clubId,
      clubNameFa = roster.clubNameFa,
      leagueCode = roster.leagueCode,
      nameFa = entry.nameOriginal,
      nameOriginal = entry.nameOriginal,
      primaryPos = entry.pos,
      detailedPos = PlayerAttributeBuilder.inferDetailedPosition(entry.pos, entry.slot, entry.detailedPos),
      slot = entry.slot,
      targetOvr = entry.ovr,
      age = entry.age,
      nationalityFa = nat,
      freeAgent = false,
      leagueTierMap = leagueTierMap,
    )
  }

  internal val ALL_ROSTERS: List<RawClubRoster> by lazy {
    PLAYERS_EPL + PLAYERS_LALIGA + PLAYERS_SERIEA + PLAYERS_LIGUE1 + PLAYERS_PGPL + PLAYERS_SPL + PLAYERS_BUNDESLIGA
  }

  val ALL_FREE_AGENTS: List<PlayerSeedRecord> by lazy {
    FREE_AGENT_SEEDS.map { fa ->
      val slotPadded = fa.slot.toString().padStart(2, '0')
      PlayerAttributeBuilder.buildRecord(
        id = "pl_fa_$slotPadded",
        clubId = "",
        clubNameFa = "بازیکن آزاد",
        leagueCode = "free_agent",
        nameFa = fa.nameFa,
        nameOriginal = fa.nameOriginal,
        primaryPos = fa.pos,
        detailedPos = fa.detailedPos,
        slot = fa.slot,
        targetOvr = fa.ovr,
        age = fa.age,
        nationalityFa = fa.nationalityFa,
        freeAgent = true,
        leagueTierMap = leagueTierMap,
      )
    }
  }

  val ALL_CLUB_PLAYERS: List<PlayerSeedRecord> by lazy {
    val seenNames = HashSet<String>()
    ALL_FREE_AGENTS.forEach { seenNames += PlayerAttributeBuilder.normalizeName(it.nameOriginal) }
    val result = arrayListOf<PlayerSeedRecord>()
    for (roster in ALL_ROSTERS) {
      val clubRecords = arrayListOf<PlayerSeedRecord>()
      for (entry in roster.entries) {
        val norm = PlayerAttributeBuilder.normalizeName(entry.nameOriginal)
        if (seenNames.add(norm)) {
          clubRecords += buildClubRecord(roster, entry)
        }
      }
      result += JerseyNumberEngine.assignUniqueCatalogNumbers(clubRecords)
    }
    result
  }

  val ALL_PLAYERS: List<PlayerSeedRecord> by lazy {
    ALL_CLUB_PLAYERS + ALL_FREE_AGENTS
  }

  private val playersById: Map<String, PlayerSeedRecord> by lazy {
    ALL_PLAYERS.associateBy { it.id }
  }

  fun findById(id: String): PlayerSeedRecord? = playersById[id]

  fun playersForClub(clubId: String): List<PlayerSeedRecord> =
    ALL_CLUB_PLAYERS.filter { it.clubId == clubId }
}
