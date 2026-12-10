package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.AvatarCodec
import com.example.util.JalaliCalendar
import kotlinx.coroutines.launch

@Composable
fun SettingsShopScreen(
  profile: UserProfileDto,
  myClub: ClubDto?,
  leagues: List<LeagueDto>,
  economy: EconomyConfigDto,
  loginHistory: List<LoginHistoryDto>,
  themePrefs: ThemePreferences,
  isAdmin: Boolean = false,
  feedback: ClubHubFeedback,
  onSelectThemePalette: (ThemePalette) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
  onUpdatePersianUsername: (String) -> Unit,
  onUpdateUserAvatar: (String?, (Boolean) -> Unit) -> Unit,
  onUpdatePrivacySettings: (Boolean) -> Unit,
  onOpenAdminPanel: () -> Unit = {},
  onClaimDailyPack: (Long, Long) -> Unit,
  onTemporarilyDisableAccount: () -> Unit,
  onSaveEconomyConfig: (EconomyConfigDto) -> Unit,
  onReportLocalError: ((String) -> Unit)? = null,
  onClearFeedback: () -> Unit,
  onLogout: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val leagueName = remember(leagues, myClub?.leagueCode, profile.leagueCode) {
    leagues.find { it.code == (myClub?.leagueCode ?: profile.leagueCode) }?.nameFa
  }

  var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
  var pendingAvatarPreview by remember { mutableStateOf<String?>(null) }
  var localAvatarError by remember { mutableStateOf<String?>(null) }
  var showDeleteAvatarDialog by remember { mutableStateOf(false) }
  var showDisableDialog by remember { mutableStateOf(false) }

  var trainingCostInput by remember(economy.trainingCost) { mutableStateOf(economy.trainingCost.toString()) }
  var winRewardInput by remember(economy.winReward) { mutableStateOf(economy.winReward.toString()) }
  var dailyPackInput by remember(economy.dailyFreePackTokens) { mutableStateOf(economy.dailyFreePackTokens.toString()) }

  val nameValidation = remember(nameInput) { PersianIdentityValidator.validatePersianUsername(nameInput) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        AvatarCodec.encodeGalleryUriToDataUri(context, uri).fold(
          onSuccess = { dataUri ->
            localAvatarError = null
            pendingAvatarPreview = dataUri
          },
          onFailure = { err ->
            val errMsg = err.message ?: "خطا در آماده‌سازی تصویر پروفایل؛ تصویر قبلی حفظ شد."
            if (onReportLocalError != null) {
              onReportLocalError.invoke(errMsg)
            } else {
              localAvatarError = errMsg
            }
          },
        )
      }
    }
  }

  pendingAvatarPreview?.let { previewData ->
    AvatarPreviewConfirmDialog(
      pendingDataUri = previewData,
      isBusy = feedback.isBusyFor("update_avatar"),
      onConfirm = {
        onUpdateUserAvatar(previewData) { ok ->
          if (ok) pendingAvatarPreview = null
        }
      },
      onCancel = { pendingAvatarPreview = null },
    )
  }

  if (showDeleteAvatarDialog) {
    ConfirmActionDialog(
      title = "حذف تصویر پروفایل",
      message = "آیا مطمئن هستید که تصویر فعلی شما حذف و تصویر پیش‌فرض کلاب لیگ نمایش داده شود؟",
      confirmLabel = "حذف تصویر",
      isDestructive = true,
      onDismiss = { showDeleteAvatarDialog = false },
      onConfirm = {
        showDeleteAvatarDialog = false
        onUpdateUserAvatar(null) {}
      },
    )
  }

  if (showDisableDialog) {
    ConfirmActionDialog(
      title = "غیرفعال‌سازی موقت حساب",
      message = "حساب شما موقتاً غیرفعال می‌شود و حذف دائمی اطلاعات در نسخه فعلی فعال نیست. هر زمان دوباره با گوگل وارد شوید می‌توانید حساب را فعال کنید.",
      confirmLabel = "غیرفعال‌سازی موقت",
      isDestructive = true,
      onDismiss = { showDisableDialog = false },
      onConfirm = {
        showDisableDialog = false
        onTemporarilyDisableAccount()
      },
    )
  }

  Box(modifier = Modifier.fillMaxSize()) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "پروفایل کاربری، فروشگاه و تنظیمات",
        subtitle = "هویت فارسی، تصویر پروفایل، حریم خصوصی و پک روزانه FC Coin + الماس",
      )
    }

    item {
      ManagerIdentityHeaderCard(
        profile = profile,
        myClub = myClub,
        leagueName = leagueName,
        isBusy = feedback.isBusyFor("update_avatar"),
        onPickAvatar = {
          photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onDeleteAvatar = { showDeleteAvatarDialog = true },
      )
    }

    if (isAdmin) {
      item {
        Button(
          onClick = onOpenAdminPanel,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("settings_open_admin_panel_btn"),
        ) {
          Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("مدیریت کل بازی")
        }
      }
    }

    item {
      ClubCreamCard {
        Text("نام کاربری فارسی و یکتا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text("نام کاربری (فقط حروف فارسی، غیرتکراری)") },
          isError = nameInput.isNotBlank() && !nameValidation.isValid,
          supportingText = {
            if (nameInput.isNotBlank() && !nameValidation.isValid) {
              Text(nameValidation.errorMessageFa ?: "نام معتبر نیست")
            } else {
              Text("اسامی تیم‌ها، حروف انگلیسی و نام‌های تکراری مجاز نیستند.")
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("settings_name_input"),
        )
        Button(
          onClick = { onUpdatePersianUsername(nameInput) },
          enabled = !feedback.isBusyFor("save_username") && nameValidation.isValid,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_profile_btn"),
        ) { Text("ثبت نام کاربری فارسی") }
      }
    }

    item {
      PrivateOwnerAccountCard(
        profile = profile,
        isBusy = feedback.isBusyFor("save_privacy"),
        onSavePrivacy = onUpdatePrivacySettings,
      )
    }

    item {
      ClubCreamCard(modifier = Modifier.testTag("shop_daily_pack_card")) {
        Text("فروشگاه FC Coin، الماس و پک روزانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FcTokenBadge(balance = profile.fcTokenBalance, isInfinite = isAdmin)
          DiamondBadge(balance = profile.diamondBalance, isInfinite = isAdmin)
        }
        Button(
          onClick = { onClaimDailyPack(economy.dailyFreePackTokens, 1L) },
          enabled = !feedback.isBusyFor("daily_pack"),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("claim_daily_pack_btn"),
        ) {
          Icon(Icons.Rounded.CardGiftcard, contentDescription = "پک روزانه")
          Spacer(Modifier.width(8.dp))
          Text("دریافت پک رایگان روزانه (+${JalaliCalendar.toPersianDigits(economy.dailyFreePackTokens.toString())} FC Coin و ۱ الماس)")
        }
      }
    }

    item {
      ClubCreamCard {
        Text("ظاهر و تم کلاب لیگ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        ThemeQuickControls(
          themePrefs = themePrefs,
          onSelectPalette = onSelectThemePalette,
          onSelectMode = onSelectThemeMode,
          onSelectBackground = onSelectBackgroundStyle,
          compact = false,
        )
      }
    }

    item {
      ClubCreamCard {
        Text(
          if (isAdmin) "پنل تعرفه و اقتصاد" else "تعرفه‌های جاری اقتصاد بازی",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        if (isAdmin) {
          OutlinedTextField(
            value = trainingCostInput,
            onValueChange = { trainingCostInput = it.filter { ch -> ch.isDigit() } },
            label = { Text("هزینه هر تمرین (FC)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = winRewardInput,
            onValueChange = { winRewardInput = it.filter { ch -> ch.isDigit() } },
            label = { Text("پاداش برد (FC)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = dailyPackInput,
            onValueChange = { dailyPackInput = it.filter { ch -> ch.isDigit() } },
            label = { Text("توکن پک روزانه (FC)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              onSaveEconomyConfig(
                economy.copy(
                  trainingCost = trainingCostInput.toLongOrNull() ?: economy.trainingCost,
                  winReward = winRewardInput.toLongOrNull() ?: economy.winReward,
                  dailyFreePackTokens = dailyPackInput.toLongOrNull() ?: economy.dailyFreePackTokens,
                )
              )
            },
            enabled = !feedback.isBusyFor("save_economy"),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) { Text("ذخیره تعرفه‌های اقتصادی") }
        } else {
          Text(
            "تمرین پایه: ${JalaliCalendar.toPersianDigits(economy.trainingCost.toString())} FC Coin • پاداش برد پایه: ${JalaliCalendar.toPersianDigits(economy.winReward.toString())} FC Coin • پاداش لیگ بر اساس کلاس لیگ و رتبه محاسبه می‌شود.",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }

    if (loginHistory.isNotEmpty()) {
      item { SectionHeader("سابقه نشست‌ها و ورودهای اخیر") }
      items(loginHistory.take(6), key = { it.id }) { lh ->
        ClubCreamCard {
          Text(
            "${lh.deviceLabel} • ${lh.jalaliDate} ${lh.iranTime} (${lh.status})",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }

    item {
      ClubCreamCard {
        OutlinedButton(
          onClick = onLogout,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_logout_btn"),
        ) {
          Icon(Icons.Rounded.Logout, contentDescription = "خروج")
          Spacer(Modifier.width(8.dp))
          Text("خروج از حساب کاربری")
        }
        TextButton(
          onClick = { showDisableDialog = true },
          enabled = !feedback.isBusyFor("disable_account"),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("disable_account_btn"),
        ) {
          Text("غیرفعال‌سازی موقت حساب کاربری", color = MaterialTheme.colorScheme.error)
        }
      }
    }
  }
  if (onReportLocalError == null && !localAvatarError.isNullOrBlank()) {
    FloatingFeedbackOverlay(
      errorMessage = localAvatarError,
      successMessage = null,
      onDismiss = { localAvatarError = null },
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
  }
}
