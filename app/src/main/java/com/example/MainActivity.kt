package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SessionStore
import com.example.data.model.AdminAccessPolicy
import com.example.data.repository.GameOperationsRepository
import com.example.data.repository.GameWorldRepository
import com.example.ui.components.AuthenticatedGameShell
import com.example.ui.components.BannedAccountScreen
import com.example.ui.components.FloatingFeedbackOverlay
import com.example.ui.components.MaintenanceBlockedScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.*
import com.example.ui.viewmodel.*
import com.example.util.configureAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class GameRoute(val titleFa: String) {
  DASHBOARD("باشگاه"),
  LINEUP("ترکیب"),
  PLAYERS("بازیکنان"),
  PLAYER_TRAINING("تمرین بازیکن"),
  TRAINING("باشگاه تمرینی"),
  COACHES("مربیان تمرین"),
  FINANCIAL("داشبورد مالی"),
  MATCHES("مسابقات"),
  TABLE("جدول"),
  TRANSFERS("انتقالات"),
  STADIUM("ورزشگاه"),
  NEWS("اخبار"),
  ADMIN("مدیریت"),
  RESUME("رزومه"),
  SETTINGS("تنظیمات"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()

    val sessionStore = SessionStore(applicationContext)
    val firestore = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
    val auth = FirebaseAuth.getInstance()
    val worldRepo = GameWorldRepository(firestore, auth, sessionStore)
    val opsRepo = GameOperationsRepository(firestore, auth)

    setContent {
      val activeUserId by sessionStore.activeUserIdFlow.collectAsStateWithLifecycle(initialValue = null)
      val themePrefs by sessionStore.themePreferencesFlow(activeUserId).collectAsStateWithLifecycle(initialValue = ThemePreferences())
      val scope = rememberCoroutineScope()

      FootballManagerTheme(themeMode = themePrefs.mode, palette = themePrefs.palette) {
        FootballManagerAppRoot(
          worldRepo = worldRepo,
          opsRepo = opsRepo,
          themePrefs = themePrefs,
          onSelectThemePalette = { p -> scope.launch { sessionStore.saveThemePalette(activeUserId, p) } },
          onSelectThemeMode = { m -> scope.launch { sessionStore.saveThemeMode(activeUserId, m) } },
          onSelectBackgroundStyle = { b -> scope.launch { sessionStore.saveBackgroundStyle(activeUserId, b) } },
        )
      }
    }
  }
}

@Composable
private fun FootballManagerAppRoot(
  worldRepo: GameWorldRepository,
  opsRepo: GameOperationsRepository,
  themePrefs: ThemePreferences,
  onSelectThemePalette: (ThemePalette) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
) {
  val context = LocalContext.current
  val authVm: AuthViewModel = viewModel(factory = AuthViewModel.factory(worldRepo))
  val authState by authVm.uiState.collectAsStateWithLifecycle()
  val maintenanceConfig by authVm.appMaintenanceState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) { authVm.attemptAutoSignIn(context) }

  StadiumBackgroundLayer(backgroundStyle = themePrefs.background) {
    when {
      authState.isRestoringSession -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      authState.bannedProfile != null -> {
        BannedAccountScreen(
          profile = authState.bannedProfile!!,
          onLogout = { authVm.logout(context) },
        )
      }
      authState.activeProfile == null -> {
        val showMaintenanceOnLogin =
          maintenanceConfig.isVersionBlocked(BuildConfig.VERSION_CODE) &&
            authState.conflictDeviceLabel == null &&
            !authState.accountDisabledPrompt
        if (showMaintenanceOnLogin) {
          Box(modifier = Modifier.fillMaxSize()) {
            MaintenanceBlockedScreen(
              config = maintenanceConfig,
              onSignInForAdminCheck = { authVm.signInWithGoogle(context) },
            )
            FloatingFeedbackOverlay(
              errorMessage = authState.errorMessage,
              successMessage = authState.infoMessage,
              onDismiss = authVm::dismissBanner,
              modifier = Modifier.align(Alignment.BottomCenter),
            )
          }
        } else {
          LoginScreen(
            uiState = authState,
            themePrefs = themePrefs,
            onSelectPalette = onSelectThemePalette,
            onSelectMode = onSelectThemeMode,
            onSelectBackground = onSelectBackgroundStyle,
            onDisplayNameChange = authVm::onDisplayNameChange,
            onGoogleSignIn = { authVm.signInWithGoogle(context) },
            onConfirmTakeover = authVm::confirmDeviceTakeover,
            onCancelConflict = { authVm.cancelConflictOrDisabled(context) },
            onDismissBanner = authVm::dismissBanner,
          )
        }
      }
      else -> {
        val initialProfile = authState.activeProfile!!
        val initialIsAdmin = AdminAccessPolicy.isGameAdmin(initialProfile, authVm.currentAuthEmail())
        if (!initialIsAdmin && maintenanceConfig.isVersionBlocked(BuildConfig.VERSION_CODE)) {
          MaintenanceBlockedScreen(
            config = maintenanceConfig,
            onLogout = { authVm.logout(context) },
          )
        } else {
          key(initialProfile.uid) {
            val hubVm: ClubHubViewModel = viewModel(key = initialProfile.uid, factory = ClubHubViewModel.factory(initialProfile.uid, worldRepo, opsRepo))
            val matchVm: MatchAndSquadViewModel = viewModel(key = "${initialProfile.uid}_m", factory = MatchAndSquadViewModel.factory(initialProfile.uid, worldRepo, opsRepo))
            val marketVm: MarketAndSocialViewModel = viewModel(key = "${initialProfile.uid}_s", factory = MarketAndSocialViewModel.factory(initialProfile.uid, opsRepo))

            AuthenticatedGameShell(
              uid = initialProfile.uid,
              initialProfile = initialProfile,
              hubVm = hubVm,
              matchVm = matchVm,
              marketVm = marketVm,
              themePrefs = themePrefs,
              onSelectThemePalette = onSelectThemePalette,
              onSelectThemeMode = onSelectThemeMode,
              onSelectBackgroundStyle = onSelectBackgroundStyle,
              onLogout = { authVm.logout(context) },
            )
          }
        }
      }
    }
  }
}
