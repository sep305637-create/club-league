package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.FloatingFeedbackOverlay
import com.example.ui.components.ThemeQuickControls
import com.example.ui.components.YellowWarningBanner
import com.example.ui.theme.*
import com.example.ui.viewmodel.AuthUiState
import com.example.util.JalaliCalendar

@Composable
fun LoginScreen(
  uiState: AuthUiState,
  themePrefs: ThemePreferences,
  onSelectPalette: (ThemePalette) -> Unit,
  onSelectMode: (ThemeMode) -> Unit,
  onSelectBackground: (BackgroundStyle) -> Unit,
  onDisplayNameChange: (String) -> Unit,
  onGoogleSignIn: () -> Unit,
  onConfirmTakeover: () -> Unit,
  onCancelConflict: () -> Unit,
  onDismissBanner: () -> Unit,
) {
  if (uiState.isRestoringSession) {
    Box(
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
      contentAlignment = Alignment.Center,
    ) {
      ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          Text(
            "در حال بررسی حساب کاربری و اتصال به سرور ابری...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
    return
  }

  if (uiState.conflictDeviceLabel != null) {
    AlertDialog(
      onDismissRequest = onCancelConflict,
      containerColor = MaterialTheme.colorScheme.surface,
      icon = { Icon(Icons.Rounded.Devices, contentDescription = "تداخل دستگاه", tint = MaterialTheme.colorScheme.primary) },
      title = { Text("حساب در دستگاه دیگری فعال است") },
      text = {
        Text(
          "حساب شما هم‌اکنون روی دستگاه «${uiState.conflictDeviceLabel}» فعال است. مطابق قوانین بازی هر حساب هم‌زمان فقط روی یک دستگاه مجاز است. آیا مایلید نشست قبلی را لغو و روی این دستگاه وارد شوید؟"
        )
      },
      confirmButton = {
        Button(onClick = onConfirmTakeover, modifier = Modifier.testTag("confirm_device_takeover_btn")) {
          Text("انتقال نشست به این دستگاه")
        }
      },
      dismissButton = {
        TextButton(onClick = onCancelConflict, modifier = Modifier.testTag("cancel_device_takeover_btn")) {
          Text("انصراف و خروج")
        }
      },
    )
  }

  if (uiState.accountDisabledPrompt) {
    AlertDialog(
      onDismissRequest = onCancelConflict,
      containerColor = MaterialTheme.colorScheme.surface,
      icon = { Icon(Icons.Rounded.PauseCircle, contentDescription = "حساب غیرفعال", tint = MaterialTheme.colorScheme.secondary) },
      title = { Text("حساب کاربری موقتاً غیرفعال است") },
      text = { Text("شما قبلاً حساب خود را موقتاً غیرفعال کرده بودید. آیا می‌خواهید دوباره آن را فعال کنید؟") },
      confirmButton = {
        Button(onClick = onConfirmTakeover, modifier = Modifier.testTag("reactivate_account_btn")) {
          Text("فعال‌سازی مجدد")
        }
      },
      dismissButton = {
        TextButton(onClick = onCancelConflict) { Text("انصراف") }
      },
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    Row(
      modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Text(
          text = JalaliCalendar.todayJalaliPretty(),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }
      ThemeQuickControls(
        themePrefs = themePrefs,
        onSelectPalette = onSelectPalette,
        onSelectMode = onSelectMode,
        onSelectBackground = onSelectBackground,
      )
    }

    ElevatedCard(
      shape = RoundedCornerShape(26.dp),
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
      modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            shadowElevation = 2.dp,
          ) {
            Image(
              painter = painterResource(id = R.drawable.logo_club_league),
              contentDescription = stringResource(id = R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(108.dp).padding(4.dp).clip(RoundedCornerShape(20.dp)),
            )
          }
          Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "شبیه‌ساز آنلاین و چندنفره مدیریت باشگاه فوتبال • ۷ لیگ معتبر، ۱۴ باشگاه واقعی و رقابت کامل مربیان",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          YellowWarningBanner(
            text = "برای ورود به بازی، از فیلترشکن استفاده کنید.",
            testTag = "vpn_warning_banner",
          )

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.CloudDone, contentDescription = "آنلاین", tint = MaterialTheme.colorScheme.primary)
              Text(
                text = stringResource(id = R.string.cloud_status_badge),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }

          OutlinedTextField(
            value = uiState.displayNameInput,
            onValueChange = onDisplayNameChange,
            label = { Text("نام نمایشی سرمربی (اختیاری در اولین ورود)") },
            placeholder = { Text("مثلاً: سرمربی فرهاد") },
            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = "نام مربی") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("display_name_input"),
          )

          Button(
            onClick = { onGoogleSignIn() },
            enabled = !uiState.isLoading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("google_sign_in_btn"),
          ) {
            if (uiState.isLoading) {
              CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
              Spacer(Modifier.width(10.dp))
              Text("در حال احراز هویت گوگل...")
            } else {
              Icon(Icons.Rounded.AccountCircle, contentDescription = "ورود با گوگل")
              Spacer(Modifier.width(8.dp))
              Text("ورود با حساب گوگل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
          }

          Text(
            text = "ایمیل شما کاملاً محرمانه می‌ماند و در پروفایل عمومی یا رقابت‌ها نمایش داده نمی‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
    }

    FloatingFeedbackOverlay(
      errorMessage = uiState.errorMessage,
      successMessage = uiState.infoMessage,
      onDismiss = onDismissBanner,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
}
