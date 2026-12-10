package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.ClubCream
import com.example.ui.theme.ClubDeepGreen
import com.example.ui.theme.ClubGoldAccent
import com.example.util.AvatarCodec
import com.example.util.JalaliCalendar

@Composable
fun ManagerIdentityHeaderCard(
  profile: UserProfileDto,
  myClub: ClubDto?,
  leagueName: String?,
  isBusy: Boolean,
  onPickAvatar: () -> Unit,
  onDeleteAvatar: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  val hasCustomPhoto = AvatarCodec.isPersistableAvatarUrl(profile.avatarUrl)

  ClubCreamCard(modifier = Modifier.testTag("manager_identity_header_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      UserAvatarImage(
        avatarUrl = profile.avatarUrl,
        contentDescription = profile.displayName,
        size = 76.dp,
        modifier = Modifier.testTag("profile_main_avatar"),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = profile.displayName,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            onClick = {
              if (profile.publicId.isNotBlank()) {
                clipboard.setText(AnnotatedString(profile.publicId))
              }
            },
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.testTag("profile_public_id_chip"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
              Text(
                text = profile.publicId.ifBlank { "در حال صدور..." },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی آیدی", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            }
          }
        }
        Text(
          text = if (myClub != null) "باشگاه: ${myClub.nameFa} (${leagueName ?: myClub.leagueCode})" else "مربی آزاد (بدون باشگاه)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "تاریخ عضویت: ${profile.joinedJalali.ifBlank { JalaliCalendar.todayJalaliSlash() }}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(
        onClick = onPickAvatar,
        enabled = !isBusy,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pick_avatar_btn"),
      ) {
        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (hasCustomPhoto) "تغییر عکس" else "آپلود عکس پروفایل", maxLines = 1)
      }
      if (hasCustomPhoto) {
        OutlinedButton(
          onClick = onDeleteAvatar,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
          modifier = Modifier.heightIn(min = 48.dp).testTag("delete_avatar_btn"),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف عکس", tint = MaterialTheme.colorScheme.error)
          Spacer(Modifier.width(4.dp))
          Text("حذف عکس", color = MaterialTheme.colorScheme.error)
        }
      }
    }
  }
}

@Composable
fun PrivateOwnerAccountCard(
  profile: UserProfileDto,
  isBusy: Boolean,
  onSavePrivacy: (showClubStats: Boolean) -> Unit,
) {
  var showStats by remember(profile.privacyShowClubStats) { mutableStateOf(profile.privacyShowClubStats) }

  ClubCreamCard(
    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = Modifier.testTag("private_owner_account_card"),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Lock, contentDescription = "اطلاعات محرمانه", tint = MaterialTheme.colorScheme.primary)
      Column(modifier = Modifier.weight(1f)) {
        Text("اطلاعات خصوصی حساب (فقط قابل مشاهده برای خود شما)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("سایر کاربران هرگز به ایمیل گوگل یا شناسه داخلی شما دسترسی ندارند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }

    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          "ایمیل متصل (محرمانه): ${profile.privateEmail?.takeIf { it.isNotBlank() } ?: "ثبت‌نشده"}",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          "شناسه کاربری اختصاصی عمومی: ${profile.publicId.ifBlank { "در حال صدور" }}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f)) {
        Text("نمایش آمار باشگاه به سایر مربیان", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text("در صورت غیرفعال‌سازی، فقط نام و آیدی عمومی شما نمایش داده می‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Switch(
        checked = showStats,
        onCheckedChange = { showStats = it },
        modifier = Modifier.testTag("privacy_show_stats_switch"),
      )
    }

    if (showStats != profile.privacyShowClubStats) {
      Button(
        onClick = { onSavePrivacy(showStats) },
        enabled = !isBusy,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_privacy_settings_btn"),
      ) { Text("ذخیره تنظیمات حریم خصوصی") }
    }
  }
}

@Composable
fun RealHonorsAndCareerCard(
  profile: UserProfileDto,
  myClub: ClubDto?,
) {
  ClubCreamCard(modifier = Modifier.testTag("real_honors_card")) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.EmojiEvents, contentDescription = "افتخارات واقعی", tint = Color(0xFFC98A00))
      Text("افتخارات واقعی و سابقه فنی مربی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Text(
      "بازی‌ها: ${JalaliCalendar.toPersianDigits(profile.careerMatches.toString())} • برد: ${JalaliCalendar.toPersianDigits(profile.careerWins.toString())} • مساوی: ${JalaliCalendar.toPersianDigits(profile.careerDraws.toString())} • باخت: ${JalaliCalendar.toPersianDigits(profile.careerLosses.toString())}",
      style = MaterialTheme.typography.bodyMedium,
    )
    Text(
      "جام‌های دوران مربیگری: ${JalaliCalendar.toPersianDigits(profile.careerTitles.toString())} • امتیاز جهانی: ${JalaliCalendar.toPersianDigits(profile.globalRankScore.toString())}",
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    val honorsText = myClub?.honorsSummary?.takeIf { it.isNotBlank() }
    if (honorsText != null) {
      Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFFF8E1), modifier = Modifier.fillMaxWidth()) {
        Text(
          "افتخارات رسمی باشگاه: $honorsText",
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFF7A5200),
          modifier = Modifier.padding(10.dp),
        )
      }
    } else {
      Text(
        "هنوز جام یا افتخار فصلی رسمی در مسابقات ثبت نشده است.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun GraphicFootballManagerCard(
  profile: UserProfileDto,
  myClub: ClubDto?,
  leagueName: String?,
) {
  ElevatedCard(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = ClubDeepGreen, contentColor = ClubCream),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp),
    modifier = Modifier.fillMaxWidth().testTag("graphic_manager_card"),
  ) {
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(20.dp),
      border = BorderStroke(1.8.dp, ClubGoldAccent.copy(alpha = 0.85f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("کارت رسمی سرمربی کلاب لیگ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ClubGoldAccent)
          Text(profile.publicId.ifBlank { "CL-NEW" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ClubCream)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          UserAvatarImage(avatarUrl = profile.avatarUrl, contentDescription = profile.displayName, size = 68.dp)
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(profile.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ClubCream)
            Text(
              text = if (myClub != null) "${myClub.nameFa} • ${leagueName ?: myClub.leagueCode}" else "مربی آزاد",
              style = MaterialTheme.typography.bodyMedium,
              color = ClubCream.copy(alpha = 0.88f),
            )
            Text(
              text = "عضویت: ${profile.joinedJalali.ifBlank { JalaliCalendar.todayJalaliSlash() }}",
              style = MaterialTheme.typography.labelSmall,
              color = ClubCream.copy(alpha = 0.7f),
            )
          }
          if (myClub != null) {
            ClubLogoBadge(clubId = myClub.id, clubNameFa = myClub.nameFa, shortCode = myClub.shortCode, size = 46.dp)
          }
        }
        HorizontalDivider(color = ClubGoldAccent.copy(alpha = 0.35f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(JalaliCalendar.toPersianDigits(profile.careerWins.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClubGoldAccent)
            Text("برد", style = MaterialTheme.typography.labelSmall, color = ClubCream.copy(alpha = 0.8f))
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(JalaliCalendar.toPersianDigits(profile.careerMatches.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClubCream)
            Text("بازی", style = MaterialTheme.typography.labelSmall, color = ClubCream.copy(alpha = 0.8f))
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(JalaliCalendar.toPersianDigits(profile.careerTitles.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClubGoldAccent)
            Text("جام", style = MaterialTheme.typography.labelSmall, color = ClubCream.copy(alpha = 0.8f))
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(JalaliCalendar.toPersianDigits(profile.globalRankScore.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClubCream)
            Text("امتیاز جهانی", style = MaterialTheme.typography.labelSmall, color = ClubCream.copy(alpha = 0.8f))
          }
        }
      }
    }
  }
}

@Composable
fun AvatarPreviewConfirmDialog(
  pendingDataUri: String,
  isBusy: Boolean,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = { if (!isBusy) onCancel() },
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("پیش‌نمایش تصویر پروفایل", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        UserAvatarImage(avatarUrl = pendingDataUri, contentDescription = "پیش‌نمایش تصویر جدید", size = 112.dp)
        Text(
          "در صورت تأیید، این تصویر با بهینه‌سازی حجم در پروفایل شما ذخیره شده و در تمام بخش‌های بازی نمایش داده می‌شود.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_avatar_upload_btn"),
      ) {
        Text(if (isBusy) "در حال ذخیره..." else "تأیید و ذخیره")
      }
    },
    dismissButton = {
      TextButton(onClick = onCancel, enabled = !isBusy) { Text("انصراف") }
    },
  )
}
