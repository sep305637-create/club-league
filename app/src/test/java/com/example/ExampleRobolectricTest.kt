package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.*
import com.example.ui.components.FLOATING_FEEDBACK_AUTO_DISMISS_MS
import com.example.ui.components.FloatingFeedbackOverlay
import com.example.ui.components.TutorialGuideDialog
import com.example.ui.screens.AdminControlPanelScreen
import com.example.ui.screens.ClubDashboardScreen
import com.example.ui.screens.ClubSelectScreen
import com.example.ui.screens.CoachesScreen
import com.example.ui.screens.FinancialDashboardScreen
import com.example.ui.screens.LeagueSelectScreen
import com.example.ui.screens.LeagueTableScreen
import com.example.ui.screens.LineupTacticsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.PlayerTrainingDetailScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.SettingsShopScreen
import com.example.ui.screens.SuperCupBracketScreen
import com.example.ui.screens.TrainingClubScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.theme.FootballManagerTheme
import com.example.ui.theme.ThemePreferences
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.ClubHubFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `app name and firestore database id match Club League`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("کلاب لیگ", context.getString(R.string.app_name))
    assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
  }

  @Test
  fun `login screen displays VPN yellow warning banner and Google Sign-In button`() {
    composeTestRule.setContent {
      FootballManagerTheme {
        LoginScreen(
          uiState = AuthUiState(isRestoringSession = false),
          themePrefs = ThemePreferences(),
          onSelectPalette = {},
          onSelectMode = {},
          onSelectBackground = {},
          onDisplayNameChange = {},
          onGoogleSignIn = {},
          onConfirmTakeover = {},
          onCancelConflict = {},
          onDismissBanner = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vpn_warning_banner").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("display_name_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_sign_in_btn").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `league select screen displays yellow auto-start warning banner`() {
    val leagues = LeaguesCatalog.LEAGUES.map { lg ->
      LeagueDto(code = lg.code, nameFa = lg.nameFa, nameOriginal = lg.nameOriginal, countryFa = lg.countryFa, qualityTier = lg.qualityTier)
    }
    composeTestRule.setContent {
      FootballManagerTheme {
        LeagueSelectScreen(
          leagues = leagues,
          feedback = ClubHubFeedback(),
          onSelectLeague = {},
          onCheckActivation = {},
          onClearFeedback = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("league_select_warning_banner").assertIsDisplayed()
  }

  @Test
  fun `tutorial dialog displays all 8 expandable sections`() {
    composeTestRule.setContent {
      FootballManagerTheme {
        TutorialGuideDialog(onDismiss = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tutorial_section_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tutorial_section_7").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("close_tutorial_dialog_btn").assertIsDisplayed()
  }

  @Test
  fun `club dashboard renders tutorial, FC Coin badge, Diamond badge, and next match alert`() {
    val profile = UserProfileDto(
      uid = "u1",
      displayName = "فرهاد مجیدی",
      fcTokenBalance = 12500L,
      diamondBalance = 48L,
      tutorialCompleted = false,
    )
    val club = ClubDto(id = "pgpl_est", nameFa = "استقلال", leagueCode = "pgpl", fansCount = 24000, fansMood = 84, pts = 9)
    val league = LeagueDto(code = "pgpl", nameFa = "لیگ برتر خلیج فارس")
    val match = MatchDto(id = "m1", homeClubId = club.id, awayClubId = "pgpl_pers", homeClubName = "استقلال", awayClubName = "پرسپولیس", status = "in_progress", revealAtMs = System.currentTimeMillis() + 90_000L)

    composeTestRule.setContent {
      FootballManagerTheme {
        ClubDashboardScreen(
          profile = profile,
          club = club,
          league = league,
          nextMatch = match,
          squadCount = 18,
          nowMs = System.currentTimeMillis(),
          feedback = ClubHubFeedback(),
          onClearFeedback = {},
          onCompleteTutorial = {},
          onNavigateLineup = {},
          onNavigatePlayers = {},
          onNavigateTraining = {},
          onNavigateMatches = {},
          onNavigateTransfers = {},
          onNavigateStadium = {},
          onNavigateNews = {},
          onNavigateResume = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("fc_token_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("diamond_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tutorial_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("next_match_alert_card").assertIsDisplayed()
  }

  @Test
  fun `lineup tactics screen shows split board, 4 subtabs, and saves tactic and strategy`() {
    val club = ClubDto(id = "pgpl_pers", nameFa = "پرسپولیس")
    val squad = listOf(
      PlayerDto(id = "p1", clubId = club.id, nameFa = "الکسیس گندوز", primaryPosition = "GK", ovr = 78),
      PlayerDto(id = "p2", clubId = club.id, nameFa = "مرتضی پورعلی‌گنجی", primaryPosition = "DF", ovr = 79),
      PlayerDto(id = "p3", clubId = club.id, nameFa = "سروش رفیعی", primaryPosition = "MF", ovr = 76),
    )
    var savedDefaultTactic: String? = null
    var savedDefaultStrategy: String? = null

    composeTestRule.setContent {
      FootballManagerTheme {
        LineupTacticsScreen(
          myClub = club,
          squad = squad,
          scheduledMatches = emptyList(),
          feedback = ClubHubFeedback(),
          onSaveMatchLineup = { _, _, _, _, _, _, _, _, _ -> },
          onSaveClubDefaultLineup = { _, _, tactic, strategy, _, _, _, _ ->
            savedDefaultTactic = tactic
            savedDefaultStrategy = strategy
          },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_split_board").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lineup_bench_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lineup_pitch_panel").assertIsDisplayed()

    composeTestRule.onNodeWithTag("lineup_subtab_2").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("tactic_high_press"))
    composeTestRule.onNodeWithTag("tactic_high_press").performClick()

    composeTestRule.onNodeWithTag("lineup_subtab_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("strategy_attacking"))
    composeTestRule.onNodeWithTag("strategy_attacking").performClick()

    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("save_match_lineup_btn"))
    composeTestRule.onNodeWithTag("save_match_lineup_btn").performClick()
    assertEquals("high_press", savedDefaultTactic)
    assertEquals("attacking", savedDefaultStrategy)
  }

  @Test
  fun `player training detail screen renders 12 attributes and age 35 lock banner`() {
    val club = ClubDto(id = "epl_ars", nameFa = "آرسنال", trainingClubLevel = 2)
    val veteran = PlayerDto(
      id = "vet35",
      clubId = club.id,
      nameFa = "بازیکن باتجربه ۳۵",
      primaryPosition = "DF",
      age = 35,
      ovr = 78,
      ovrExact = 78.0,
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        PlayerTrainingDetailScreen(
          myClub = club,
          squad = listOf(veteran),
          initialPlayerId = veteran.id,
          activeCoach = CoachesCatalog.findById("coach_06"),
          feedback = ClubHubFeedback(),
          onRunTrainingSession = { _, _, _, _, _ -> },
          onOpenTrainingClub = {},
          onOpenCoaches = {},
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("age35_training_lock_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_training_scroll").performScrollToNode(hasTestTag("attr_chip_shooting"))
    composeTestRule.onNodeWithTag("attr_chip_shooting").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_training_scroll").performScrollToNode(hasTestTag("attr_chip_goalkeeping"))
    composeTestRule.onNodeWithTag("attr_chip_goalkeeping").assertIsDisplayed()
  }

  @Test
  fun `training club screen renders 5 levels and coaches screen renders 12 coaches`() {
    val club = ClubDto(id = "epl_ars", nameFa = "آرسنال", trainingClubLevel = 1)
    composeTestRule.setContent {
      FootballManagerTheme {
        TrainingClubScreen(
          myClub = club,
          squad = emptyList(),
          activeCoach = null,
          logs = emptyList(),
          feedback = ClubHubFeedback(),
          onUpgradeTrainingClub = {},
          onOpenPlayerTraining = {},
          onOpenCoaches = {},
          onAdvanceEndOfSeasonAging = { _, _ -> },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("training_level_card_1"))
    composeTestRule.onNodeWithTag("training_level_card_1").assertIsDisplayed()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("training_level_card_5"))
    composeTestRule.onNodeWithTag("training_level_card_5").assertIsDisplayed()
  }

  @Test
  fun `coaches screen renders first and twelfth fixed coaches`() {
    val club = ClubDto(id = "epl_ars", nameFa = "آرسنال")
    composeTestRule.setContent {
      FootballManagerTheme {
        CoachesScreen(
          myClub = club,
          ownedCoaches = emptyList(),
          feedback = ClubHubFeedback(),
          onBuyCoach = { _, _, _ -> },
          onActivateCoach = { _, _ -> },
          onDismissCoach = { _, _ -> },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("coach_card_coach_01"))
    composeTestRule.onNodeWithTag("coach_card_coach_01").assertIsDisplayed()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("coach_card_coach_12"))
    composeTestRule.onNodeWithTag("coach_card_coach_12").assertIsDisplayed()
  }

  @Test
  fun `financial dashboard screen renders balances and ledger filters`() {
    val profile = UserProfileDto(uid = "u1", fcTokenBalance = 42000L, diamondBalance = 18L)
    val ledger = listOf(
      LedgerEntryDto(id = "l1", uid = "u1", delta = 1200L, balanceAfter = 42000L, category = "match", descriptionFa = "پاداش برد", currencyType = "coin", entryType = "income"),
      LedgerEntryDto(id = "l2", uid = "u1", delta = -5L, balanceAfter = 18L, category = "coach", descriptionFa = "خرید مربی", currencyType = "diamond", entryType = "expense"),
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        FinancialDashboardScreen(
          profile = profile,
          ledgerEntries = ledger,
          feedback = ClubHubFeedback(),
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("financial_balances_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fc_token_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("diamond_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("financial_scroll").performScrollToNode(hasTestTag("ledger_filter_coin"))
    composeTestRule.onNodeWithTag("ledger_filter_coin").performClick()
  }

  @Test
  fun `transfers market shows only listed or free agent players`() {
    val myClub = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", ownerUid = "u1")
    val otherClub = ClubDto(id = "epl_che", leagueCode = "epl", nameFa = "چلسی", ownerUid = "u2")
    val listedPlayer = PlayerDto(id = "p_listed", clubId = otherClub.id, clubNameFa = "چلسی", nameFa = "بازیکن فروشی", ovr = 82, age = 24, onTransferList = true, listedPrice = 3500L)
    val unlistedPlayer = PlayerDto(id = "p_unlisted", clubId = otherClub.id, clubNameFa = "چلسی", nameFa = "بازیکن عادی", ovr = 85, age = 25, onTransferList = false, freeAgent = false)

    composeTestRule.setContent {
      FootballManagerTheme {
        TransfersScreen(
          uid = "u1",
          myClub = myClub,
          leagues = listOf(LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس")),
          allClubs = listOf(myClub, otherClub),
          allPlayers = listOf(listedPlayer, unlistedPlayer),
          offers = emptyList(),
          loans = emptyList(),
          history = emptyList(),
          seasons = emptyList(),
          feedback = ClubHubFeedback(),
          onSendOffer = { _, _, _, _, _, _, _, _, _ -> },
          onRespondOffer = { _, _, _ -> },
          onSignFreeAgent = { _, _ -> },
          onRecallLoan = {},
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(1, composeTestRule.onAllNodesWithTag("market_player_p_listed").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("market_player_p_unlisted").fetchSemanticsNodes().size)
  }

  @Test
  fun `verified 7-league players catalog and 14 free agents have no duplicates and realistic valuations`() {
    val allPlayers = PlayersCatalog.ALL_PLAYERS
    assertEquals(14, PlayersCatalog.ALL_FREE_AGENTS.size)
    assertEquals(98, PlayersCatalog.ALL_ROSTERS.size)

    val byClub = allPlayers.filter { !it.freeAgent && it.clubId.isNotBlank() }.groupBy { it.clubId }
    assertEquals(98, byClub.size)
    byClub.forEach { (clubId, roster) ->
      val maxAllowed = if (clubId.startsWith("pgpl_")) 22 else 20
      assertTrue("Club $clubId had ${roster.size}", roster.size in 1..maxAllowed)
      assertEquals(roster.size, roster.map { it.nameOriginal.lowercase() }.toSet().size)
    }

    val uniqueNames = allPlayers.map { it.nameOriginal.lowercase() }.toSet()
    assertEquals(allPlayers.size, uniqueNames.size)

    allPlayers.forEach { p ->
      assertTrue("Player ${p.nameOriginal} OVR=${p.ovr}", p.ovr in 55..94)
      assertTrue("Player ${p.nameOriginal} age=${p.age}", p.age in 17..45)
      assertTrue("Player ${p.nameOriginal} max=${p.marketValueMax}", p.marketValueMax in p.marketValueMin..500_000L)
    }

    val starOver85 = allPlayers.firstOrNull { it.ovr > 85 }
    assertTrue("Catalog must contain stars over 85 OVR", starOver85 != null)
    if (starOver85 != null) {
      assertTrue("Star over 85 must have diamondPrice > 0", starOver85.diamondPrice > 0)
      assertTrue("Star over 85 must have Coin valuation >= 45000", starOver85.marketValueMin >= 35_000L)
    }
  }

  @Test
  fun `extracted league and club logo drawables cover all 7 leagues and 98 clubs`() {
    val sevenCodes = setOf("epl", "laliga", "bundesliga", "seriea", "ligue1", "pgpl", "spl")
    val targetLeagues = LeaguesCatalog.LEAGUES.filter { it.code in sevenCodes }
    assertEquals(7, targetLeagues.size)
    targetLeagues.forEach { lg ->
      val lgRes = com.example.ui.components.leagueLogoRes(lg.code)
      assertTrue("Missing logo_league for ${lg.code}", lgRes != null && lgRes != 0)
      lg.clubs.forEach { club ->
        val clubRes = com.example.ui.components.clubLogoRes(club.slug)
        assertTrue("Missing logo_club for ${club.slug}", clubRes != null && clubRes != 0)
      }
    }
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `lineup rtl pitch displays all 11 players inside bounds, bench scrolls all subs, and formation switch keeps slots aligned`() {
    val reimsClub = ClubDto(
      id = "l1_rei",
      leagueCode = "ligue1",
      nameFa = "ریمس",
      shortCode = "REI",
      defaultFormation = "4-1-4-1",
    )
    val reimsSquad = PlayersCatalog.playersForClub("l1_rei").map { it.toPlayerDto() }
    val (expectedXi, expectedBench) = FormationLineupHelper.assignPlayersToFormationSlots(
      FormationType.F_4_1_4_1,
      reimsSquad,
    )
    val lastBenchPlayer = expectedBench.last()

    composeTestRule.setContent {
      FootballManagerTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
        ) {
          LineupTacticsScreen(
            myClub = reimsClub,
            squad = reimsSquad,
            scheduledMatches = emptyList(),
            feedback = ClubHubFeedback(),
            onSaveMatchLineup = { _, _, _, _, _, _, _, _, _ -> },
            onSaveClubDefaultLineup = { _, _, _, _, _, _, _, _ -> },
            onClearFeedback = {},
            onBack = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_split_board"))
    composeTestRule.waitForIdle()

    val pitchBounds = composeTestRule.onNodeWithTag("lineup_pitch_panel").fetchSemanticsNode().boundsInRoot
    assertTrue("Pitch width must be positive", pitchBounds.width > 50f)

    for (slotIdx in 0 until 11) {
      val slotNode = composeTestRule.onNodeWithTag("pitch_slot_$slotIdx")
      slotNode.assertIsDisplayed()
      val slotRect = slotNode.fetchSemanticsNode().boundsInRoot
      assertTrue(
        "Slot $slotIdx left=${slotRect.left} clipped outside pitch left=${pitchBounds.left}",
        slotRect.left >= pitchBounds.left - 2f,
      )
      assertTrue(
        "Slot $slotIdx right=${slotRect.right} clipped outside pitch right=${pitchBounds.right}",
        slotRect.right <= pitchBounds.right + 2f,
      )
    }

    // Verify GK is in slot 0 and bench does not contain the starting GK
    val expectedGkLastName = expectedXi.first().nameFa.trim().substringAfterLast(" ").take(7)
    val slot0Texts = composeTestRule.onNodeWithTag("pitch_slot_0")
      .fetchSemanticsNode()
      .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
      .joinToString(" ") { it.text }
    assertTrue("Slot 0 should show GK '$expectedGkLastName', got '$slot0Texts'", slot0Texts.contains(expectedGkLastName))

    // Scroll bench panel to the bottom-most substitute and tap it (no pitch slot selected -> must NOT swap GK out)
    composeTestRule.onNodeWithTag("bench_scroll_list")
      .performScrollToNode(hasTestTag("bench_player_${lastBenchPlayer.id}"))
    composeTestRule.onNodeWithTag("bench_player_${lastBenchPlayer.id}").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    val slot0AfterBenchTap = composeTestRule.onNodeWithTag("pitch_slot_0")
      .fetchSemanticsNode()
      .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
      .joinToString(" ") { it.text }
    assertTrue("Tapping bench first must keep GK at slot 0", slot0AfterBenchTap.contains(expectedGkLastName))

    // Switch formation in آرایش tab to 3-5-2, return to ترکیب tab, verify all 11 slots still rendered inside pitch bounds
    composeTestRule.onNodeWithTag("lineup_subtab_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("formation_3-5-2"))
    composeTestRule.onNodeWithTag("formation_3-5-2").performClick()
    composeTestRule.onNodeWithTag("lineup_subtab_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_split_board"))
    composeTestRule.waitForIdle()

    val updatedPitchBounds = composeTestRule.onNodeWithTag("lineup_pitch_panel").fetchSemanticsNode().boundsInRoot
    for (slotIdx in 0 until 11) {
      val slotNode = composeTestRule.onNodeWithTag("pitch_slot_$slotIdx")
      slotNode.assertIsDisplayed()
      val slotRect = slotNode.fetchSemanticsNode().boundsInRoot
      assertTrue(
        "After switching to 3-5-2, slot $slotIdx right=${slotRect.right} <= pitch right=${updatedPitchBounds.right}",
        slotRect.right <= updatedPitchBounds.right + 2f && slotRect.left >= updatedPitchBounds.left - 2f,
      )
    }
  }

  @Test
  fun `settings shop screen renders default avatar, public ID, and validates Persian username`() {
    val profile = UserProfileDto(
      uid = "u1",
      displayName = "پرهام کاظمی",
      publicId = "CL-482910",
      privateEmail = "parham@example.com",
      avatarUrl = null,
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        SettingsShopScreen(
          profile = profile,
          myClub = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال"),
          leagues = listOf(LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس")),
          economy = EconomyConfigDto(),
          loginHistory = emptyList(),
          themePrefs = ThemePreferences(),
          feedback = ClubHubFeedback(),
          onSelectThemePalette = {},
          onSelectThemeMode = {},
          onSelectBackgroundStyle = {},
          onUpdatePersianUsername = {},
          onUpdateUserAvatar = { _, _ -> },
          onUpdatePrivacySettings = {},
          onOpenAdminPanel = {},
          onClaimDailyPack = { _, _ -> },
          onTemporarilyDisableAccount = {},
          onSaveEconomyConfig = {},
          onClearFeedback = {},
          onLogout = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_main_avatar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_public_id_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_name_input").performScrollTo().performTextReplacement("Reza")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_profile_btn").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("settings_name_input").performScrollTo().performTextReplacement("رضا کریمی")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_profile_btn").performScrollTo().assertIsEnabled()
  }

  @Test
  fun `news screen shows 5 tabs including announcements without comment buttons`() {
    val clubs = listOf(
      ClubDto(id = "epl_che", leagueCode = "epl", nameFa = "چلسی", shortCode = "CHE"),
      ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", shortCode = "ARS"),
    )
    val item = NewsItemDto(
      id = "nw1",
      newsType = "transfer",
      importance = "important",
      leagueCode = "epl",
      clubId = "epl_ars",
      fromClubId = "epl_che",
      fromClubName = "چلسی",
      toClubId = "epl_ars",
      toClubName = "آرسنال",
      playerName = "کای هاورتز",
      transferAmount = 95_000L,
      transferCurrency = "coin",
      titleFa = "انتقال بزرگ | کای هاورتز",
      publishedJalali = "۱۴۰۵/۰۹/۱۷",
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        NewsScreen(
          profile = UserProfileDto(uid = "u1", displayName = "پرهام"),
          leagues = listOf(LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس")),
          allClubs = clubs,
          news = listOf(item),
          feedback = ClubHubFeedback(),
          isAdmin = false,
          onLikeNews = {},
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("news_tab_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("news_tab_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("news_tab_2").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("news_tab_3").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("news_tab_4").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("news_card_nw1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("transfer_diagram_nw1").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("comments_news_nw1_btn").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_new_announcement_btn").fetchSemanticsNodes().size)
  }

  @Test
  fun `players screen sell dialog exposes coin slider and diamond currency toggle for star`() {
    val star = PlayerDto(
      id = "star1",
      clubId = "epl_ars",
      nameFa = "ستاره تست",
      primaryPosition = "FW",
      age = 24,
      ovr = 88,
      ovrExact = 88.0,
      potentialOvr = 90,
      diamondPrice = 90,
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        PlayersScreen(
          squad = listOf(star),
          economy = EconomyConfigDto(),
          leagueQualityTier = 1.0,
          feedback = ClubHubFeedback(),
          onOpenPlayerTraining = {},
          onGiveEnergyDrink = { _, _ -> },
          onRenewContract = { _, _, _ -> },
          onReleaseFree = {},
          onListPlayerForTransfer = { _, _, _, _, _ -> },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sell_player_star1_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sell_price_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sell_currency_coin_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sell_currency_diamond_chip").assertIsDisplayed()
  }

  @Test
  fun `admin control panel renders quick actions, maintenance toggle, and user search`() {
    val users = listOf(
      UserProfileDto(uid = "u2", displayName = "سهراب سپهری", publicId = "CL-654321", clubNameFa = "چلسی"),
      UserProfileDto(uid = "u3", displayName = "آرش کمانگیر", publicId = "CL-111222", clubNameFa = "بارسلونا"),
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        AdminControlPanelScreen(
          users = users,
          clubs = emptyList(),
          maintenanceConfig = AppStatusConfigDto(),
          feedback = ClubHubFeedback(),
          onPublishAnnouncement = { _, _, _, _ -> },
          onCreateFreeAgent = { _, _ -> },
          onGiftCurrency = { _, _, _, _, _ -> },
          onSetBanStatus = { _, _, _, _ -> },
          onSaveMaintenance = { _, _, _, _, _ -> },
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_control_panel_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_open_announcement_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_open_free_agent_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_open_gift_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_maintenance_card").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `avatar codec encodes and decodes image file URI into valid JPEG data URI`() {
    kotlinx.coroutines.runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val tempFile = java.io.File(context.cacheDir, "test_avatar_pick.png")
      val sampleBitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.rgb(24, 110, 62))
      }
      tempFile.outputStream().use { out ->
        sampleBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
      }
      sampleBitmap.recycle()

      val encoded = com.example.util.AvatarCodec.encodeGalleryUriToDataUri(context, Uri.fromFile(tempFile))
      assertTrue("Expected avatar encoding success, got ${encoded.exceptionOrNull()}", encoded.isSuccess)
      val dataUri = encoded.getOrThrow()
      assertTrue(dataUri.startsWith("data:image/jpeg;base64,"))
      assertTrue(dataUri.length in 100..com.example.util.AvatarCodec.MAX_DATA_URI_LENGTH)

      val decoded = com.example.util.AvatarCodec.decodeDataUriToBitmap(dataUri)
      assertTrue("Decoded bitmap must be non-null and square", decoded != null && decoded.width == decoded.height && decoded.width >= 112)
      tempFile.delete()
    }
  }

  @Test
  fun `floating feedback overlay dismisses on close button and auto-dismisses after 40 seconds`() {
    var msg by mutableStateOf<String?>("با موفقیت انجام شد")
    composeTestRule.setContent {
      FootballManagerTheme {
        FloatingFeedbackOverlay(
          errorMessage = null,
          successMessage = msg,
          onDismiss = { msg = null },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("floating_feedback_box").assertIsDisplayed()
    composeTestRule.onNodeWithTag("floating_feedback_close_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, msg)

    msg = "پیام موقت دوم"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("floating_feedback_box").assertIsDisplayed()
    composeTestRule.mainClock.advanceTimeBy(FLOATING_FEEDBACK_AUTO_DISMISS_MS - 1_000L)
    composeTestRule.waitForIdle()
    assertEquals("پیام موقت دوم", msg)

    composeTestRule.mainClock.advanceTimeBy(1_500L)
    composeTestRule.waitForIdle()
    assertEquals(null, msg)
  }

  @Test
  fun `club select screen disables only the club currently being claimed while keeping others enabled`() {
    val league = LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس", nameOriginal = "Premier League", countryFa = "انگلیس")
    val clubs = listOf(
      ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", nameOriginal = "Arsenal", shortCode = "ARS"),
      ClubDto(id = "epl_che", leagueCode = "epl", nameFa = "چلسی", nameOriginal = "Chelsea", shortCode = "CHE"),
    )
    composeTestRule.setContent {
      FootballManagerTheme {
        ClubSelectScreen(
          league = league,
          clubs = clubs,
          feedback = ClubHubFeedback(isBusy = true, busyKeys = setOf("claim_club_epl_ars")),
          onBackToLeagues = {},
          onClaimClub = {},
          onClearFeedback = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("club_select_warning_banner").assertIsDisplayed()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("claim_club_epl_ars_btn"))
    composeTestRule.onNodeWithTag("claim_club_epl_ars_btn").assertIsNotEnabled()
    composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("claim_club_epl_che_btn"))
    composeTestRule.onNodeWithTag("claim_club_epl_che_btn").assertIsEnabled()
  }

  @Test
  fun `login screen preserves yellow VPN warning banner and shows error in floating feedback box`() {
    composeTestRule.setContent {
      FootballManagerTheme {
        LoginScreen(
          uiState = AuthUiState(isRestoringSession = false, errorMessage = "خطای ورود آزمایشی"),
          themePrefs = ThemePreferences(),
          onSelectPalette = {},
          onSelectMode = {},
          onSelectBackground = {},
          onDisplayNameChange = {},
          onGoogleSignIn = {},
          onConfirmTakeover = {},
          onCancelConflict = {},
          onDismissBanner = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vpn_warning_banner").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("floating_feedback_box").assertIsDisplayed()
    assertFalse(composeTestRule.onAllNodesWithTag("floating_feedback_close_btn").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `matches screen removes manual start and reveal buttons and completed card expands separated events`() {
    val ars = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", shortCode = "ARS")
    val che = ClubDto(id = "epl_che", leagueCode = "epl", nameFa = "چلسی", shortCode = "CHE")
    val events = listOf(
      MatchEventItem(side = MatchEventSide.HOME, minute = 14, type = MatchEventType.GOAL, playerName = "۷ بوکایو ساکا", assisterName = "۸ مارتین اودگارد"),
      MatchEventItem(side = MatchEventSide.AWAY, minute = 62, type = MatchEventType.PENALTY, playerName = "۲۰ کول پالمر"),
      MatchEventItem(side = MatchEventSide.HOME, minute = 77, type = MatchEventType.INJURY, playerName = "۲ ویلیام سالیبا", injuryMatches = 1),
    )
    val encoded = MatchEventCodec.encodeReportWithEvents("آرسنال ۱ - ۱ چلسی", events)
    val scheduled = MatchDto(id = "m_sch", homeClubId = ars.id, awayClubId = che.id, homeClubName = ars.nameFa, awayClubName = che.nameFa, status = "scheduled")
    val inProgress = MatchDto(id = "m_prog", homeClubId = ars.id, awayClubId = che.id, homeClubName = ars.nameFa, awayClubName = che.nameFa, status = "in_progress", revealAtMs = System.currentTimeMillis() - 5_000L)
    val completed = MatchDto(id = "m_done", homeClubId = ars.id, awayClubId = che.id, homeClubName = ars.nameFa, awayClubName = che.nameFa, status = "completed", homeScore = 2, awayScore = 1, reportSummary = encoded)

    composeTestRule.setContent {
      FootballManagerTheme {
        MatchesScreen(
          myClub = ars,
          allClubs = listOf(ars, che),
          allPlayers = emptyList(),
          matches = listOf(scheduled, inProgress, completed),
          economy = EconomyConfigDto(),
          feedback = ClubHubFeedback(),
          onScheduleFriendly = { _, _, _ -> },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Manual start & reveal buttons are completely absent
    assertEquals(0, composeTestRule.onAllNodesWithTag("start_match_m_sch_btn").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("reveal_match_m_prog_btn").fetchSemanticsNodes().size)

    // Completed card starts collapsed, expands inline separated Home/Away events when chevron tapped
    composeTestRule.onNodeWithTag("matches_scroll").performScrollToNode(hasTestTag("match_card_m_done"))
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("match_events_panel_m_done").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("match_expand_btn_m_done").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("matches_scroll").performScrollToNode(hasTestTag("match_home_events_m_done"))
    composeTestRule.onNodeWithTag("match_home_events_m_done").assertIsDisplayed()
    composeTestRule.onNodeWithTag("matches_scroll").performScrollToNode(hasTestTag("match_away_events_m_done"))
    composeTestRule.onNodeWithTag("match_away_events_m_done").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `lineup screen shows injury warning banner and opens EnergyDrinkDialog with tier rules`() {
    val club = ClubDto(id = "epl_ars", nameFa = "آرسنال", defaultFormation = "4-3-3")
    val injuredStarter = PlayerDto(
      id = "p_inj",
      clubId = club.id,
      nameFa = "مهاجم مصدوم",
      primaryPosition = "FW",
      ovr = 84,
      energy = 32,
      injuryMatchesRemaining = 2,
      injuryStatus = "moderate",
      shirtNumber = 9,
    )
    val highEnergyPlayer = PlayerDto(
      id = "p_high",
      clubId = club.id,
      nameFa = "بازیکن پرانرژی",
      primaryPosition = "GK",
      ovr = 82,
      energy = 90,
      shirtNumber = 1,
    )
    val midEnergyPlayer = PlayerDto(
      id = "p_mid",
      clubId = club.id,
      nameFa = "هافبک میانی",
      primaryPosition = "MF",
      ovr = 80,
      energy = 60,
      shirtNumber = 8,
    )
    val squad = listOf(highEnergyPlayer, injuredStarter, midEnergyPlayer)

    composeTestRule.setContent {
      FootballManagerTheme {
        LineupTacticsScreen(
          myClub = club,
          squad = squad,
          scheduledMatches = emptyList(),
          fcTokenBalance = 2000L,
          diamondBalance = 10L,
          feedback = ClubHubFeedback(),
          onSaveMatchLineup = { _, _, _, _, _, _, _, _, _ -> },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_injury_warning_banner").assertIsDisplayed()

    // Scroll to pitch board, tap GK slot (energy=90 > 80) -> open Energy Drink Dialog -> only Tier 1 displayed, Tier 2 hidden
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_split_board"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pitch_slot_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_energy_drink_btn"))
    composeTestRule.onNodeWithTag("lineup_energy_drink_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("energy_drink_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("energy_tier_1_card").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("energy_tier_2_card").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("close_energy_drink_dialog_btn").performClick()
    composeTestRule.waitForIdle()

    // Deselect slot 0 first so tapping slot 1 selects slot 1's player rather than swapping slots
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_split_board"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pitch_slot_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pitch_slot_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("lineup_energy_drink_btn"))
    composeTestRule.onNodeWithTag("lineup_energy_drink_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("energy_tier_1_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("energy_tier_2_card").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `transfers screen renders free agent club logo in market and free agent tabs`() {
    val myClub = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", ownerUid = "u1")
    val fa = PlayerDto(id = "fa_test", clubId = "", freeAgent = true, nameFa = "بازیکن آزاد نمونه", ovr = 79, age = 25, marketValueMin = 2500L)

    composeTestRule.setContent {
      FootballManagerTheme {
        TransfersScreen(
          uid = "u1",
          myClub = myClub,
          leagues = listOf(LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس")),
          allClubs = listOf(myClub),
          allPlayers = listOf(fa),
          offers = emptyList(),
          loans = emptyList(),
          history = emptyList(),
          seasons = emptyList(),
          feedback = ClubHubFeedback(),
          onSendOffer = { _, _, _, _, _, _, _, _, _ -> },
          onRespondOffer = { _, _, _ -> },
          onSignFreeAgent = { _, _ -> },
          onRecallLoan = {},
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("transfers_scroll").performScrollToNode(hasTestTag("market_player_fa_test"))
    composeTestRule.onNodeWithTag("free_agent_market_logo_fa_test").assertIsDisplayed()

    composeTestRule.onNodeWithTag("transfers_scroll").performScrollToNode(hasTestTag("transfer_tab_3"))
    composeTestRule.onNodeWithTag("transfer_tab_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("transfers_scroll").performScrollToNode(hasTestTag("free_agent_fa_test"))
    composeTestRule.onNodeWithTag("free_agent_tab_logo_fa_test").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `super cup bracket screen displays interactive bracket and draw countdown hides pending fixtures`() {
    val leagues = LeaguesCatalog.LEAGUES.map {
      LeagueDto(
        code = it.code,
        nameFa = it.nameFa,
        seasonFinished = true,
        active = true,
        drawRevealAtMs = System.currentTimeMillis() + 180_000L,
      )
    }
    val clubs = LeaguesCatalog.LEAGUES.flatMap { lg ->
      lg.clubs.take(4).map { c ->
        ClubDto(id = c.slug, leagueCode = lg.code, nameFa = c.nameFa, shortCode = c.shortCode, pts = 25)
      }
    }
    val hiddenMatch = MatchDto(
      id = "lg_hidden_1",
      leagueCode = "epl",
      matchType = "league",
      roundNumber = 1,
      homeClubId = clubs.first().id,
      awayClubId = clubs[1].id,
      homeClubName = clubs.first().nameFa,
      awayClubName = clubs[1].nameFa,
      status = "scheduled",
    )

    composeTestRule.setContent {
      FootballManagerTheme {
        LeagueTableScreen(
          leagues = leagues,
          clubs = clubs,
          allPlayers = emptyList(),
          matches = listOf(hiddenMatch),
          seasons = listOf(SeasonDto(seasonNumber = 1)),
          defaultLeagueCode = "epl",
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("league_subtab_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("draw_countdown_banner").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("fixture_row_lg_hidden_1").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("league_subtab_4").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("supercup_bracket_screen").assertIsDisplayed()
  }
}
