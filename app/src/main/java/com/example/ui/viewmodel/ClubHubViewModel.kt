package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.GameOperationsRepository
import com.example.data.repository.GameWorldRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ClubHubFeedback(
  val isBusy: Boolean = false,
  val error: String? = null,
  val success: String? = null,
  val busyKeys: Set<String> = emptySet(),
  val updatedAtMs: Long = 0L,
) {
  fun isBusyFor(key: String): Boolean = key in busyKeys || (isBusy && busyKeys.isEmpty())
}

class ClubHubViewModel(
  private val uid: String,
  private val worldRepo: GameWorldRepository,
  private val opsRepo: GameOperationsRepository,
) : ViewModel() {

  private fun <T> Flow<T>.toUiState(initial: UiState<T> = UiState.Loading, fallbackMsg: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        val root = fsErr ?: err
        val isOffline = fsErr?.code == FirebaseFirestoreException.Code.UNAVAILABLE
        emit(UiState.Error(root.message ?: fallbackMsg, isOffline))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

  val userProfileState: StateFlow<UiState<UserProfileDto?>> =
    worldRepo.observeUserProfile(uid).toUiState(fallbackMsg = "خطا در دریافت پروفایل")

  val leaguesState: StateFlow<UiState<List<LeagueDto>>> =
    worldRepo.observeLeagues().toUiState(fallbackMsg = "خطا در دریافت لیگ‌ها")

  val clubsState: StateFlow<UiState<List<ClubDto>>> =
    worldRepo.observeClubs().toUiState(fallbackMsg = "خطا در دریافت باشگاه‌ها")

  val playersState: StateFlow<UiState<List<PlayerDto>>> =
    worldRepo.observePlayers().toUiState(fallbackMsg = "خطا در دریافت بازیکنان")

  val coachesPublicState: StateFlow<UiState<List<CoachPublicDto>>> =
    worldRepo.observeCoachesPublic().toUiState(fallbackMsg = "خطا در دریافت رتبه‌بندی مربیان")

  val seasonsState: StateFlow<List<SeasonDto>> =
    worldRepo.observeSeasons()
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val economyConfigState: StateFlow<EconomyConfigDto> =
    worldRepo.observeEconomyConfig()
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), EconomyConfigDto())

  val loginHistoryState: StateFlow<List<LoginHistoryDto>> =
    worldRepo.observeLoginHistory(uid)
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val ledgerState: StateFlow<List<LedgerEntryDto>> =
    worldRepo.observeLedger(uid)
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val appMaintenanceState: StateFlow<AppStatusConfigDto> =
    worldRepo.observeAppMaintenanceStatus()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppStatusConfigDto())

  val allUsersForAdminState: StateFlow<List<UserProfileDto>> =
    worldRepo.observeAllUsersForAdmin()
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val isGameAdminState: StateFlow<Boolean> =
    userProfileState
      .map { state ->
        val profile = (state as? UiState.Success)?.data
        AdminAccessPolicy.isGameAdmin(profile, worldRepo.currentAuthEmail())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminAccessPolicy.isGameAdminEmail(worldRepo.currentAuthEmail()))

  private val _selectedLeagueCode = MutableStateFlow<String?>(null)
  val selectedLeagueCode: StateFlow<String?> = _selectedLeagueCode.asStateFlow()

  private val _feedback = MutableStateFlow(ClubHubFeedback())
  val feedback: StateFlow<ClubHubFeedback> = _feedback.asStateFlow()

  init {
    viewModelScope.launch(Dispatchers.IO) {
      worldRepo.ensureWorldBootstrapped()
    }
  }

  fun selectLeague(code: String?) {
    _selectedLeagueCode.value = code
  }

  fun clearFeedback() {
    _feedback.update { cur ->
      cur.copy(error = null, success = null, updatedAtMs = 0L)
    }
  }

  fun reportError(message: String) {
    _feedback.update { cur ->
      cur.copy(
        error = message,
        success = null,
        updatedAtMs = System.currentTimeMillis(),
      )
    }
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

  fun claimClub(club: ClubDto, onClaimed: () -> Unit) {
    val opKey = "claim_club_${club.id}"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.atomicClaimClub(club.id).fold(
        onSuccess = {
          setBusy(opKey, false, success = "باشگاه ${club.nameFa} با موفقیت به نام شما ثبت شد!")
          onClaimed()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message ?: "خطا در انتخاب باشگاه.") },
      )
    }
  }

  fun checkLeagueActivation(leagueCode: String) {
    val opKey = "check_league_$leagueCode"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.checkFridayLeagueActivation(leagueCode).fold(
        onSuccess = { active ->
          val msg =
            if (active) "حد نصاب ۱۱ مربی واقعی برقرار است؛ لیگ فعال و برنامه ۱۳ هفته‌ای آماده شد."
            else "هنوز حداقل ۱۱ مربی واقعی در این لیگ عضو نشده‌اند (وضعیت: غیرفعال)."
          setBusy(opKey, false, success = msg)
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun syncLeagueSchedule(leagueCode: String) {
    viewModelScope.launch {
      worldRepo.syncActiveLeagueSchedule(leagueCode)
    }
  }

  fun markTutorialCompleted() {
    viewModelScope.launch {
      worldRepo.markTutorialCompleted()
    }
  }

  fun claimDailyFreePack(tokens: Long, bonusDiamonds: Long = 1L) {
    val opKey = "daily_pack"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      opsRepo.claimDailyFreePack(tokens, bonusDiamonds).fold(
        onSuccess = { (newCoins, newDiamonds) ->
          setBusy(opKey, false, success = "پک روزانه دریافت شد! FC Coin: $newCoins | الماس: $newDiamonds")
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updateProfile(displayName: String, avatarUrl: String?) {
    val opKey = "save_username"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.updateDisplayNameAndAvatar(displayName, avatarUrl).fold(
        onSuccess = { setBusy(opKey, false, success = "نام مربی با موفقیت به‌روزرسانی شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updatePersianUsername(displayName: String, onUpdated: (() -> Unit)? = null) {
    val opKey = "save_username"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.updatePersianUsername(displayName).fold(
        onSuccess = { updated ->
          setBusy(opKey, false, success = "نام کاربری فارسی «${updated.displayName}» ثبت شد.")
          onUpdated?.invoke()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updateUserAvatar(persistableAvatarUrl: String?, onDone: ((Boolean) -> Unit)? = null) {
    val opKey = "update_avatar"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.updateUserAvatar(persistableAvatarUrl).fold(
        onSuccess = {
          val msg = if (persistableAvatarUrl == null) "تصویر پروفایل به تصویر پیش‌فرض بازگردانی شد."
          else "تصویر پروفایل با موفقیت ذخیره شد."
          setBusy(opKey, false, success = msg)
          onDone?.invoke(true)
        },
        onFailure = { e ->
          setBusy(opKey, false, error = e.message ?: "خطا در آپلود تصویر پروفایل.")
          onDone?.invoke(false)
        },
      )
    }
  }

  fun updatePrivacySettings(showClubStats: Boolean) {
    val opKey = "save_privacy"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.updatePrivacySettings(showClubStats).fold(
        onSuccess = { setBusy(opKey, false, success = "تنظیمات حریم خصوصی ذخیره شد.") },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun searchCoaches(query: String, allCoaches: List<CoachPublicDto>): List<CoachPublicDto> {
    val clean = query.trim()
    if (clean.isBlank()) return emptyList()
    val normId = PersianIdentityValidator.normalizePublicIdQuery(clean)
    val normNameKey = PersianIdentityValidator.canonicalKey(clean)
    return allCoaches
      .filter { coach ->
        coach.uid != uid && (
          (normId.startsWith("CL-") && coach.publicId.equals(normId, ignoreCase = true)) ||
            (normId.length >= 4 && coach.publicId.contains(normId, ignoreCase = true)) ||
            (normNameKey.isNotBlank() && (
              coach.normalizedUsername.contains(normNameKey) ||
                PersianIdentityValidator.canonicalKey(coach.displayName).contains(normNameKey)
              ))
          )
      }
      .sortedWith(
        compareByDescending<CoachPublicDto> { it.publicId.equals(normId, ignoreCase = true) }
          .thenByDescending { it.normalizedUsername == normNameKey }
          .thenByDescending { it.globalRankScore }
      )
  }

  fun temporarilyDisableAccount(onDisabled: () -> Unit) {
    val opKey = "disable_account"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.temporarilyDisableAccount().fold(
        onSuccess = {
          setBusy(opKey, false, success = "حساب کاربری موقتاً غیرفعال شد.")
          onDisabled()
        },
        onFailure = { e -> setBusy(opKey, false, error = e.message) },
      )
    }
  }

  fun updateEconomyConfig(config: EconomyConfigDto) {
    val opKey = "save_economy"
    if (_feedback.value.isBusyFor(opKey)) return
    viewModelScope.launch {
      setBusy(opKey, true)
      worldRepo.updateEconomyConfig(config).fold(
        onSuccess = { setBusy(opKey, false, success = "تنظیمات اقتصادی سرور ذخیره شد.") },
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
          ClubHubViewModel(uid, worldRepo, opsRepo) as T
      }
  }
}
