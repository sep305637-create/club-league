package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.GameRoute
import com.example.R
import com.example.data.model.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.*
import com.example.util.JalaliCalendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedGameShell(
  uid: String,
  initialProfile: UserProfileDto,
  hubVm: ClubHubViewModel,
  matchVm: MatchAndSquadViewModel,
  marketVm: MarketAndSocialViewModel,
  themePrefs: ThemePreferences,
  onSelectThemePalette: (ThemePalette) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
  onLogout: () -> Unit,
) {
  val liveProfileState by hubVm.userProfileState.collectAsStateWithLifecycle()
  val profile = (liveProfileState as? UiState.Success)?.data ?: initialProfile

  val leaguesState by hubVm.leaguesState.collectAsStateWithLifecycle()
  val clubsState by hubVm.clubsState.collectAsStateWithLifecycle()
  val playersState by hubVm.playersState.collectAsStateWithLifecycle()
  val coachesPublicState by hubVm.coachesPublicState.collectAsStateWithLifecycle()
  val seasons by hubVm.seasonsState.collectAsStateWithLifecycle()
  val economy by hubVm.economyConfigState.collectAsStateWithLifecycle()
  val loginHistory by hubVm.loginHistoryState.collectAsStateWithLifecycle()
  val ledgerEntries by hubVm.ledgerState.collectAsStateWithLifecycle()
  val selectedLeagueCode by hubVm.selectedLeagueCode.collectAsStateWithLifecycle()
  val hubFeedback by hubVm.feedback.collectAsStateWithLifecycle()
  val maintenanceConfig by hubVm.appMaintenanceState.collectAsStateWithLifecycle()
  val allUsersForAdmin by hubVm.allUsersForAdminState.collectAsStateWithLifecycle()
  val isGameAdmin by hubVm.isGameAdminState.collectAsStateWithLifecycle()

  val matchesState by matchVm.matchesState.collectAsStateWithLifecycle()
  val myCoaches by matchVm.myCoachesState.collectAsStateWithLifecycle()
  val trainingLogs by matchVm.trainingLogsState.collectAsStateWithLifecycle()
  val matchFeedback by matchVm.feedback.collectAsStateWithLifecycle()

  val transferOffers by marketVm.transferOffersState.collectAsStateWithLifecycle()
  val loans by marketVm.loansState.collectAsStateWithLifecycle()
  val transferHistory by marketVm.transferHistoryState.collectAsStateWithLifecycle()
  val news by marketVm.newsState.collectAsStateWithLifecycle()
  val friendlyRequests by marketVm.friendlyRequestsState.collectAsStateWithLifecycle()
  val unreadNotificationsCount by marketVm.unreadNotificationsCount.collectAsStateWithLifecycle()
  val marketFeedback by marketVm.feedback.collectAsStateWithLifecycle()

  if (!isGameAdmin && profile.banned) {
    BannedAccountScreen(profile = profile, onLogout = onLogout)
    return
  }
  if (!isGameAdmin && maintenanceConfig.isVersionBlocked(BuildConfig.VERSION_CODE)) {
    MaintenanceBlockedScreen(config = maintenanceConfig, onLogout = onLogout)
    return
  }

  val leagues = (leaguesState as? UiState.Success)?.data.orEmpty()
  val allClubs = (clubsState as? UiState.Success)?.data.orEmpty()
  val allPlayers = (playersState as? UiState.Success)?.data.orEmpty()
  val coachesPublic = (coachesPublicState as? UiState.Success)?.data.orEmpty()
  val matches = (matchesState as? UiState.Success)?.data.orEmpty()

  var currentRoute by remember { mutableStateOf(GameRoute.DASHBOARD) }
  var focusedTrainingPlayerId by remember { mutableStateOf<String?>(null) }
  var showTutorialDialog by remember { mutableStateOf(false) }
  var showNotificationsDialog by remember { mutableStateOf(false) }
  var selectedClubForProfile by remember { mutableStateOf<ClubDto?>(null) }

  val worldDataReady =
    matchesState is UiState.Success &&
      clubsState is UiState.Success &&
      playersState is UiState.Success &&
      leaguesState is UiState.Success
  val latestWorldDataReady by rememberUpdatedState(worldDataReady)
  val latestMatches by rememberUpdatedState(matches)
  val latestClubs by rememberUpdatedState(allClubs)
  val latestPlayers by rememberUpdatedState(allPlayers)
  val lifecycleOwner = LocalLifecycleOwner.current

  LaunchedEffect(worldDataReady, matches, allClubs, allPlayers, leagues) {
    if (matches.isNotEmpty()) {
      matchVm.syncFriendlyKickoffTimes(matches)
      if (worldDataReady && allClubs.isNotEmpty() && allPlayers.isNotEmpty()) {
        matchVm.syncAutomaticMatches(matches, allClubs, allPlayers)
        marketVm.syncLeagueRewardsAndAwards(allClubs, allPlayers, matches, leagues)
      }
    }
  }

  LaunchedEffect(profile.leagueCode, leagues) {
    val activeUserLeague = leagues.firstOrNull { it.code == profile.leagueCode && it.active }
    if (activeUserLeague != null) {
      hubVm.syncLeagueSchedule(activeUserLeague.code)
    }
  }

  DisposableEffect(lifecycleOwner, uid) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME &&
        latestWorldDataReady &&
        latestMatches.isNotEmpty() &&
        latestClubs.isNotEmpty() &&
        latestPlayers.isNotEmpty()
      ) {
        matchVm.syncAutomaticMatches(latestMatches, latestClubs, latestPlayers)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(uid) {
    while (true) {
      kotlinx.coroutines.delay(3_000L)
      val curMatches = latestMatches
      val curClubs = latestClubs
      val curPlayers = latestPlayers
      if (latestWorldDataReady && curMatches.isNotEmpty() && curClubs.isNotEmpty() && curPlayers.isNotEmpty()) {
        matchVm.syncAutomaticMatches(curMatches, curClubs, curPlayers)
      }
    }
  }

  if (showTutorialDialog) TutorialGuideDialog(onDismiss = { showTutorialDialog = false })

  if (profile.needsPersianName) {
    PersianUsernameSetupDialog(
      currentName = profile.displayName,
      feedback = hubFeedback,
      onSubmit = { newName -> hubVm.updatePersianUsername(newName) },
    )
  }

  val primaryTabs = listOf(
    GameRoute.DASHBOARD to Icons.Rounded.Home,
    GameRoute.MATCHES to Icons.Rounded.SportsSoccer,
    GameRoute.LINEUP to Icons.Rounded.Tune,
    GameRoute.TRANSFERS to Icons.Rounded.SwapHoriz,
    GameRoute.SETTINGS to Icons.Rounded.Settings,
  )

  if (profile.clubId.isNullOrBlank()) {
    OnboardingClubSelectionScaffold(
      profile = profile,
      leagues = leagues,
      allClubs = allClubs,
      selectedLeagueCode = selectedLeagueCode,
      feedback = hubFeedback,
      isAdmin = isGameAdmin,
      canClaimClub = { club -> AdminAccessPolicy.canClaimClub(club.id, profile, profile.privateEmail) && (isGameAdmin || club.id != AdminAccessPolicy.PROTECTED_CLUB_ID) },
      onOpenTutorial = { showTutorialDialog = true },
      onLogout = onLogout,
      onSelectLeague = { hubVm.selectLeague(it) },
      onCheckActivation = { hubVm.checkLeagueActivation(it) },
      onClaimClub = { club -> hubVm.claimClub(club) { currentRoute = GameRoute.DASHBOARD } },
      onClearFeedback = hubVm::clearFeedback,
    )
    return
  }

  val myClub = remember(allClubs, profile.clubId) { allClubs.find { it.id == profile.clubId } }
  val myLeague = remember(leagues, myClub?.leagueCode, profile.leagueCode) {
    leagues.find { it.code == (myClub?.leagueCode ?: profile.leagueCode) }
  }
  val mySquad = remember(allPlayers, myClub?.id) {
    val cid = myClub?.id
    if (cid == null) emptyList() else allPlayers.filter { it.clubId == cid && !it.retired }
  }
  val nextMatch = remember(matches, myClub?.id) {
    val cid = myClub?.id
    if (cid == null) null else matches.firstOrNull { (it.homeClubId == cid || it.awayClubId == cid) && it.status != "completed" }
  }
  val activeCoachSpec = remember(myClub?.activeCoachId, myCoaches) {
    val activeCatalogId = myClub?.activeCoachId ?: myCoaches.firstOrNull { it.active }?.catalogCoachId
    CoachesCatalog.findById(activeCatalogId)
  }

  if (showNotificationsDialog) {
    NotificationsAndFriendlyDialog(
      uid = uid,
      friendlyRequests = friendlyRequests,
      transferOffers = transferOffers,
      isBusy = marketFeedback.isBusy,
      isBusyFor = marketFeedback::isBusyFor,
      onRespondFriendly = marketVm::respondToFriendlyRequest,
      onAckTransferOffer = marketVm::ackTransferOffer,
      onDismiss = { showNotificationsDialog = false },
    )
  }

  selectedClubForProfile?.let { targetClub ->
    TeamAndManagerProfileDialog(
      club = targetClub,
      myClub = myClub,
      currentUid = uid,
      league = leagues.find { it.code == targetClub.leagueCode },
      allClubs = allClubs,
      clubPlayers = allPlayers,
      clubMatches = matches,
      coachesPublic = coachesPublic,
      economy = economy,
      isAdmin = isGameAdmin,
      isBusy = marketFeedback.isBusy,
      allUsersForAdmin = allUsersForAdmin,
      onGiftCurrency = { recipientUids, coinDelta, diamondDelta, noteFa, onDone ->
        marketVm.giftOrAdjustCurrencyToUsers(recipientUids, coinDelta, diamondDelta, noteFa, onDone)
      },
      onSetBanStatus = { targetUid, banned, reasonFa, onDone ->
        marketVm.setUserBanStatus(targetUid, banned, reasonFa, onDone)
      },
      onOpenOtherClubProfile = { other -> selectedClubForProfile = other },
      onSendFriendlyRequest = { fromClub, toClub, fee -> marketVm.sendFriendlyRequest(fromClub, toClub, profile.displayName, fee) },
      onDismiss = { selectedClubForProfile = null },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = ClubDeepGreen.copy(alpha = 0.96f),
            titleContentColor = ClubCream,
            navigationIconContentColor = ClubCream,
            actionIconContentColor = ClubCream,
          ),
          title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              if (myClub != null) {
                ClubLogoBadge(clubId = myClub.id, clubNameFa = myClub.nameFa, shortCode = myClub.shortCode, size = 36.dp)
              } else {
                Image(painter = painterResource(id = R.drawable.logo_club_league), contentDescription = "لوگوی کلاب لیگ", contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(CircleShape))
              }
              Column {
                Text(myClub?.nameFa ?: "کلاب لیگ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClubCream, maxLines = 1)
                Text(currentRoute.titleFa, style = MaterialTheme.typography.labelSmall, color = ClubCream.copy(alpha = 0.82f), maxLines = 1)
              }
            }
          },
          navigationIcon = {
            if (currentRoute != GameRoute.DASHBOARD) {
              IconButton(onClick = { currentRoute = GameRoute.DASHBOARD }, modifier = Modifier.size(48.dp).testTag("topbar_back_home_btn")) {
                Icon(Icons.Rounded.Home, contentDescription = "بازگشت به خانه")
              }
            }
          },
          actions = {
            TextButton(onClick = { showTutorialDialog = true }, colors = ButtonDefaults.textButtonColors(contentColor = ClubCream), contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.heightIn(min = 48.dp).testTag("topbar_tutorial_btn")) {
              Icon(Icons.Rounded.Lightbulb, contentDescription = "آموزش", tint = ClubGoldAccent, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("آموزش", fontWeight = FontWeight.Bold, maxLines = 1)
            }
            IconButton(onClick = { showNotificationsDialog = true }, modifier = Modifier.size(48.dp).testTag("topbar_notifications_btn")) {
              BadgedBox(badge = { if (unreadNotificationsCount > 0) Badge { Text(JalaliCalendar.toPersianDigits(unreadNotificationsCount.toString())) } }) {
                Icon(Icons.Rounded.Notifications, contentDescription = "اعلان‌ها و بازی‌های دوستانه", tint = ClubCream)
              }
            }
            ThemeQuickControls(themePrefs = themePrefs, onSelectPalette = onSelectThemePalette, onSelectMode = onSelectThemeMode, onSelectBackground = onSelectBackgroundStyle, compact = true)
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary, tonalElevation = 0.dp) {
              primaryTabs.forEach { (route, icon) ->
                NavigationBarItem(
                  selected = currentRoute == route,
                  onClick = { currentRoute = route },
                  icon = { Icon(icon, contentDescription = route.titleFa) },
                  label = { Text(route.titleFa, maxLines = 1) },
                  modifier = Modifier.testTag("nav_${route.name.lowercase()}"),
                )
              }
            }
          }
        }
      },
    ) { pad ->
      Row(modifier = Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary) {
            primaryTabs.forEach { (route, icon) ->
              NavigationRailItem(
                selected = currentRoute == route,
                onClick = { currentRoute = route },
                icon = { Icon(icon, contentDescription = route.titleFa) },
                label = { Text(route.titleFa) },
                modifier = Modifier.testTag("rail_${route.name.lowercase()}"),
              )
            }
          }
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
          Box(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            when (currentRoute) {
              GameRoute.DASHBOARD -> ClubDashboardScreen(
                profile = profile, club = myClub, league = myLeague, nextMatch = nextMatch, squadCount = mySquad.size,
                isAdmin = isGameAdmin,
                feedback = hubFeedback, onClearFeedback = hubVm::clearFeedback, onCompleteTutorial = hubVm::markTutorialCompleted,
                onNavigateLineup = { currentRoute = GameRoute.LINEUP }, onNavigatePlayers = { currentRoute = GameRoute.PLAYERS },
                onNavigateTraining = { currentRoute = GameRoute.TRAINING }, onNavigateMatches = { currentRoute = GameRoute.MATCHES },
                onNavigateTable = { currentRoute = GameRoute.TABLE }, onNavigateTransfers = { currentRoute = GameRoute.TRANSFERS },
                onNavigateStadium = { currentRoute = GameRoute.STADIUM }, onNavigateNews = { currentRoute = GameRoute.NEWS },
                onNavigateResume = { currentRoute = GameRoute.RESUME },
                onNavigateCoaches = { currentRoute = GameRoute.COACHES }, onNavigateFinancial = { currentRoute = GameRoute.FINANCIAL },
                onNavigateAdmin = { if (isGameAdmin) currentRoute = GameRoute.ADMIN },
              )
              GameRoute.LINEUP -> LineupTacticsScreen(
                myClub = myClub, squad = mySquad, scheduledMatches = matches,
                fcTokenBalance = profile.fcTokenBalance, diamondBalance = profile.diamondBalance,
                feedback = matchFeedback,
                onSaveMatchLineup = matchVm::saveMatchLineup, onSaveClubDefaultLineup = matchVm::saveClubDefaultLineup,
                onUpdatePlayerShirtNumber = matchVm::updatePlayerShirtNumber,
                onGiveEnergyDrinkTier = matchVm::giveEnergyDrinkTier,
                onClearFeedback = matchVm::clearFeedback,
                onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.PLAYERS -> PlayersScreen(
                squad = mySquad, economy = economy, leagueQualityTier = myLeague?.qualityTier ?: 0.90, feedback = matchFeedback,
                onOpenPlayerTraining = { player -> focusedTrainingPlayerId = player.id; currentRoute = GameRoute.PLAYER_TRAINING },
                onGiveEnergyDrink = matchVm::giveEnergyDrink, onRenewContract = matchVm::renewContract,
                onReleaseFree = matchVm::releasePlayerFree, onListPlayerForTransfer = matchVm::listPlayerForTransfer,
                onClearFeedback = matchVm::clearFeedback, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.PLAYER_TRAINING -> PlayerTrainingDetailScreen(
                myClub = myClub, squad = mySquad, initialPlayerId = focusedTrainingPlayerId, activeCoach = activeCoachSpec,
                feedback = matchFeedback, onRunTrainingSession = matchVm::runTrainingSession,
                onOpenTrainingClub = { currentRoute = GameRoute.TRAINING }, onOpenCoaches = { currentRoute = GameRoute.COACHES },
                onClearFeedback = matchVm::clearFeedback, onBack = { currentRoute = GameRoute.PLAYERS },
              )
              GameRoute.TRAINING -> TrainingClubScreen(
                myClub = myClub, squad = mySquad, activeCoach = activeCoachSpec, logs = trainingLogs, feedback = matchFeedback,
                onUpgradeTrainingClub = matchVm::upgradeTrainingClubLevel,
                onOpenPlayerTraining = { focusedTrainingPlayerId = null; currentRoute = GameRoute.PLAYER_TRAINING },
                onOpenCoaches = { currentRoute = GameRoute.COACHES }, onAdvanceEndOfSeasonAging = matchVm::advanceEndOfSeasonAging,
                onClearFeedback = matchVm::clearFeedback, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.COACHES -> CoachesScreen(
                myClub = myClub, ownedCoaches = myCoaches, feedback = matchFeedback,
                onBuyCoach = matchVm::buyFixedCoach, onActivateCoach = matchVm::activateOwnedCoach,
                onDismissCoach = matchVm::dismissOwnedCoach, onClearFeedback = matchVm::clearFeedback,
                onBack = { currentRoute = GameRoute.TRAINING },
              )
              GameRoute.FINANCIAL -> FinancialDashboardScreen(
                profile = profile, ledgerEntries = ledgerEntries, feedback = matchFeedback,
                onClearFeedback = matchVm::clearFeedback, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.MATCHES -> MatchesScreen(
                myClub = myClub, allClubs = allClubs, allPlayers = allPlayers, matches = matches, economy = economy,
                pendingNotificationsCount = unreadNotificationsCount, feedback = matchFeedback,
                onScheduleFriendly = matchVm::scheduleFriendly,
                onOpenNotifications = { showNotificationsDialog = true },
                onOpenClubProfile = { selectedClubForProfile = it }, onClearFeedback = matchVm::clearFeedback,
                onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.TABLE -> LeagueTableScreen(
                leagues = leagues, clubs = allClubs, allPlayers = allPlayers, matches = matches, seasons = seasons,
                defaultLeagueCode = myClub?.leagueCode, onSyncLeagueSchedule = hubVm::syncLeagueSchedule,
                onOpenClubProfile = { selectedClubForProfile = it }, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.TRANSFERS -> TransfersScreen(
                uid = uid, myClub = myClub, leagues = leagues, allClubs = allClubs, allPlayers = allPlayers,
                offers = transferOffers, loans = loans, history = transferHistory, seasons = seasons, feedback = marketFeedback,
                isAdmin = isGameAdmin,
                onCreateCustomFreeAgent = marketVm::createCustomFreeAgent,
                onDeleteFreeAgent = marketVm::deleteFreeAgent,
                onBuyPlayerDirect = marketVm::buyPlayerDirect, onSendOffer = marketVm::sendTransferOffer,
                onRespondOffer = marketVm::respondToOffer, onAckOffer = marketVm::ackTransferOffer,
                onSelectClubProfile = { selectedClubForProfile = it }, onSignFreeAgent = marketVm::signFreeAgent,
                onRecallLoan = marketVm::recallLoan, onClearFeedback = marketVm::clearFeedback,
                onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.STADIUM -> StadiumScreen(
                myClub = myClub, economy = economy, feedback = marketFeedback,
                onRenameOrUpgrade = marketVm::renameOrUpgradeStadium, onClearFeedback = marketVm::clearFeedback,
                onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.NEWS -> NewsScreen(
                profile = profile, leagues = leagues, allClubs = allClubs, allPlayers = allPlayers,
                matches = matches, coachesPublic = coachesPublic, news = news, feedback = marketFeedback,
                isAdmin = isGameAdmin,
                onPublishAnnouncement = marketVm::publishAnnouncement,
                onDeleteNews = marketVm::deleteNewsItem,
                onLikeNews = marketVm::likeNews,
                onClearFeedback = marketVm::clearFeedback, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.ADMIN -> {
                if (isGameAdmin) {
                  AdminControlPanelScreen(
                    users = allUsersForAdmin,
                    clubs = allClubs,
                    maintenanceConfig = maintenanceConfig,
                    feedback = marketFeedback,
                    onPublishAnnouncement = marketVm::publishAnnouncement,
                    onCreateFreeAgent = marketVm::createCustomFreeAgent,
                    onGiftCurrency = marketVm::giftOrAdjustCurrencyToUsers,
                    onSetBanStatus = marketVm::setUserBanStatus,
                    onSaveMaintenance = marketVm::updateAppMaintenanceStatus,
                    onBack = { currentRoute = GameRoute.DASHBOARD },
                  )
                } else {
                  LaunchedEffect(Unit) { currentRoute = GameRoute.DASHBOARD }
                }
              }
              GameRoute.RESUME -> ProfileResumeScreen(
                uid = uid, profile = profile, myClub = myClub, leagues = leagues, allClubs = allClubs,
                allMatches = matches, coachesPublic = coachesPublic, feedback = marketFeedback,
                isAdmin = isGameAdmin, allUsersForAdmin = allUsersForAdmin,
                onSendCoachingOffer = marketVm::sendCoachingOffer,
                onGiftCurrency = marketVm::giftOrAdjustCurrencyToUsers,
                onSetBanStatus = marketVm::setUserBanStatus,
                onReportUser = { coach, reason -> marketVm.reportUser(coach.uid, reason) },
                onOpenClubProfile = { selectedClubForProfile = it },
                onClearFeedback = marketVm::clearFeedback, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
              GameRoute.SETTINGS -> SettingsShopScreen(
                profile = profile, myClub = myClub, leagues = leagues, economy = economy,
                loginHistory = loginHistory, themePrefs = themePrefs,
                isAdmin = isGameAdmin,
                feedback = hubFeedback, onSelectThemePalette = onSelectThemePalette, onSelectThemeMode = onSelectThemeMode,
                onSelectBackgroundStyle = onSelectBackgroundStyle,
                onUpdatePersianUsername = { hubVm.updatePersianUsername(it) },
                onUpdateUserAvatar = { uri, onDone -> hubVm.updateUserAvatar(uri, onDone) },
                onUpdatePrivacySettings = hubVm::updatePrivacySettings,
                onOpenAdminPanel = { if (isGameAdmin) currentRoute = GameRoute.ADMIN },
                onClaimDailyPack = hubVm::claimDailyFreePack,
                onTemporarilyDisableAccount = { hubVm.temporarilyDisableAccount(onLogout) },
                onSaveEconomyConfig = hubVm::updateEconomyConfig,
                onReportLocalError = hubVm::reportError,
                onClearFeedback = hubVm::clearFeedback,
                onLogout = onLogout, onBack = { currentRoute = GameRoute.DASHBOARD },
              )
            }
          }

          val activeNotice = remember(hubFeedback, matchFeedback, marketFeedback) {
            selectLatestFeedbackNotice(hubFeedback, matchFeedback, marketFeedback)
          }
          FloatingFeedbackOverlay(
            errorMessage = activeNotice?.takeIf { it.isError }?.message,
            successMessage = activeNotice?.takeIf { !it.isError }?.message,
            messageKey = activeNotice?.key.orEmpty(),
            onDismiss = {
              hubVm.clearFeedback()
              matchVm.clearFeedback()
              marketVm.clearFeedback()
            },
            modifier = Modifier.align(Alignment.BottomCenter),
          )
        }
      }
    }
  }
}
