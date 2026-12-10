package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

const val REALM_FCM_GLOBAL = "fcm_global"

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String, val isOffline: Boolean = false) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
  @DocumentId val id: String = "",
  val uid: String = "",
  val displayName: String = "",
  val normalizedUsername: String = "",
  val publicId: String = "",
  val needsPersianName: Boolean = false,
  val joinedJalali: String = "",
  val privateEmail: String? = null,
  val privacyShowClubStats: Boolean = true,
  val privacyAllowFriendRequests: Boolean = true,
  val avatarUrl: String? = null,
  val activeDeviceId: String = "",
  val activeDeviceLabel: String? = null,
  val role: String = "manager",
  val temporarilyDisabled: Boolean = false,
  val banned: Boolean = false,
  val bannedReason: String? = null,
  val fcTokenBalance: Long = 10000L,
  val diamondBalance: Long = 5L,
  val chatMutedUntilMs: Long = 0L,
  val lastDailyPackAtMs: Long = 0L,
  val careerMatches: Int = 0,
  val careerWins: Int = 0,
  val careerDraws: Int = 0,
  val careerLosses: Int = 0,
  val careerTitles: Int = 0,
  val globalRankScore: Int = 0,
  val clubId: String? = null,
  val clubNameFa: String? = null,
  val leagueCode: String? = null,
  val tutorialCompleted: Boolean = false,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "displayName" to displayName,
      "normalizedUsername" to normalizedUsername,
      "publicId" to publicId,
      "needsPersianName" to needsPersianName,
      "joinedJalali" to joinedJalali,
      "privateEmail" to privateEmail,
      "privacyShowClubStats" to privacyShowClubStats,
      "privacyAllowFriendRequests" to privacyAllowFriendRequests,
      "avatarUrl" to avatarUrl,
      "activeDeviceId" to activeDeviceId,
      "activeDeviceLabel" to activeDeviceLabel,
      "role" to role,
      "temporarilyDisabled" to temporarilyDisabled,
      "banned" to banned,
      "bannedReason" to bannedReason,
      "fcTokenBalance" to fcTokenBalance,
      "diamondBalance" to diamondBalance,
      "chatMutedUntilMs" to chatMutedUntilMs,
      "lastDailyPackAtMs" to lastDailyPackAtMs,
      "careerMatches" to careerMatches,
      "careerWins" to careerWins,
      "careerDraws" to careerDraws,
      "careerLosses" to careerLosses,
      "careerTitles" to careerTitles,
      "globalRankScore" to globalRankScore,
      "clubId" to clubId,
      "clubNameFa" to clubNameFa,
      "leagueCode" to leagueCode,
      "tutorialCompleted" to tutorialCompleted,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class LoginHistoryDto(
  @DocumentId val id: String = "",
  val uid: String = "",
  val deviceId: String = "",
  val deviceLabel: String = "",
  val status: String = "active",
  val jalaliDate: String = "",
  val iranTime: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerEntryDto(
  @DocumentId val id: String = "",
  val uid: String = "",
  val delta: Long = 0L,
  val balanceAfter: Long = 0L,
  val category: String = "",
  val descriptionFa: String = "",
  val jalaliDate: String = "",
  val currencyType: String = "coin",
  val entryType: String = if (delta >= 0L) "income" else "expense",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SeasonDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val seasonNumber: Int = 1,
  val status: String = "active",
  val transferWindow: String = "opening",
  val startedAtMs: Long = 0L,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppStatusConfigDto(
  @DocumentId val id: String = "maintenance",
  val maintenanceEnabled: Boolean = false,
  val minRequiredVersionCode: Int = 1,
  val messageFa: String = "",
  val updateUrl: String = "https://myket.ir/app/ir.aliibnabitalib.schoolapp",
  val updatedByUid: String = "",
  val updatedAt: Timestamp? = null,
) {
  fun isVersionBlocked(currentVersionCode: Int): Boolean =
    maintenanceEnabled && currentVersionCode < minRequiredVersionCode
}

@Keep
@IgnoreExtraProperties
data class LeagueDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val code: String = "",
  val nameFa: String = "",
  val nameOriginal: String = "",
  val countryFa: String = "",
  val qualityTier: Double = 1.0,
  val capacity: Int = 14,
  val minActiveUsers: Int = 11,
  val active: Boolean = false,
  val realUsersCount: Int = 0,
  val lastCheckedAtMs: Long = 0L,
  val seasonFinished: Boolean = false,
  val drawStartedAtMs: Long = 0L,
  val drawRevealAtMs: Long = 0L,
  val currentSeasonNumber: Int = 1,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ClubDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val leagueCode: String = "",
  val nameFa: String = "",
  val nameOriginal: String = "",
  val shortCode: String = "",
  val membershipVerified: Boolean = true,
  val verificationNote: String? = null,
  val ownerUid: String = "",
  val ownerName: String = "",
  val stadiumName: String = "",
  val stadiumLevel: Int = 1,
  val stadiumCapacity: Int = 15000,
  val facilityLevel: Int = 1,
  val academyLevel: Int = 1,
  val trainingClubLevel: Int = 1,
  val activeCoachId: String? = null,
  val ownedCoachIds: List<String>? = null,
  val seasonSalariesPaidAtMs: Long = 0L,
  val fansCount: Int = 10000,
  val fansMood: Int = 70,
  val winStreak: Int = 0,
  val lossStreak: Int = 0,
  val played: Int = 0,
  val wins: Int = 0,
  val draws: Int = 0,
  val losses: Int = 0,
  val gf: Int = 0,
  val ga: Int = 0,
  val pts: Int = 0,
  val trophiesCount: Int = 0,
  val honorsSummary: String? = null,
  val defaultFormation: String = "4-3-3",
  val defaultTactic: String = "balanced",
  val defaultStrategy: String = "balanced",
  val defaultLineupIds: List<String>? = null,
  val defaultBenchIds: List<String>? = null,
  val defaultPenaltyTakerId: String? = null,
  val defaultFreeKickTakerId: String? = null,
  val updatedAt: Timestamp? = null,
) {
  val goalDifference: Int get() = gf - ga
}

@Keep
@IgnoreExtraProperties
data class PlayerDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val clubId: String = "",
  val clubNameFa: String? = null,
  val leagueCode: String? = null,
  val nameFa: String = "",
  val nameOriginal: String = "",
  val age: Int = 22,
  val nationalityFa: String = "",
  val primaryPosition: String = "MF",
  val detailedPosition: String = "",
  val preferredFootFa: String = "راست",
  val shirtNumber: Int = JerseyNumberEngine.UNASSIGNED_JERSEY_NUMBER,
  val ovr: Int = 70,
  val ovrExact: Double? = null,
  val pace: Int = 70,
  val shooting: Int = 70,
  val passing: Int = 70,
  val defending: Int = 70,
  val physical: Int = 70,
  val dribbling: Int = 70,
  val goalkeeping: Int = 15,
  val paceExact: Double? = null,
  val shootingExact: Double? = null,
  val passingExact: Double? = null,
  val defendingExact: Double? = null,
  val physicalExact: Double? = null,
  val dribblingExact: Double? = null,
  val goalkeepingExact: Double? = null,
  val ballControl: Double? = null,
  val stamina: Double? = null,
  val tackling: Double? = null,
  val positioning: Double? = null,
  val reactions: Double? = null,
  val talentRating: Int = 75,
  val potentialOvr: Int = 78,
  val diamondPrice: Int = 0,
  val salaryTokens: Long = 120L,
  val seasonProgressApplied: Int = 0,
  val popularityScore: Int = 58,
  val goalsCount: Int = 0,
  val assistsCount: Int = 0,
  val verificationStatus: String = "unverified",
  val injuryStatus: String = "healthy",
  val injuryMatchesRemaining: Int = 0,
  val energy: Int = 100,
  val trainingGrowthUsed: Int = 0,
  val trainingGrowthCap: Int = 5,
  val contractYears: Int = 2,
  val contractExpiresAtMs: Long = 0L,
  val freeAgent: Boolean = false,
  val createdByAdmin: Boolean = false,
  val retired: Boolean = false,
  val onTransferList: Boolean = false,
  val listedPrice: Long? = null,
  val listedCurrencyType: String? = null,
  val listedDiamondPrice: Int? = null,
  val marketValueMin: Long = 1000L,
  val marketValueMax: Long = 3000L,
  val resaleLockedWindow: String? = null,
  val updatedAt: Timestamp? = null,
) {
  val verified: Boolean get() = verificationStatus == "verified"
  val effectiveShirtNumber: Int? get() = JerseyNumberEngine.effectiveShirtNumber(this)
  val effectiveDetailedPosition: String
    get() = detailedPosition.ifBlank {
      when (primaryPosition) {
        "GK" -> "GK"
        "DF" -> "CB"
        "MF" -> "CM"
        else -> "ST"
      }
    }
  val effectiveOvrExact: Double get() = ovrExact ?: ovr.toDouble()
  val effectivePace: Double get() = paceExact ?: pace.toDouble()
  val effectiveShooting: Double get() = shootingExact ?: shooting.toDouble()
  val effectivePassing: Double get() = passingExact ?: passing.toDouble()
  val effectiveDefending: Double get() = defendingExact ?: defending.toDouble()
  val effectivePhysical: Double get() = physicalExact ?: physical.toDouble()
  val effectiveDribbling: Double get() = dribblingExact ?: dribbling.toDouble()
  val effectiveGoalkeeping: Double get() = goalkeepingExact ?: goalkeeping.toDouble()
  val effectiveBallControl: Double get() = ballControl ?: ((effectiveDribbling + effectivePassing) * 0.5)
  val effectiveStamina: Double get() = stamina ?: ((effectivePhysical * 0.65) + (effectivePace * 0.35))
  val effectiveTackling: Double get() = tackling ?: effectiveDefending
  val effectivePositioning: Double
    get() = positioning ?: when (primaryPosition) {
      "GK" -> (effectiveGoalkeeping * 0.8 + effectivePassing * 0.2)
      "DF" -> (effectiveDefending * 0.85 + effectivePhysical * 0.15)
      "FW" -> (effectiveShooting * 0.75 + effectiveDribbling * 0.25)
      else -> (effectivePassing * 0.7 + effectiveDribbling * 0.3)
    }
  val effectiveReactions: Double
    get() = reactions ?: if (primaryPosition == "GK") effectiveGoalkeeping else ((ovr.toDouble() + effectivePace) * 0.5)

  val fameTierTitleFa: String
    get() = when {
      ovr >= 86 || popularityScore >= 85 -> "فوق‌ستاره جهانی"
      ovr >= 80 || popularityScore >= 72 -> "ستاره شناخته‌شده"
      ovr >= 74 || popularityScore >= 60 -> "بازیکن مطرح لیگ"
      else -> "بازیکن مستعد"
    }
  val positionTitleFa: String
    get() = when (primaryPosition) {
      "GK" -> "دروازه‌بان"
      "DF" -> "مدافع"
      "MF" -> "هافبک"
      "FW" -> "مهاجم"
      else -> primaryPosition
    }
}

@Keep
@IgnoreExtraProperties
data class CoachDto(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val clubId: String = "",
  val catalogCoachId: String = "",
  val nameFa: String = "",
  val nationalityType: String = "iranian",
  val qualityTier: String = "low",
  val ovr: Int = 52,
  val specialty: String = "offensive",
  val priceCoin: Long = 8000L,
  val priceDiamond: Int = 0,
  val assistant: Boolean = false,
  val active: Boolean = true,
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TrainingLogDto(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val clubId: String = "",
  val playerId: String = "",
  val playerName: String = "",
  val attributeTrained: String = "",
  val delta: Double = 0.15,
  val costTokens: Long = 0L,
  val programKey: String = "tactical_vision",
  val coachId: String = "",
  val clubLevel: Int = 1,
  val jalaliDate: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val seasonNumber: Int = 1,
  val leagueCode: String? = null,
  val matchType: String = "league",
  val cupStage: String? = null,
  val roundNumber: Int = 1,
  val homeClubId: String = "",
  val awayClubId: String = "",
  val homeClubName: String = "",
  val awayClubName: String = "",
  val homeOwnerUid: String = "",
  val awayOwnerUid: String = "",
  val scheduledAtMs: Long = 0L,
  val kickoffJalali: String = "",
  val kickoffIrst: String = "۱۶:۰۰",
  val status: String = "scheduled",
  val computedAtMs: Long? = null,
  val revealAtMs: Long? = null,
  val homeScore: Int? = null,
  val awayScore: Int? = null,
  val penaltyHomeScore: Int? = null,
  val penaltyAwayScore: Int? = null,
  val homeFormation: String? = "4-3-3",
  val homeTactic: String? = "balanced",
  val homeStrategy: String? = "balanced",
  val awayFormation: String? = "4-3-3",
  val awayTactic: String? = "balanced",
  val awayStrategy: String? = "balanced",
  val homeLineupIds: List<String>? = null,
  val awayLineupIds: List<String>? = null,
  val homeBenchIds: List<String>? = null,
  val awayBenchIds: List<String>? = null,
  val homePenaltyTakerId: String? = null,
  val homeFreeKickTakerId: String? = null,
  val awayPenaltyTakerId: String? = null,
  val awayFreeKickTakerId: String? = null,
  val scorerPlayerIds: List<String>? = null,
  val assistPlayerIds: List<String>? = null,
  val scorerNames: List<String>? = null,
  val assistNames: List<String>? = null,
  val reportSummary: String? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransferOfferDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val buyerClubId: String = "",
  val buyerClubName: String = "",
  val buyerOwnerUid: String = "",
  val sellerClubId: String = "",
  val sellerClubName: String = "",
  val sellerOwnerUid: String = "",
  val playerId: String = "",
  val playerName: String = "",
  val swapPlayerId: String? = null,
  val swapPlayerName: String? = null,
  val offerType: String = "buy",
  val offeredAmount: Long = 0L,
  val currencyType: String = "coin",
  val diamondAmount: Int = 0,
  val buyerFeePaid: Long = 0L,
  val sellerFeePaid: Long = 0L,
  val loanDurationDays: Int? = null,
  val loanBuyoutAmount: Long? = null,
  val windowCode: String = "S1_W1",
  val status: String = "pending",
  val buyerNotifiedAck: Boolean = false,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EconomyConfigDto(
  @DocumentId val id: String = "default",
  val realm: String = REALM_FCM_GLOBAL,
  val trainingCost: Long = 250L,
  val energyDrinkCost: Long = 150L,
  val coachHireCost: Long = 1200L,
  val assistantHireCost: Long = 900L,
  val stadiumUpgradeBase: Long = 2500L,
  val facilityUpgradeBase: Long = 2000L,
  val academyUpgradeBase: Long = 1800L,
  val contract1y: Long = 300L,
  val contract2y: Long = 550L,
  val contract3y: Long = 800L,
  val contract4y: Long = 1050L,
  val contract5y: Long = 1300L,
  val winReward: Long = 600L,
  val drawReward: Long = 250L,
  val leagueChampionReward: Long = 8000L,
  val knockoutChampionReward: Long = 10000L,
  val friendlyCostMin: Long = 100L,
  val friendlyCostMax: Long = 1000L,
  val friendlyWinReward: Long = 350L,
  val dailyFreePackTokens: Long = 150L,
  val earlyLoanRecallFeePct: Int = 25,
  val updatedAt: Timestamp? = null,
) {
  fun contractCost(years: Int): Long =
    when (years) {
      1 -> contract1y
      2 -> contract2y
      3 -> contract3y
      4 -> contract4y
      else -> contract5y
    }

  fun toWriteMap(): Map<String, Any> =
    mapOf(
      "realm" to realm,
      "trainingCost" to trainingCost,
      "energyDrinkCost" to energyDrinkCost,
      "coachHireCost" to coachHireCost,
      "assistantHireCost" to assistantHireCost,
      "stadiumUpgradeBase" to stadiumUpgradeBase,
      "facilityUpgradeBase" to facilityUpgradeBase,
      "academyUpgradeBase" to academyUpgradeBase,
      "contract1y" to contract1y,
      "contract2y" to contract2y,
      "contract3y" to contract3y,
      "contract4y" to contract4y,
      "contract5y" to contract5y,
      "winReward" to winReward,
      "drawReward" to drawReward,
      "leagueChampionReward" to leagueChampionReward,
      "knockoutChampionReward" to knockoutChampionReward,
      "friendlyCostMin" to friendlyCostMin,
      "friendlyCostMax" to friendlyCostMax,
      "friendlyWinReward" to friendlyWinReward,
      "dailyFreePackTokens" to dailyFreePackTokens,
      "earlyLoanRecallFeePct" to earlyLoanRecallFeePct,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}
