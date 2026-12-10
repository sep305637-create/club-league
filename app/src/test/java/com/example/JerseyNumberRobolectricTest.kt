package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.ClubDto
import com.example.data.model.EconomyConfigDto
import com.example.data.model.LeagueDto
import com.example.data.model.PlayerDto
import com.example.ui.screens.LineupTacticsScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.theme.FootballManagerTheme
import com.example.ui.viewmodel.ClubHubFeedback
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class JerseyNumberRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `lineup screen opens jersey editor dialog, previews auto swap with slider, and saves`() {
    val club = ClubDto(id = "epl_ars", nameFa = "آرسنال", ownerUid = "u1")
    val p1 = PlayerDto(id = "p1", clubId = club.id, nameFa = "بازیکن اول", primaryPosition = "GK", ovr = 85, shirtNumber = 10)
    val p2 = PlayerDto(id = "p2", clubId = club.id, nameFa = "بازیکن دوم", primaryPosition = "FW", ovr = 84, shirtNumber = 7)
    var savedCall: Triple<String, String, Int>? = null

    composeTestRule.setContent {
      FootballManagerTheme {
        LineupTacticsScreen(
          myClub = club,
          squad = listOf(p1, p2),
          scheduledMatches = emptyList(),
          feedback = ClubHubFeedback(),
          onSaveMatchLineup = { _, _, _, _, _, _, _, _, _ -> },
          onUpdatePlayerShirtNumber = { cid, pid, num -> savedCall = Triple(cid, pid, num) },
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lineup_scroll").performScrollToNode(hasTestTag("open_jersey_editor_btn"))
    composeTestRule.onNodeWithTag("open_jersey_editor_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("jersey_selected_number_display").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("jersey_number_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("jersey_occupied_grid").performScrollTo().assertIsDisplayed()

    // Select p2 (#7) and step +1 three times to reach occupied #10 -> triggers auto swap preview & confirm
    composeTestRule.onNodeWithTag("jersey_pick_player_p2").performClick()
    repeat(3) {
      composeTestRule.onNodeWithTag("jersey_increment_btn").performScrollTo().performClick()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("jersey_number_status_banner").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_jersey_number_btn").performClick()
    assertEquals(Triple("epl_ars", "p2", 10), savedCall)
  }

  @Test
  fun `players screen renders jersey badge for club player`() {
    val myClub = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", ownerUid = "u1")
    val clubPlayer = PlayerDto(id = "p10", clubId = myClub.id, nameFa = "ستاره آرسنال", primaryPosition = "FW", ovr = 86, shirtNumber = 10)

    composeTestRule.setContent {
      FootballManagerTheme {
        PlayersScreen(
          squad = listOf(clubPlayer),
          economy = EconomyConfigDto(),
          feedback = ClubHubFeedback(),
          onOpenPlayerTraining = {},
          onGiveEnergyDrink = { _, _ -> },
          onRenewContract = { _, _, _ -> },
          onReleaseFree = {},
          onClearFeedback = {},
          onBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("player_card_p10").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("jersey_badge_10", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `transfers screen renders jersey badge for club player and omits numbers for free agents`() {
    val myClub = ClubDto(id = "epl_ars", leagueCode = "epl", nameFa = "آرسنال", ownerUid = "u1")
    val otherClub = ClubDto(id = "epl_che", leagueCode = "epl", nameFa = "چلسی", ownerUid = "u2")
    val listedPlayer = PlayerDto(id = "p19", clubId = otherClub.id, clubNameFa = "چلسی", nameFa = "ستاره چلسی", ovr = 82, shirtNumber = 19, onTransferList = true, listedPrice = 3000L)
    val freeAgent = PlayerDto(id = "fa1", clubId = "", freeAgent = true, nameFa = "بازیکن آزاد", ovr = 74, shirtNumber = 7)

    composeTestRule.setContent {
      FootballManagerTheme {
        TransfersScreen(
          uid = "u1",
          myClub = myClub,
          leagues = listOf(LeagueDto(code = "epl", nameFa = "لیگ برتر انگلیس")),
          allClubs = listOf(myClub, otherClub),
          allPlayers = listOf(listedPlayer, freeAgent),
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
    composeTestRule.onNodeWithTag("jersey_badge_19").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("jersey_badge_7").fetchSemanticsNodes().size)
  }
}
