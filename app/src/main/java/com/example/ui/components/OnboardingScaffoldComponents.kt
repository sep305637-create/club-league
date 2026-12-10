package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Logout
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
import com.example.R
import com.example.data.model.ClubDto
import com.example.data.model.LeagueDto
import com.example.data.model.PersianIdentityValidator
import com.example.data.model.UserProfileDto
import com.example.ui.screens.ClubSelectScreen
import com.example.ui.screens.LeagueSelectScreen
import com.example.ui.theme.ClubCream
import com.example.ui.theme.ClubDeepGreen
import com.example.ui.theme.ClubGoldAccent
import com.example.ui.viewmodel.ClubHubFeedback

@Composable
fun PersianUsernameSetupDialog(
  currentName: String,
  feedback: ClubHubFeedback,
  onSubmit: (String) -> Unit,
) {
  var input by remember(currentName) {
    val clean = if (PersianIdentityValidator.validatePersianUsername(currentName).isValid) currentName else ""
    mutableStateOf(clean)
  }
  val validation = remember(input) { PersianIdentityValidator.validatePersianUsername(input) }
  val isSavingName = feedback.isBusyFor("save_username")

  AlertDialog(
    onDismissRequest = {},
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("انتخاب نام کاربری فارسی الزامی", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "برای نمایش در جداول و رقابت‌های کلاب لیگ، لطفاً یک نام کاربری یکتای فارسی انتخاب کنید (حروف انگلیسی یا نام باشگاه‌های بازی مجاز نیست).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = input,
          onValueChange = { input = it },
          label = { Text("نام کاربری فارسی") },
          isError = input.isNotBlank() && !validation.isValid,
          supportingText = {
            if (input.isNotBlank() && !validation.isValid) {
              Text(validation.errorMessageFa ?: "نام معتبر نیست")
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("mandatory_persian_name_input"),
        )
        if (!feedback.error.isNullOrBlank()) {
          Text(feedback.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(input) },
        enabled = !isSavingName && validation.isValid,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_mandatory_persian_name_btn"),
      ) { Text(if (isSavingName) "در حال ثبت..." else "ثبت نام فارسی") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingClubSelectionScaffold(
  profile: UserProfileDto,
  leagues: List<LeagueDto>,
  allClubs: List<ClubDto>,
  selectedLeagueCode: String?,
  feedback: ClubHubFeedback,
  isAdmin: Boolean = false,
  canClaimClub: (ClubDto) -> Boolean = { true },
  onOpenTutorial: () -> Unit,
  onLogout: () -> Unit,
  onSelectLeague: (String?) -> Unit,
  onCheckActivation: (String) -> Unit,
  onClaimClub: (ClubDto) -> Unit,
  onClearFeedback: () -> Unit,
) {
  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = ClubDeepGreen.copy(alpha = 0.94f),
          titleContentColor = ClubCream,
          actionIconContentColor = ClubCream,
        ),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
              painter = painterResource(id = R.drawable.logo_club_league),
              contentDescription = "کلاب لیگ",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(30.dp).clip(CircleShape),
            )
            Text("انتخاب باشگاه", fontWeight = FontWeight.Bold, maxLines = 1)
          }
        },
        actions = {
          TextButton(
            onClick = onOpenTutorial,
            colors = ButtonDefaults.textButtonColors(contentColor = ClubCream),
            modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_tutorial_btn"),
          ) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = "آموزش", tint = ClubGoldAccent, modifier = Modifier.size(18.dp))
          }
          FcTokenBadge(balance = profile.fcTokenBalance, isInfinite = isAdmin)
          DiamondBadge(balance = profile.diamondBalance, isInfinite = isAdmin)
          IconButton(onClick = onLogout, modifier = Modifier.size(48.dp).testTag("onboarding_logout_btn")) {
            Icon(Icons.Rounded.Logout, contentDescription = "خروج")
          }
        },
      )
    },
  ) { pad ->
    Box(modifier = Modifier.fillMaxSize().padding(pad)) {
      val pickedLeague = leagues.find { it.code == selectedLeagueCode }
      if (pickedLeague == null) {
        LeagueSelectScreen(
          leagues = leagues,
          feedback = feedback,
          onSelectLeague = { onSelectLeague(it.code) },
          onCheckActivation = onCheckActivation,
          onClearFeedback = onClearFeedback,
        )
      } else {
        ClubSelectScreen(
          league = pickedLeague,
          clubs = allClubs.filter { it.leagueCode == pickedLeague.code },
          feedback = feedback,
          canClaimClub = canClaimClub,
          onBackToLeagues = { onSelectLeague(null) },
          onClaimClub = onClaimClub,
          onClearFeedback = onClearFeedback,
        )
      }

      FloatingFeedbackOverlay(
        errorMessage = feedback.error,
        successMessage = feedback.success,
        messageKey = "${feedback.updatedAtMs}_${feedback.error.orEmpty()}_${feedback.success.orEmpty()}",
        onDismiss = onClearFeedback,
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }
  }
}
