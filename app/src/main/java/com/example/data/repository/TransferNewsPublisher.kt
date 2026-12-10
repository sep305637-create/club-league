package com.example.data.repository

import com.example.data.model.*
import com.example.util.JalaliCalendar
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

internal object TransferNewsPublisher {
  suspend fun publishAutomatedTransferNews(
    db: FirebaseFirestore,
    newsId: String,
    authorUid: String,
    player: PlayerDto,
    sellerClub: ClubDto?,
    buyerClub: ClubDto?,
    fromClubId: String,
    fromClubName: String,
    toClubId: String,
    toClubName: String,
    amountVal: Long,
    currencyType: String,
    headlinePrefix: String,
    bodyText: String,
    leagueCode: String?,
    allClubs: List<ClubDto>,
  ) {
    val isDiamond = currencyType == "diamond"
    val importance = NewsAndAwardsEngine.evaluateTransferImportance(
      player = player,
      sellerClub = sellerClub,
      buyerClub = buyerClub,
      allClubs = allClubs,
      offeredCoins = if (isDiamond) 0L else amountVal,
      offeredDiamonds = if (isDiamond) amountVal.toInt() else 0,
    )
    val newsRef = db.collection("news").document(newsId)
    runCatching {
      db.runTransaction { tx ->
        if (tx.get(newsRef).exists()) return@runTransaction
        val headline = if (importance == "important") "انتقال بزرگ | ${player.nameFa}" else "$headlinePrefix | ${player.nameFa}"
        val payload = mutableMapOf<String, Any>(
          "realm" to REALM_FCM_GLOBAL,
          "newsType" to "transfer",
          "importance" to importance,
          "eventKey" to newsId,
          "clubId" to toClubId,
          "fromClubId" to fromClubId,
          "fromClubName" to fromClubName,
          "toClubId" to toClubId,
          "toClubName" to toClubName,
          "playerId" to player.id,
          "playerName" to player.nameFa,
          "transferAmount" to amountVal,
          "transferCurrency" to currencyType,
          "titleFa" to headline,
          "body" to bodyText,
          "sourceName" to "خبرگزاری رسمی کلاب لیگ",
          "publishedJalali" to JalaliCalendar.todayJalaliSlash(),
          "publishedAtMs" to System.currentTimeMillis(),
          "likesCount" to 0,
          "authorUid" to authorUid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!leagueCode.isNullOrBlank()) payload["leagueCode"] = leagueCode
        tx.set(newsRef, payload)
      }.await()
    }
  }
}
