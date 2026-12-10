package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.GameOperationsRepository
import com.example.data.repository.GameWorldRepository
import com.example.util.JalaliCalendar
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MatchAndSquadViewModel(
  private val uid: String,
  private val worldRepo: GameWorldRepository,
  private val opsRepo: GameOperationsRepository,
) : ViewModel() {

  val matchesState: StateFlow<UiState<List<MatchDto>>> =
    worldRepo.observeMatches()
      .map<List<MatchDto>, UiState<List<MatchDto>>> { UiState.Success(it) }
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        emit(UiState.Error((fsErr ?: err).message ?: "خطا در بارگذاری مسابقات"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val myCoachesState: StateFlow<List<CoachDto>> =
    opsRepo.observeMyCoaches(uid)
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val trainingLogsState: StateFlow<List<TrainingLogDto>> =
    opsRepo.observeMyTrainingLogs(uid)
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val syncedFriendlyMatchIds = mutableSetOf<String>()
  private val inFlightAutoMatchIds = mutableSetOf<String>()
  private val settledCompletedMatchIds = mutableSetOf<String>()

  private val _feedback = MutableStateFlow(ClubHubFeedback())
  val feedback: StateFlow<ClubHubFeedback> = _feedback.asStateFlow()

  fun syncFriendlyKickoffTimes(matches: List<MatchDto>) {
    val candidates = matches.filter {
      it.matchType == "friendly" &&
        it.status == "scheduled" &&
        (it.homeOwnerUid == uid || it.awayOwnerUid == uid) &&
        it.id !in syncedFriendlyMatchIds
    }
    if (candidates.isEmpty()) return
    viewModelScope.launch {
      candidates.forEach { m ->
        syncedFriendlyMatchIds.add(m.id)
        opsRepo.syncFriendlyMatchKickoffIfNeeded(m)
      }
    }
  }

  fun syncAutomaticMatches(
    matches: List<MatchDto>,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
  ) {
    if (matches.isEmpty() || allClubs.isEmpty() || allPlayers.isEmpty()) return
    val now = System.currentTimeMillis()
    val clubsById = allClubs.associateBy { it.id }
    val playersByClub = allPlayers.groupBy { it.clubId }

    val candidates = matches
      .mapNotNull { m ->
        if (m.id in inFlightAutoMatchIds) return@mapNotNull null
        val hClub = clubsById[m.homeClubId] ?: return@mapNotNull null
        val aClub = clubsById[m.awayClubId] ?: return@mapNotNull null
        val effectiveHomeOwner = m.homeOwnerUid.ifBlank { hClub.ownerUid }
        val effectiveAwayOwner = m.awayOwnerUid.ifBlank { aClub.ownerUid }
        val isParticipant = effectiveHomeOwner == uid || effectiveAwayOwner == uid
        val canDrive = isParticipant || m.matchType in listOf("league", "knockout")
        val shouldProcess = when (m.status) {
          "scheduled" -> canDrive && m.scheduledAtMs > 0L && now >= m.scheduledAtMs
          "in_progress" -> {
            val revealMs = m.revealAtMs ?: (m.scheduledAtMs + GameDomainLogic.REVEAL_LOCK_MS)
            canDrive && now >= revealMs
          }
          "completed" -> isParticipant && m.id !in settledCompletedMatchIds
          else -> false
        }
        if (shouldProcess) (isParticipant to m) else null
      }
      .sortedByDescending { (isParticipant, _) -> isParticipant }
      .map { (_, m) -> m }
      .take(20)
    if (candidates.isEmpty()) return

    candidates.forEach { match ->
      val homeClub = clubsById[match.homeClubId] ?: return@forEach
      val awayClub = clubsById[match.awayClubId] ?: return@forEach
      val hp = playersByClub[homeClub.id].orEmpty()
      val ap = playersByClub[awayClub.id].orEmpty()
      inFlightAutoMatchIds.add(match.id)
      viewModelScope.launch {
        try {
          val result = opsRepo.processAutomaticMatchLifecycle(match, homeClub, awayClub, hp, ap, allClubs)
          if (result.isSuccess && match.status == "completed") {
            settledCompletedMatchIds.add(match.id)
          }
        } finally {
          inFlightAutoMatchIds.remove(match.id)
        }
      }
    }
  }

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

  fun runTrainingSession(
    club: ClubDto,
    players: List<PlayerDto>,
    attributesByPlayerId: Map<String, List<PlayerAttributeKey>>,
    program: TrainingProgram,
    activeCoach: FixedCoachSpec?,
  ) {
    val opKey = "run_training"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.runTrainingSession(club, players, attributesByPlayerId, program, activeCoach).fold(
        onSuccess = { quote ->
          setBusy(
            opKey,
            false,
            success = "تمرین ${quote.playerPreviews.size} بازیکن با موفقیت انجام شد (${quote.totalCoinCost} FC Coin کسر شد).",
          )
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun upgradeTrainingClubLevel(club: ClubDto) {
    val opKey = "upgrade_training_club"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.upgradeTrainingClubLevel(club).fold(
        onSuccess = { spec ->
          setBusy(
            opKey,
            false,
            success = "باشگاه تمرینی به ${spec.titleFa} ارتقا یافت (ظرفیت: ${spec.maxPlayersPerSession} بازیکن، ${spec.maxAttributesPerPlayer} ویژگی).",
          )
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun buyFixedCoach(club: ClubDto, spec: FixedCoachSpec, activateNow: Boolean = true) {
    val opKey = "buy_coach_${spec.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.buyFixedCoach(club, spec, activateNow).fold(
        onSuccess = {
          setBusy(opKey, false, success = "مربی ${spec.nameFa} (اورال ${spec.ovr}) به کادر فنی باشگاه اضافه شد.")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun activateOwnedCoach(club: ClubDto, catalogCoachId: String) {
    val opKey = "activate_coach_$catalogCoachId"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.activateOwnedCoach(club, catalogCoachId).fold(
        onSuccess = {
          val name = CoachesCatalog.findById(catalogCoachId)?.nameFa ?: "مربی"
          setBusy(opKey, false, success = "$name به‌عنوان مربی تمرین فعال باشگاه انتخاب شد.")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun dismissOwnedCoach(club: ClubDto, catalogCoachId: String) {
    val opKey = "dismiss_coach_$catalogCoachId"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.dismissOwnedCoach(club, catalogCoachId).fold(
        onSuccess = { setBusy(opKey, false, success = "مربی از کادر فنی اخراج شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun advanceEndOfSeasonAging(club: ClubDto, squad: List<PlayerDto>) {
    val opKey = "season_aging"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.advanceEndOfSeasonAging(club, squad).fold(
        onSuccess = { count ->
          setBusy(opKey, false, success = "پیشرفت و تغییر سن فصلی برای $count بازیکن اعمال شد.")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun giveEnergyDrink(player: PlayerDto, cost: Long) {
    val opKey = "energy_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.giveEnergyDrink(player.id, cost).fold(
        onSuccess = { setBusy(opKey, false, success = "انرژی ${player.nameFa} به ۱۰۰٪ رسید.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun giveEnergyDrinkTier(player: PlayerDto, tier: Int) {
    val opKey = "energy_tier_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.giveEnergyDrinkTier(player.id, tier).fold(
        onSuccess = { spec ->
          val energyFa = JalaliCalendar.toPersianDigits(spec.expectedEnergyAfter.toString())
          setBusy(opKey, false, success = "انرژی ${player.nameFa} به $energyFa٪ افزایش یافت (${spec.priceLabelFa} کسر شد).")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun renewContract(player: PlayerDto, years: Int, cost: Long) {
    val opKey = "renew_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.renewContract(player.id, years, cost).fold(
        onSuccess = { setBusy(opKey, false, success = "قرارداد ${player.nameFa} برای $years سال تمدید شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun releasePlayerFree(player: PlayerDto) {
    val opKey = "release_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.releasePlayerFree(player.id).fold(
        onSuccess = { setBusy(opKey, false, success = "${player.nameFa} آزاد شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updatePlayerShirtNumber(clubId: String, playerId: String, desiredNumber: Int) {
    val opKey = "save_jersey_$playerId"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.updatePlayerShirtNumber(clubId, playerId, desiredNumber).fold(
        onSuccess = { plan ->
          val newNumFa = JalaliCalendar.toPersianDigits(plan.targetNewNumber.toString())
          val msg = if (plan.displacedPlayerName != null && plan.displacedNewNumber != null) {
            val swappedNumFa = JalaliCalendar.toPersianDigits(plan.displacedNewNumber.toString())
            "شماره پیراهن ${plan.targetPlayerName} به $newNumFa تغییر کرد و شماره ${plan.displacedPlayerName} به‌صورت خودکار به $swappedNumFa جابه‌جا شد."
          } else {
            "شماره پیراهن ${plan.targetPlayerName} با موفقیت به $newNumFa تغییر یافت."
          }
          setBusy(opKey, false, success = msg)
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun scheduleFriendly(homeClub: ClubDto, awayClub: ClubDto, cost: Long) {
    val opKey = "schedule_friendly_${awayClub.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    val kickoffIrst = GameDomainLogic.resolveFriendlyKickoffIrst(
      homeClubId = homeClub.id,
      awayClubId = awayClub.id,
      homeClubName = homeClub.nameFa,
      awayClubName = awayClub.nameFa,
    )
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.scheduleFriendlyMatch(homeClub, awayClub, cost).fold(
        onSuccess = { setBusy(opKey, false, success = "بازی دوستانه با ${awayClub.nameFa} برای ساعت $kickoffIrst ثبت شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun listPlayerForTransfer(
    player: PlayerDto,
    onTransferList: Boolean,
    listedPrice: Long?,
    currencyType: String = "coin",
    diamondPrice: Int? = null,
  ) {
    val opKey = "sell_${player.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.listPlayerForTransfer(player, onTransferList, listedPrice, currencyType, diamondPrice).fold(
        onSuccess = {
          setBusy(
            opKey,
            false,
            success = if (onTransferList) "${player.nameFa} در لیست فروش بازار نقل‌وانتقالات قرار گرفت." else "${player.nameFa} از لیست فروش خارج شد.",
          )
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun saveClubDefaultLineup(
    clubId: String,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ) {
    val opKey = "save_lineup"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.saveClubDefaultLineup(clubId, formation, tactic, strategy, lineupIds, benchIds, penaltyTakerId, freeKickTakerId).fold(
        onSuccess = { setBusy(opKey, false, success = "ترکیب، آرایش، تاکتیک و استراتژی باشگاه ذخیره شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun saveMatchLineup(
    match: MatchDto,
    isHome: Boolean,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ) {
    val opKey = "save_match_lineup_${match.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.savePerMatchLineup(match, isHome, formation, tactic, strategy, lineupIds, benchIds, penaltyTakerId, freeKickTakerId).fold(
        onSuccess = { setBusy(opKey, false, success = "ترکیب و استراتژی این مسابقه ثبت شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }


  companion object {
    fun factory(
      uid: String,
      worldRepo: GameWorldRepository,
      opsRepo: GameOperationsRepository,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          MatchAndSquadViewModel(uid, worldRepo, opsRepo) as T
      }
  }
}
