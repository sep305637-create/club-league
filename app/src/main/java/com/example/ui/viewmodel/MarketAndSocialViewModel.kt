package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.CustomFreeAgentSpec
import com.example.data.repository.GameOperationsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MarketAndSocialViewModel(
  private val uid: String,
  private val opsRepo: GameOperationsRepository,
) : ViewModel() {

  private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> =
    catch { err ->
      val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
      if (fsErr == null && err is CancellationException) throw err
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

  val transferOffersState: StateFlow<List<TransferOfferDto>> = opsRepo.observeMyTransferOffers(uid).safeState(emptyList())
  val loansState: StateFlow<List<LoanDto>> = opsRepo.observeMyLoans(uid).safeState(emptyList())
  val transferHistoryState: StateFlow<List<TransferHistoryDto>> = opsRepo.observeTransferHistory().safeState(emptyList())
  val newsState: StateFlow<List<NewsItemDto>> = opsRepo.observeNews().safeState(emptyList())
  val coachingOffersState: StateFlow<List<CoachingOfferDto>> = opsRepo.observeCoachingOffers(uid).safeState(emptyList())
  val friendlyRequestsState: StateFlow<List<FriendlyRequestDto>> = opsRepo.observeFriendlyRequests(uid).safeState(emptyList())

  val unreadNotificationsCount: StateFlow<Int> =
    combine(friendlyRequestsState, transferOffersState) { friendlies, offers ->
      val incomingFriendly = friendlies.count { it.toOwnerUid == uid && it.status == "pending" }
      val unreadOfferUpdates = offers.count {
        it.buyerOwnerUid == uid && it.status in listOf("accepted", "rejected") && !it.buyerNotifiedAck
      }
      incomingFriendly + unreadOfferUpdates
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

  private val _feedback = MutableStateFlow(ClubHubFeedback())
  val feedback: StateFlow<ClubHubFeedback> = _feedback.asStateFlow()

  fun clearFeedback() {
    _feedback.update { cur -> cur.copy(error = null, success = null, updatedAtMs = 0L) }
  }

  private fun setBusy(opKey: String, busy: Boolean, error: String? = null, success: String? = null) {
    _feedback.update { cur ->
      val nextKeys = if (busy) cur.busyKeys + opKey else cur.busyKeys - opKey
      if (busy) {
        cur.copy(isBusy = true, busyKeys = nextKeys)
      } else {
        cur.copy(
          isBusy = nextKeys.isNotEmpty(),
          busyKeys = nextKeys,
          error = error,
          success = success,
          updatedAtMs = if (error != null || success != null) System.currentTimeMillis() else cur.updatedAtMs,
        )
      }
    }
  }

  private val settledMatchIds = mutableSetOf<String>()
  private val finalizedLeagueCodes = mutableSetOf<String>()
  private var lastSuperCupSyncSignature: String = ""

  fun buyPlayerDirect(buyerClub: ClubDto, player: PlayerDto, useDiamonds: Boolean, allClubs: List<ClubDto> = emptyList()) {
    val opKey = if (useDiamonds) "buy_diamond_${player.id}" else "buy_coin_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.buyPlayerDirect(buyerClub, player, useDiamonds, allClubs).fold(
        onSuccess = {
          val mode = if (useDiamonds) "با الماس" else "با FC Coin"
          setBusy(opKey, false, success = "${player.nameFa} $mode به ${buyerClub.nameFa} پیوست.")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun sendTransferOffer(
    buyerClub: ClubDto,
    sellerClub: ClubDto,
    player: PlayerDto,
    offerType: String,
    amount: Long,
    currencyType: String = "coin",
    diamondAmount: Int = 0,
    loanDays: Int? = null,
    loanBuyout: Long? = null,
  ) {
    val opKey = "propose_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.createTransferOffer(
        buyerClub, sellerClub, player, offerType, amount, currencyType, diamondAmount, loanDays, loanBuyout,
      ).fold(
        onSuccess = {
          val msg =
            if (currencyType == "diamond") "پیشنهاد ویژه الماسی برای ${player.nameFa} ارسال شد."
            else "پیشنهاد محرمانه با کارمزد ۵٪ غیرقابل استرداد ارسال شد."
          setBusy(opKey, false, success = msg)
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun respondToOffer(offer: TransferOfferDto, accept: Boolean, allClubs: List<ClubDto> = emptyList()) {
    val opKey = "offer_${offer.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.respondToTransferOffer(offer, accept, allClubs).fold(
        onSuccess = {
          setBusy(opKey, false, success = if (accept) "انتقال ${offer.playerName} تأیید شد." else "پیشنهاد رد شد.")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun signFreeAgent(player: PlayerDto, club: ClubDto) {
    val opKey = "sign_fa_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.signFreeAgent(player, club).fold(
        onSuccess = { setBusy(opKey, false, success = "${player.nameFa} به ${club.nameFa} پیوست.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun recallLoan(loan: LoanDto) {
    val opKey = "recall_${loan.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.recallLoanEarly(loan).fold(
        onSuccess = { setBusy(opKey, false, success = "${loan.playerName} با پرداخت جریمه به باشگاه بازگردانده شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun renameOrUpgradeStadium(club: ClubDto, newName: String?, upgradeType: String?, cost: Long) {
    val opKey = "stadium_${upgradeType ?: "rename"}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.renameAndUpgradeStadium(club, newName, upgradeType, cost).fold(
        onSuccess = { setBusy(opKey, false, success = "تغییرات ورزشگاه و زیرساخت باشگاه ثبت شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun ackTransferOffer(offerId: String) {
    viewModelScope.launch {
      opsRepo.acknowledgeTransferOfferNotification(offerId)
    }
  }

  fun likeNews(news: NewsItemDto) {
    viewModelScope.launch { opsRepo.likeNews(news) }
  }

  fun reportUser(targetUid: String, reason: String) {
    val opKey = "report_$targetUid"
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.submitAbuseReport(targetUid, reason).fold(
        onSuccess = { setBusy(opKey, false, success = "گزارش تخلف برای بررسی ثبت شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun sendCoachingOffer(club: ClubDto, targetUid: String) {
    val opKey = "coaching_offer_$targetUid"
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.sendCoachingOffer(club, targetUid).fold(
        onSuccess = { setBusy(opKey, false, success = "پیشنهاد سرمربی‌گری ارسال شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun sendFriendlyRequest(fromClub: ClubDto, toClub: ClubDto, fromOwnerName: String, offeredFee: Long) {
    val opKey = "friendly_req_${toClub.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.sendFriendlyRequest(fromClub, toClub, fromOwnerName, offeredFee).fold(
        onSuccess = { setBusy(opKey, false, success = "پیشنهاد بازی دوستانه برای ${toClub.nameFa} ارسال شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun respondToFriendlyRequest(req: FriendlyRequestDto, accept: Boolean) {
    val opKey = "friendly_${req.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    val kickoffIrst = GameDomainLogic.resolveFriendlyKickoffIrst(
      homeClubId = req.fromClubId,
      awayClubId = req.toClubId,
      homeClubName = req.fromClubName,
      awayClubName = req.toClubName,
    )
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.respondToFriendlyRequest(req, accept).fold(
        onSuccess = {
          setBusy(
            opKey,
            false,
            success = if (accept) "درخواست بازی دوستانه با ${req.fromClubName} برای ساعت $kickoffIrst پذیرفته و در برنامه مسابقات ثبت شد." else "درخواست بازی دوستانه رد شد.",
          )
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun publishAnnouncement(
    titleFa: String,
    body: String,
    importance: String = "important",
    onDone: (() -> Unit)? = null,
  ) {
    val opKey = "admin_announcement"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.publishAnnouncement(titleFa, body, importance).fold(
        onSuccess = {
          setBusy(opKey, false, success = "اطلاعیه رسمی کلاب لیگ منتشر شد.")
          onDone?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun deleteNewsItem(newsId: String) {
    val opKey = "admin_del_news_$newsId"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.deleteNewsItem(newsId).fold(
        onSuccess = { setBusy(opKey, false, success = "خبر / اطلاعیه حذف شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun createCustomFreeAgent(spec: CustomFreeAgentSpec, onDone: (() -> Unit)? = null) {
    val opKey = "admin_create_fa"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.createCustomFreeAgent(spec).fold(
        onSuccess = {
          setBusy(opKey, false, success = "بازیکن آزاد «${spec.nameFa}» به بازار نقل‌وانتقالات اضافه شد.")
          onDone?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun deleteFreeAgent(player: PlayerDto) {
    val opKey = "admin_del_fa_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.deleteFreeAgent(player).fold(
        onSuccess = { setBusy(opKey, false, success = "بازیکن آزاد «${player.nameFa}» حذف شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun giftOrAdjustCurrencyToUsers(
    recipientUids: List<String>,
    coinDelta: Long,
    diamondDelta: Long,
    noteFa: String = "",
    onDone: (() -> Unit)? = null,
  ) {
    val opKey = "admin_gift_currency"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.giftOrAdjustCurrencyToUsers(recipientUids, coinDelta, diamondDelta, noteFa).fold(
        onSuccess = { count ->
          setBusy(opKey, false, success = "عملیات موجودی برای $count کاربر انجام شد.")
          onDone?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun setUserBanStatus(
    targetUid: String,
    banned: Boolean,
    reasonFa: String? = null,
    onDone: (() -> Unit)? = null,
  ) {
    val opKey = "admin_ban_$targetUid"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.setUserBanStatus(targetUid, banned, reasonFa).fold(
        onSuccess = {
          setBusy(opKey, false, success = if (banned) "حساب کاربر مسدود شد." else "مسدودیت حساب کاربر رفع شد.")
          onDone?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updateAppMaintenanceStatus(
    enabled: Boolean,
    minRequiredVersionCode: Int,
    messageFa: String,
    updateUrl: String,
    onDone: (() -> Unit)? = null,
  ) {
    val opKey = "admin_maintenance"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.updateAppMaintenanceStatus(enabled, minRequiredVersionCode, messageFa, updateUrl).fold(
        onSuccess = {
          val msg = if (enabled) "وضعیت غیرفعالسازی و اجبار آپدیت نسخه ذخیره شد." else "وضعیت نگهداری غیرفعال شد و بازی برای همه باز است."
          setBusy(opKey, false, success = msg)
          onDone?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun syncLeagueRewardsAndAwards(
    clubs: List<ClubDto>,
    players: List<PlayerDto>,
    matches: List<MatchDto>,
    leagues: List<LeagueDto> = emptyList(),
  ) {
    viewModelScope.launch {
      matches
        .filter {
          it.status == "completed" &&
            it.matchType in listOf("league", "knockout") &&
            (it.homeOwnerUid == uid || it.awayOwnerUid == uid) &&
            it.id !in settledMatchIds
        }
        .forEach { m ->
          settledMatchIds.add(m.id)
          opsRepo.settleUnclaimedLeagueMatchReward(m)
        }

      LeaguesCatalog.LEAGUES.forEach { league ->
        if (league.code !in finalizedLeagueCodes) {
          val leagueMatches = matches.filter { it.leagueCode == league.code && it.matchType == "league" }
          val doneCount = leagueMatches.count { it.status == "completed" && it.homeScore != null && it.awayScore != null }
          if (leagueMatches.size >= 91 && doneCount >= leagueMatches.size) {
            finalizedLeagueCodes.add(league.code)
            opsRepo.finalizeLeagueSeasonAndOwnAwards(league, clubs, players, matches)
          }
        }
      }

      if (leagues.isNotEmpty() || SuperCupEngine.areAll7LeaguesFinished(leagues, clubs, players, matches)) {
        val scCount = matches.count { SuperCupEngine.isSuperCupMatch(it) }
        val scDone = matches.count { SuperCupEngine.isSuperCupMatch(it) && it.status == "completed" }
        val finDoneCount = leagues.count { it.seasonFinished }
        val sig = "${finDoneCount}_${scCount}_${scDone}"
        if (sig != lastSuperCupSyncSignature) {
          lastSuperCupSyncSignature = sig
          opsRepo.syncSuperCupProgressionAndAwards(leagues, clubs, players, matches, seasonNumber = 1)
        }
      }
    }
  }

  companion object {
    fun factory(uid: String, opsRepo: GameOperationsRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          MarketAndSocialViewModel(uid, opsRepo) as T
      }
  }
}
