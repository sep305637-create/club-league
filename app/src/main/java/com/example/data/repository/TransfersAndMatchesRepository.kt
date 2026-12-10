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
import com.google.firebase.firestore.FirebaseFirestoreException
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
import kotlinx.coroutines.tasks.await
import java.util.UUID

class TransfersAndMatchesRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val economyRepo: TrainingAndEconomyRepository,
) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با حساب گوگل وارد شوید.")

  private fun <T> safeSnapshots(path: String, uid: String, block: () -> Flow<T>): Flow<T> = flow {
    emitAll(
      block().catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        val toLog = fsErr ?: (err as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
          handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw err
      }
    )
  }.flowOn(Dispatchers.Default)

  fun observeMyTransferOffers(uid: String): Flow<List<TransferOfferDto>> =
    safeSnapshots("transfer_offers", uid) {
      db.collection("transfer_offers").whereArrayContains("participantUids", uid).snapshots().map { qs ->
        qs.toObjects(TransferOfferDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  fun observeMyLoans(uid: String): Flow<List<LoanDto>> =
    safeSnapshots("loans", uid) {
      db.collection("loans").whereArrayContains("participantUids", uid).snapshots().map { qs ->
        qs.toObjects(LoanDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }

  fun observeTransferHistory(): Flow<List<TransferHistoryDto>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    return safeSnapshots("transfer_history", uid) {
      db.collection("transfer_history").whereEqualTo("realm", REALM_FCM_GLOBAL).snapshots().map { qs ->
        qs.toObjects(TransferHistoryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
    }
  }

  suspend fun buyPlayerDirect(
    buyerClub: ClubDto,
    player: PlayerDto,
    useDiamonds: Boolean,
    allClubs: List<ClubDto> = emptyList(),
  ): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val playerRef = db.collection("players").document(player.id)
    val histId = "th_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    val histRef = db.collection("transfer_history").document(histId)
    val newsId = NewsAndAwardsEngine.buildTransferNewsDocId("direct_${player.id}_$histId")

    return try {
      val buyerSquadRefs = TransferJerseyHelper.fetchClubPlayerRefs(db, buyerClub.id)
      val resultTuple = db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val freshPlayer = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("بازیکن یافت نشد.")
        if (freshPlayer.clubId == buyerClub.id) throw IllegalStateException("این بازیکن هم‌اکنون در باشگاه شما حضور دارد.")
        val sellerClub = if (!freshPlayer.freeAgent && freshPlayer.clubId.isNotBlank()) {
          tx.get(db.collection("clubs").document(freshPlayer.clubId)).toObject(ClubDto::class.java)
        } else null
        if (sellerClub != null && sellerClub.ownerUid.isNotBlank()) {
          throw IllegalStateException("این بازیکن متعلق به مربی دیگر است؛ از دکمه «ارسال پیشنهاد» استفاده کنید.")
        }
        val assignedShirt = TransferJerseyHelper.resolveInTransaction(tx, buyerSquadRefs, freshPlayer)

        val tier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == (freshPlayer.leagueCode ?: buyerClub.leagueCode) }?.qualityTier ?: 0.90
        val coinRange = TrainingAndValuationEngine.computeSellCoinRange(freshPlayer, tier)
        val coinPrice = if (freshPlayer.freeAgent) coinRange.start
        else (freshPlayer.listedPrice ?: ((coinRange.start + coinRange.endInclusive) / 2L)).coerceIn(coinRange.start, coinRange.endInclusive)

        val diamondRange = TrainingAndValuationEngine.computeSellDiamondRange(freshPlayer, tier)
        val diamondCost = maxOf(
          freshPlayer.listedDiamondPrice ?: 0,
          freshPlayer.diamondPrice,
          player.diamondPrice,
        )

        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (useDiamonds) {
          if (diamondCost <= 0 || diamondRange.first <= 0) throw IllegalStateException("این بازیکن تنها با FC Coin قابل خرید است.")
          if (!isAdmin && user.diamondBalance < diamondCost) throw IllegalStateException("موجودی الماس (${user.diamondBalance}) برای خرید کافی نیست.")
          val nextDiamonds = AdminAccessPolicy.effectiveDiamondsAfterSpend(user.diamondBalance, diamondCost.toLong(), isAdmin)
          tx.update(userRef, mapOf("diamondBalance" to nextDiamonds, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, -diamondCost.toLong(), nextDiamonds, "transfer", "خرید ویژه ${freshPlayer.nameFa} با الماس", "diamond", "expense")
        } else {
          if (!isAdmin && user.fcTokenBalance < coinPrice) throw IllegalStateException("موجودی FC Coin برای خرید ($coinPrice) کافی نیست.")
          val nextCoins = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, coinPrice, isAdmin)
          tx.update(userRef, mapOf("fcTokenBalance" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, -coinPrice, nextCoins, "transfer", "خرید ${freshPlayer.nameFa} با سکه", "coin", "expense")
        }

        tx.update(
          playerRef,
          mapOf(
            "clubId" to buyerClub.id,
            "clubNameFa" to buyerClub.nameFa,
            "leagueCode" to buyerClub.leagueCode,
            "shirtNumber" to assignedShirt,
            "freeAgent" to false,
            "onTransferList" to false,
            "listedPrice" to FieldValue.delete(),
            "listedCurrencyType" to FieldValue.delete(),
            "listedDiamondPrice" to FieldValue.delete(),
            "contractYears" to 3,
            "contractExpiresAtMs" to (System.currentTimeMillis() + 90L * 86_400_000L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        val fromClubLabel = sellerClub?.nameFa ?: freshPlayer.clubNameFa ?: if (freshPlayer.freeAgent) "بازیکن آزاد" else "باشگاه مبدا"
        tx.set(
          histRef,
          mapOf(
            "realm" to REALM_FCM_GLOBAL,
            "playerId" to freshPlayer.id,
            "playerName" to freshPlayer.nameFa,
            "fromClubName" to fromClubLabel,
            "toClubName" to buyerClub.nameFa,
            "transferType" to if (useDiamonds) "diamond_buyout" else if (freshPlayer.freeAgent) "free_agent" else "buy",
            "jalaliDate" to JalaliCalendar.todayJalaliSlash(),
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        Triple(freshPlayer, sellerClub, if (useDiamonds) diamondCost.toLong() to "diamond" else coinPrice to "coin")
      }.await()

      val (boughtPlayer, sellerClub, amountPair) = resultTuple
      val (amountVal, currencyStr) = amountPair
      val fromId = sellerClub?.id ?: boughtPlayer.clubId
      val fromName = sellerClub?.nameFa ?: boughtPlayer.clubNameFa ?: if (boughtPlayer.freeAgent) "بازیکن آزاد" else "باشگاه مبدا"
      ioScope.launch {
        runCatching {
          TransferNewsPublisher.publishAutomatedTransferNews(
            db = db,
            newsId = newsId,
            authorUid = uid,
            player = boughtPlayer,
            sellerClub = sellerClub,
            buyerClub = buyerClub,
            fromClubId = fromId,
            fromClubName = fromName,
            toClubId = buyerClub.id,
            toClubName = buyerClub.nameFa,
            amountVal = amountVal,
            currencyType = currencyStr,
            headlinePrefix = "انتقال رسمی",
            bodyText = "${boughtPlayer.nameFa} از $fromName به ${buyerClub.nameFa} پیوست.",
            leagueCode = buyerClub.leagueCode,
            allClubs = allClubs,
          )
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun signFreeAgent(player: PlayerDto, club: ClubDto): Result<Unit> =
    buyPlayerDirect(club, player, useDiamonds = false)

  suspend fun listPlayerForTransfer(
    player: PlayerDto,
    onTransferList: Boolean,
    listedPrice: Long?,
    currencyType: String = "coin",
    diamondPrice: Int? = null,
  ): Result<Unit> {
    val path = "players/${player.id}"
    return try {
      requireUid()
      val tier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == player.leagueCode }?.qualityTier ?: 0.90
      val coinRange = TrainingAndValuationEngine.computeSellCoinRange(player, tier)
      val diamondRange = TrainingAndValuationEngine.computeSellDiamondRange(player, tier)
      val updates = mutableMapOf<String, Any>("onTransferList" to onTransferList, "updatedAt" to FieldValue.serverTimestamp())
      if (onTransferList) {
        val useDiamond = currencyType == "diamond" && diamondRange.first > 0
        updates["marketValueMin"] = coinRange.start
        updates["marketValueMax"] = coinRange.endInclusive
        if (useDiamond) {
          val safeDiamond = (diamondPrice ?: ((diamondRange.first + diamondRange.last) / 2)).coerceIn(diamondRange.first, diamondRange.last)
          updates["listedCurrencyType"] = "diamond"
          updates["listedDiamondPrice"] = safeDiamond
          updates["listedPrice"] = coinRange.start
        } else {
          val chosen = listedPrice ?: ((coinRange.start + coinRange.endInclusive) / 2L)
          if (chosen < coinRange.start || chosen > coinRange.endInclusive) {
            return Result.failure(Exception("قیمت فروش باید بین ${coinRange.start} تا ${coinRange.endInclusive} FC Coin باشد."))
          }
          updates["listedCurrencyType"] = "coin"
          updates["listedPrice"] = chosen
          updates["listedDiamondPrice"] = FieldValue.delete()
        }
      } else {
        updates["listedPrice"] = FieldValue.delete()
        updates["listedCurrencyType"] = FieldValue.delete()
        updates["listedDiamondPrice"] = FieldValue.delete()
      }
      db.collection("players").document(player.id).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun createTransferOffer(
    buyerClub: ClubDto,
    sellerClub: ClubDto,
    player: PlayerDto,
    offerType: String,
    offeredAmount: Long,
    currencyType: String = "coin",
    diamondAmount: Int = 0,
    loanDays: Int? = null,
    loanBuyout: Long? = null,
    windowCode: String = "S1_W1",
  ): Result<Unit> {
    val uid = requireUid()
    val tier = LeaguesCatalog.LEAGUES.firstOrNull { it.code == (player.leagueCode ?: sellerClub.leagueCode) }?.qualityTier ?: 0.90
    val coinRange = TrainingAndValuationEngine.computeSellCoinRange(player, tier)
    val diamondRange = TrainingAndValuationEngine.computeSellDiamondRange(player, tier)
    val isDiamond = currencyType == "diamond"

    if (isDiamond) {
      if (diamondRange.first <= 0) {
        return Result.failure(Exception("این بازیکن واجد شرایط پیشنهاد الماسی نیست."))
      }
      if (diamondAmount !in diamondRange) {
        return Result.failure(Exception("مبلغ الماسی باید بین ${diamondRange.first} تا ${diamondRange.last} الماس باشد."))
      }
    } else if (offerType == "buy") {
      if (offeredAmount < coinRange.start || offeredAmount > coinRange.endInclusive) {
        return Result.failure(Exception("مبلغ پیشنهادی باید در محدوده ${coinRange.start} تا ${coinRange.endInclusive} FC Coin باشد."))
      }
    }

    val safeCoins = if (isDiamond) 0L else offeredAmount.coerceAtLeast(100L)
    val buyerFee = if (isDiamond) 0L else GameDomainLogic.computeCommission5Pct(safeCoins)
    val offerRef = db.collection("transfer_offers").document("off_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
    val userRef = db.collection("users").document(uid)
    return try {
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (isDiamond) {
          if (!isAdmin && user.diamondBalance < diamondAmount) throw IllegalStateException("موجودی الماس برای پیشنهاد کافی نیست.")
          val nextD = AdminAccessPolicy.effectiveDiamondsAfterSpend(user.diamondBalance, diamondAmount.toLong(), isAdmin)
          tx.update(userRef, mapOf("diamondBalance" to nextD, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, -diamondAmount.toLong(), nextD, "transfer", "پیشنهاد الماسی برای ${player.nameFa}", "diamond", "expense")
        } else {
          val totalUpfront = buyerFee + if (offerType == "buy" || offerType == "loan") safeCoins else 0L
          if (!isAdmin && user.fcTokenBalance < totalUpfront) throw IllegalStateException("موجودی FC Coin برای مبلغ پیشنهاد و کارمزد ۵٪ کافی نیست.")
          val nextC = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, totalUpfront, isAdmin)
          tx.update(userRef, mapOf("fcTokenBalance" to nextC, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, -totalUpfront, nextC, "transfer", "پیشنهاد انتقال ${player.nameFa}", "coin", "expense")
        }
        val payload = mutableMapOf<String, Any>(
          "participantUids" to listOf(uid, sellerClub.ownerUid),
          "buyerClubId" to buyerClub.id,
          "buyerClubName" to buyerClub.nameFa,
          "buyerOwnerUid" to uid,
          "sellerClubId" to sellerClub.id,
          "sellerClubName" to sellerClub.nameFa,
          "sellerOwnerUid" to sellerClub.ownerUid,
          "playerId" to player.id,
          "playerName" to player.nameFa,
          "offerType" to offerType,
          "offeredAmount" to safeCoins,
          "currencyType" to if (isDiamond) "diamond" else "coin",
          "diamondAmount" to if (isDiamond) diamondAmount else 0,
          "buyerFeePaid" to buyerFee,
          "sellerFeePaid" to 0L,
          "windowCode" to windowCode,
          "status" to "pending",
          "buyerNotifiedAck" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (loanDays != null) payload["loanDurationDays"] = loanDays
        if (loanBuyout != null) payload["loanBuyoutAmount"] = loanBuyout
        tx.set(offerRef, payload)
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, offerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun acknowledgeTransferOfferNotification(offerId: String): Result<Unit> =
    try {
      requireUid()
      db.collection("transfer_offers").document(offerId)
        .update(mapOf("buyerNotifiedAck" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "transfer_offers/$offerId")
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }

  suspend fun respondToTransferOffer(
    offer: TransferOfferDto,
    accept: Boolean,
    allClubs: List<ClubDto> = emptyList(),
  ): Result<Unit> {
    val uid = requireUid()
    val offerRef = db.collection("transfer_offers").document(offer.id)
    val sellerRef = db.collection("users").document(uid)
    val playerRef = db.collection("players").document(offer.playerId)
    val buyerClubRef = db.collection("clubs").document(offer.buyerClubId)
    val sellerClubRef = db.collection("clubs").document(offer.sellerClubId)
    val histRef = db.collection("transfer_history").document("th_${offer.id}")
    val newsId = NewsAndAwardsEngine.buildTransferNewsDocId("offer_${offer.id}")

    return try {
      val buyerSquadRefs = if (accept) TransferJerseyHelper.fetchClubPlayerRefs(db, offer.buyerClubId) else emptyList()
      val transferMeta = db.runTransaction { tx ->
        val seller = tx.get(sellerRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل فروشنده یافت نشد.")
        val player = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val buyerClub = tx.get(buyerClubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val sellerClub = tx.get(sellerClubRef).toObject(ClubDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        if (!accept) {
          tx.update(offerRef, mapOf("status" to "rejected", "updatedAt" to FieldValue.serverTimestamp()))
          return@runTransaction null
        }
        val assignedShirt = TransferJerseyHelper.resolveInTransaction(
          tx, buyerSquadRefs, player ?: PlayerDto(id = offer.playerId),
        )
        val isDiamond = offer.currencyType == "diamond" && offer.diamondAmount > 0
        val sellerFee = if (isDiamond) 0L else GameDomainLogic.computeCommission5Pct(offer.offeredAmount)
        tx.update(offerRef, mapOf("status" to "accepted", "sellerFeePaid" to sellerFee, "updatedAt" to FieldValue.serverTimestamp()))
        val isSellerAdmin = AdminAccessPolicy.isGameAdmin(seller, auth.currentUser?.email)
        if (isDiamond) {
          val nextD = AdminAccessPolicy.effectiveDiamondsAfterIncome(seller.diamondBalance, offer.diamondAmount.toLong(), isSellerAdmin)
          tx.update(sellerRef, mapOf("diamondBalance" to nextD, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, offer.diamondAmount.toLong(), nextD, "transfer", "فروش ${offer.playerName} (${offer.diamondAmount} الماس)", "diamond", "income")
        } else {
          val netGain = (offer.offeredAmount - sellerFee).coerceAtLeast(0L)
          val nextC = AdminAccessPolicy.effectiveCoinsAfterIncome(seller.fcTokenBalance, netGain, isSellerAdmin)
          tx.update(sellerRef, mapOf("fcTokenBalance" to nextC, "updatedAt" to FieldValue.serverTimestamp()))
          economyRepo.addLedgerEntry(tx, uid, netGain, nextC, "transfer", "فروش ${offer.playerName}", "coin", "income")
        }
        tx.update(
          playerRef,
          mapOf(
            "clubId" to offer.buyerClubId,
            "clubNameFa" to offer.buyerClubName,
            "leagueCode" to (buyerClub?.leagueCode ?: player?.leagueCode.orEmpty()),
            "shirtNumber" to assignedShirt,
            "onTransferList" to false,
            "listedPrice" to FieldValue.delete(),
            "listedCurrencyType" to FieldValue.delete(),
            "listedDiamondPrice" to FieldValue.delete(),
            "resaleLockedWindow" to offer.windowCode,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        tx.set(
          histRef,
          mapOf(
            "realm" to REALM_FCM_GLOBAL, "playerId" to offer.playerId, "playerName" to offer.playerName,
            "fromClubName" to offer.sellerClubName, "toClubName" to offer.buyerClubName,
            "transferType" to offer.offerType, "jalaliDate" to JalaliCalendar.todayJalaliSlash(),
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        Triple(player, sellerClub, buyerClub)
      }.await()

      if (accept && transferMeta != null) {
        val (player, sellerClub, buyerClub) = transferMeta
        val isDiamond = offer.currencyType == "diamond" && offer.diamondAmount > 0
        val effectivePlayer = player ?: PlayerDto(id = offer.playerId, nameFa = offer.playerName, ovr = 76)
        ioScope.launch {
          runCatching {
            TransferNewsPublisher.publishAutomatedTransferNews(
              db = db,
              newsId = newsId,
              authorUid = uid,
              player = effectivePlayer,
              sellerClub = sellerClub,
              buyerClub = buyerClub,
              fromClubId = offer.sellerClubId,
              fromClubName = offer.sellerClubName,
              toClubId = offer.buyerClubId,
              toClubName = offer.buyerClubName,
              amountVal = if (isDiamond) offer.diamondAmount.toLong() else offer.offeredAmount,
              currencyType = if (isDiamond) "diamond" else "coin",
              headlinePrefix = "انتقال رسمی",
              bodyText = "${offer.playerName} (${effectivePlayer.fameTierTitleFa}، اورال ${JalaliCalendar.toPersianDigits(effectivePlayer.ovr.toString())}) از ${offer.sellerClubName} به ${offer.buyerClubName} منتقل شد.",
              leagueCode = buyerClub?.leagueCode ?: sellerClub?.leagueCode,
              allClubs = allClubs,
            )
          }
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, offerRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }

  suspend fun recallLoanEarly(loan: LoanDto): Result<Unit> {
    val uid = requireUid()
    val userRef = db.collection("users").document(uid)
    val loanRef = db.collection("loans").document(loan.id)
    val playerRef = db.collection("players").document(loan.playerId)
    return try {
      val fee = (loan.loanFee * loan.earlyRecallFeePct) / 100L
      val ownerSquadRefs = TransferJerseyHelper.fetchClubPlayerRefs(db, loan.ownerClubId)
      db.runTransaction { tx ->
        val user = tx.get(userRef).toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("پروفایل یافت نشد.")
        val isAdmin = AdminAccessPolicy.isGameAdmin(user, auth.currentUser?.email)
        if (!isAdmin && user.fcTokenBalance < fee) throw IllegalStateException("موجودی برای جریمه فراخوانی زودهنگام کافی نیست.")
        val freshLoanPlayer = tx.get(playerRef).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: PlayerDto(id = loan.playerId)
        val assignedShirt = TransferJerseyHelper.resolveInTransaction(tx, ownerSquadRefs, freshLoanPlayer)
        val nextC = AdminAccessPolicy.effectiveCoinsAfterSpend(user.fcTokenBalance, fee, isAdmin)
        tx.update(userRef, mapOf("fcTokenBalance" to nextC, "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(loanRef, mapOf("status" to "recalled", "updatedAt" to FieldValue.serverTimestamp()))
        tx.update(playerRef, mapOf("clubId" to loan.ownerClubId, "clubNameFa" to loan.ownerClubName, "shirtNumber" to assignedShirt, "updatedAt" to FieldValue.serverTimestamp()))
        economyRepo.addLedgerEntry(tx, uid, -fee, nextC, "loan", "فراخوانی زودهنگام ${loan.playerName}", "coin", "expense")
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, loanRef.path)
      Result.failure(Exception(toFriendlyPersianFirestoreMessage(e)))
    }
  }
}
