package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CoachPublicDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val uid: String = "",
  val displayName: String = "",
  val normalizedUsername: String = "",
  val publicId: String = "",
  val joinedJalali: String = "",
  val privacyShowClubStats: Boolean = true,
  val privacyAllowFriendRequests: Boolean = true,
  val avatarUrl: String? = null,
  val clubId: String? = null,
  val clubNameFa: String? = null,
  val leagueCode: String? = null,
  val careerMatches: Int = 0,
  val careerWins: Int = 0,
  val careerDraws: Int = 0,
  val careerLosses: Int = 0,
  val careerTitles: Int = 0,
  val globalRankScore: Int = 0,
  val lookingForClub: Boolean = true,
  val banned: Boolean = false,
  val updatedAt: Timestamp? = null,
) {
  fun toWriteMap(): Map<String, Any> =
    mapOf(
      "realm" to realm,
      "uid" to uid,
      "displayName" to displayName,
      "normalizedUsername" to normalizedUsername,
      "publicId" to publicId,
      "joinedJalali" to joinedJalali,
      "privacyShowClubStats" to privacyShowClubStats,
      "privacyAllowFriendRequests" to privacyAllowFriendRequests,
      "avatarUrl" to avatarUrl,
      "clubId" to clubId,
      "clubNameFa" to clubNameFa,
      "leagueCode" to leagueCode,
      "careerMatches" to careerMatches,
      "careerWins" to careerWins,
      "careerDraws" to careerDraws,
      "careerLosses" to careerLosses,
      "careerTitles" to careerTitles,
      "globalRankScore" to globalRankScore,
      "lookingForClub" to lookingForClub,
      "banned" to banned,
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class FriendlyRequestDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val fromClubId: String = "",
  val fromClubName: String = "",
  val fromOwnerUid: String = "",
  val fromOwnerName: String = "",
  val toClubId: String = "",
  val toClubName: String = "",
  val toOwnerUid: String = "",
  val toOwnerName: String = "",
  val offeredFee: Long = 100L,
  val status: String = "pending",
  val matchId: String? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LoanDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val playerId: String = "",
  val playerName: String = "",
  val ownerClubId: String = "",
  val ownerClubName: String = "",
  val ownerUid: String = "",
  val borrowerClubId: String = "",
  val borrowerClubName: String = "",
  val borrowerUid: String = "",
  val loanFee: Long = 0L,
  val buyoutAmount: Long? = null,
  val earlyRecallFeePct: Int = 25,
  val endsAtMs: Long = 0L,
  val status: String = "active",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransferHistoryDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val playerId: String = "",
  val playerName: String = "",
  val fromClubName: String = "",
  val toClubName: String = "",
  val transferType: String = "buy",
  val jalaliDate: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NewsItemDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val newsType: String = "club",
  val importance: String = "normal",
  val eventKey: String? = null,
  val leagueCode: String? = null,
  val clubId: String? = null,
  val fromClubId: String? = null,
  val fromClubName: String? = null,
  val toClubId: String? = null,
  val toClubName: String? = null,
  val playerId: String? = null,
  val playerName: String? = null,
  val transferAmount: Long? = null,
  val transferCurrency: String? = null,
  val titleFa: String = "",
  val body: String = "",
  val sourceName: String = "",
  val sourceUrl: String? = null,
  val publishedJalali: String = "",
  val publishedAtMs: Long = 0L,
  val likesCount: Int = 0,
  val authorUid: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NewsCommentDto(
  @DocumentId val id: String = "",
  val newsId: String = "",
  val authorUid: String = "",
  val authorName: String = "",
  val body: String = "",
  val jalaliDate: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDto(
  @DocumentId val id: String = "",
  val realm: String = REALM_FCM_GLOBAL,
  val senderUid: String = "",
  val senderName: String = "",
  val body: String = "",
  val jalaliDate: String = "",
  val iranTime: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateThreadDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val participantNames: List<String> = emptyList(),
  val lastMessage: String = "",
  val lastSenderUid: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateMessageDto(
  @DocumentId val id: String = "",
  val threadId: String = "",
  val participantUids: List<String> = emptyList(),
  val senderUid: String = "",
  val senderName: String = "",
  val body: String = "",
  val jalaliDate: String = "",
  val iranTime: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SocialRelationDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val actorUid: String = "",
  val targetUid: String = "",
  val targetName: String = "",
  val relationType: String = "friend_request",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CoachingOfferDto(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val clubId: String = "",
  val clubNameFa: String = "",
  val fromOwnerUid: String = "",
  val targetUserId: String = "",
  val status: String = "pending",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)
