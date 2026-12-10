package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.AppStatusConfigDto
import com.example.data.model.UserProfileDto
import com.example.data.repository.DeviceSessionResult
import com.example.data.repository.GameWorldRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class AuthUiState(
  val isRestoringSession: Boolean = true,
  val isLoading: Boolean = false,
  val displayNameInput: String = "",
  val activeProfile: UserProfileDto? = null,
  val bannedProfile: UserProfileDto? = null,
  val conflictDeviceLabel: String? = null,
  val accountDisabledPrompt: Boolean = false,
  val errorMessage: String? = null,
  val infoMessage: String? = null,
)

class AuthViewModel(
  private val worldRepo: GameWorldRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  val appMaintenanceState: StateFlow<AppStatusConfigDto> =
    worldRepo.observeAppMaintenanceStatus()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppStatusConfigDto())

  fun currentAuthEmail(): String? = worldRepo.currentAuthEmail()

  private val auth: FirebaseAuth = Firebase.auth
  private var startupChecked = false

  private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    if (firebaseAuth.currentUser == null && (_uiState.value.activeProfile != null || _uiState.value.bannedProfile != null)) {
      _uiState.update {
        it.copy(
          activeProfile = null,
          bannedProfile = null,
          conflictDeviceLabel = null,
          accountDisabledPrompt = false,
        )
      }
    }
  }

  init {
    auth.addAuthStateListener(authListener)
  }

  override fun onCleared() {
    auth.removeAuthStateListener(authListener)
    super.onCleared()
  }

  fun onDisplayNameChange(name: String) {
    _uiState.update { it.copy(displayNameInput = name, errorMessage = null) }
  }

  fun dismissBanner() {
    _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
  }

  fun attemptAutoSignIn(context: Context) {
    if (startupChecked) return
    startupChecked = true
    viewModelScope.launch {
      val currentUser = auth.currentUser
      if (currentUser != null) {
        completeFirebaseSession(forceTakeover = false)
        return@launch
      }

      val hadLocalSession = runCatching { worldRepo.sessionStore.activeUserIdFlow.first() }.getOrNull() != null
      if (!hadLocalSession) {
        _uiState.update { it.copy(isRestoringSession = false) }
        return@launch
      }

      val credentialManager = CredentialManager.create(context)
      try {
        val clientId = context.getString(R.string.default_web_client_id)
        val googleIdOption =
          GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(clientId)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val credResult = withTimeoutOrNull(2500L) { credentialManager.getCredential(context, request) }
        val firebaseCred = credResult?.let { extractGoogleCredential(it) }
        if (firebaseCred != null) {
          auth.signInWithCredential(firebaseCred).await()
          completeFirebaseSession(forceTakeover = false)
        } else {
          _uiState.update { it.copy(isRestoringSession = false) }
        }
      } catch (_: NoCredentialException) {
        _uiState.update { it.copy(isRestoringSession = false) }
      } catch (_: GetCredentialCancellationException) {
        _uiState.update { it.copy(isRestoringSession = false) }
      } catch (e: GetCredentialException) {
        Log.d("AuthViewModel", "Silent Google Sign-In skipped: ${e.message}")
        _uiState.update { it.copy(isRestoringSession = false) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.d("AuthViewModel", "Startup sign-in skipped: ${e.message}")
        _uiState.update { it.copy(isRestoringSession = false) }
      }
    }
  }

  fun signInWithGoogle(activityContext: Context) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
      try {
        val clientId = activityContext.getString(R.string.default_web_client_id)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        val credentialManager = CredentialManager.create(activityContext)
        val credResult = credentialManager.getCredential(activityContext as Activity, request)
        val firebaseCred = extractGoogleCredential(credResult)
        if (firebaseCred == null) {
          _uiState.update {
            it.copy(isLoading = false, errorMessage = "دریافت اعتبار حساب گوگل ناموفق بود.")
          }
          return@launch
        }
        auth.signInWithCredential(firebaseCred).await()
        completeFirebaseSession(forceTakeover = false)
      } catch (e: GetCredentialCancellationException) {
        Log.w("AuthViewModel", "Google Sign-In cancelled or dismissed: ${e.message}", e)
        _uiState.update {
          it.copy(
            isLoading = false,
            infoMessage = "ورود با گوگل لغو شد. برای ورود دوباره روی دکمه ورود بزنید.",
          )
        }
      } catch (e: GetCredentialException) {
        Log.e("AuthViewModel", "CredentialManager failure", e)
        _uiState.update { it.copy(isLoading = false, errorMessage = formatCredentialError(e)) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("AuthViewModel", "Google Sign-In failure", e)
        _uiState.update { it.copy(isLoading = false, errorMessage = formatAuthError(e)) }
      }
    }
  }

  fun confirmDeviceTakeover() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      completeFirebaseSession(forceTakeover = true)
    }
  }

  fun cancelConflictOrDisabled(context: Context) {
    logout(context)
  }

  private suspend fun completeFirebaseSession(forceTakeover: Boolean) {
    val preferredName = _uiState.value.displayNameInput.trim().takeIf { it.isNotEmpty() }
    val sessionRes = worldRepo.signInOrRegisterUserProfile(preferredName, forceTakeover)
    sessionRes.fold(
      onSuccess = { status ->
        when (status) {
          is DeviceSessionResult.Active -> {
            _uiState.update {
              it.copy(
                isRestoringSession = false,
                isLoading = false,
                activeProfile = status.profile,
                bannedProfile = null,
                conflictDeviceLabel = null,
                accountDisabledPrompt = false,
                errorMessage = null,
              )
            }
            viewModelScope.launch(Dispatchers.IO) {
              worldRepo.ensureWorldBootstrapped()
            }
          }
          is DeviceSessionResult.Conflict -> {
            _uiState.update {
              it.copy(
                isRestoringSession = false,
                isLoading = false,
                activeProfile = null,
                bannedProfile = null,
                conflictDeviceLabel = status.existingDeviceLabel,
                accountDisabledPrompt = false,
              )
            }
          }
          is DeviceSessionResult.Disabled -> {
            _uiState.update {
              it.copy(
                isRestoringSession = false,
                isLoading = false,
                activeProfile = null,
                bannedProfile = null,
                accountDisabledPrompt = true,
              )
            }
          }
          is DeviceSessionResult.Banned -> {
            _uiState.update {
              it.copy(
                isRestoringSession = false,
                isLoading = false,
                activeProfile = null,
                bannedProfile = status.profile,
                conflictDeviceLabel = null,
                accountDisabledPrompt = false,
              )
            }
          }
        }
      },
      onFailure = { err ->
        _uiState.update {
          it.copy(
            isRestoringSession = false,
            isLoading = false,
            errorMessage = err.message ?: "خطا در تکمیل ورود حساب.",
          )
        }
      },
    )
  }

  private fun extractGoogleCredential(response: GetCredentialResponse) =
    when (val cred = response.credential) {
      is CustomCredential -> {
        if (cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
          GoogleAuthProvider.getCredential(tokenCred.idToken, null)
        } else null
      }
      else -> null
    }

  private fun formatCredentialError(e: GetCredentialException): String {
    val msg = e.localizedMessage ?: e.message.orEmpty()
    return when {
      msg.contains("28444") || msg.contains("Developer console", ignoreCase = true) ->
        "تنظیمات OAuth اندروید یا SHA-1 با کنسول فایربیس هم‌خوان نیست."
      msg.contains("NoCredential", ignoreCase = true) ->
        "هیچ حساب گوگلی روی دستگاه یافت نشد."
      else -> "خطا در پنجره ورود گوگل: ${msg.take(160)}"
    }
  }

  private fun formatAuthError(e: Exception): String {
    val msg = (e.localizedMessage ?: e.message.orEmpty()).lowercase()
    return when {
      e is FirebaseNetworkException || msg.contains("network") || msg.contains("timeout") ->
        "خطا در اتصال اینترنت به سرور احراز هویت."
      e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
        "ورود با گوگل در پروژه فایربیس فعال نیست."
      else -> "خطا در ورود با گوگل: ${(e.localizedMessage ?: "نامشخص").take(160)}"
    }
  }

  fun logout(context: Context, onBeforeSignOut: () -> Unit = {}) {
    onBeforeSignOut()
    viewModelScope.launch {
      withContext(NonCancellable) {
        runCatching {
          CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
        runCatching { worldRepo.sessionStore.clearSession() }
        auth.signOut()
      }
      _uiState.update {
        AuthUiState(
          isRestoringSession = false,
          infoMessage = "با موفقیت از حساب خود خارج شدید.",
        )
      }
    }
  }

  companion object {
    fun factory(worldRepo: GameWorldRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(worldRepo) as T
      }
  }
}
