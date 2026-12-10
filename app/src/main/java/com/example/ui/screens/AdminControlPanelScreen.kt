package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.*
import com.example.data.repository.CustomFreeAgentSpec
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun AdminControlPanelScreen(
  users: List<UserProfileDto>,
  clubs: List<ClubDto>,
  maintenanceConfig: AppStatusConfigDto,
  feedback: ClubHubFeedback,
  onPublishAnnouncement: (titleFa: String, body: String, importance: String, onDone: () -> Unit) -> Unit,
  onCreateFreeAgent: (spec: CustomFreeAgentSpec, onDone: () -> Unit) -> Unit,
  onGiftCurrency: (recipientUids: List<String>, coinDelta: Long, diamondDelta: Long, noteFa: String, onDone: () -> Unit) -> Unit,
  onSetBanStatus: (targetUid: String, banned: Boolean, reasonFa: String?, onDone: () -> Unit) -> Unit,
  onSaveMaintenance: (enabled: Boolean, minVersionCode: Int, messageFa: String, updateUrl: String, onDone: () -> Unit) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var showAnnouncementDialog by remember { mutableStateOf(false) }
  var showFreeAgentDialog by remember { mutableStateOf(false) }
  var showGiftDialog by remember { mutableStateOf(false) }
  var preselectedGiftUid by remember { mutableStateOf<String?>(null) }
  var banTargetUser by remember { mutableStateOf<UserProfileDto?>(null) }
  var userSearchQuery by remember { mutableStateOf("") }

  var maintEnabled by remember(maintenanceConfig.maintenanceEnabled) { mutableStateOf(maintenanceConfig.maintenanceEnabled) }
  var minVersionInput by remember(maintenanceConfig.minRequiredVersionCode) {
    val def = if (maintenanceConfig.minRequiredVersionCode > BuildConfig.VERSION_CODE) {
      maintenanceConfig.minRequiredVersionCode
    } else BuildConfig.VERSION_CODE + 1
    mutableStateOf(def.toString())
  }
  var maintMessageInput by remember(maintenanceConfig.messageFa) {
    mutableStateOf(
      maintenanceConfig.messageFa.ifBlank {
        "بازی به دلیل بروزرسانی جدید به صورت موقت غیرفعال شده است. لطفاً آخرین نسخه را از مایکت دریافت کنید."
      }
    )
  }
  var maintUrlInput by remember(maintenanceConfig.updateUrl) {
    mutableStateOf(maintenanceConfig.updateUrl.ifBlank { "https://myket.ir/app/ir.aliibnabitalib.schoolapp" })
  }

  val clubsById = remember(clubs) { clubs.associateBy { it.id } }

  if (showAnnouncementDialog) {
    AdminCreateAnnouncementDialog(
      isBusy = feedback.isBusyFor("admin_announcement"),
      onSubmit = { title, body, imp ->
        onPublishAnnouncement(title, body, imp) { showAnnouncementDialog = false }
      },
      onDismiss = { showAnnouncementDialog = false },
    )
  }

  if (showFreeAgentDialog) {
    AdminCreateFreeAgentDialog(
      isBusy = feedback.isBusyFor("admin_create_fa"),
      onSubmit = { spec ->
        onCreateFreeAgent(spec) { showFreeAgentDialog = false }
      },
      onDismiss = { showFreeAgentDialog = false },
    )
  }

  if (showGiftDialog) {
    AdminGiftCurrencyDialog(
      users = users,
      clubsById = clubsById,
      preselectedUid = preselectedGiftUid,
      isBusy = feedback.isBusyFor("admin_gift_currency"),
      onSubmit = { uids, coins, diamonds, note ->
        onGiftCurrency(uids, coins, diamonds, note) {
          showGiftDialog = false
          preselectedGiftUid = null
        }
      },
      onDismiss = {
        showGiftDialog = false
        preselectedGiftUid = null
      },
    )
  }

  banTargetUser?.let { target ->
    AdminBanConfirmDialog(
      targetName = target.displayName,
      currentlyBanned = target.banned,
      isBusy = feedback.isBusyFor("admin_ban_${target.uid}"),
      onConfirm = { reason ->
        onSetBanStatus(target.uid, !target.banned, reason) { banTargetUser = null }
      },
      onDismiss = { banTargetUser = null },
    )
  }

  val filteredUsers = remember(users, userSearchQuery, clubsById) {
    val q = userSearchQuery.trim().lowercase()
    users.filter { u ->
      if (q.isEmpty()) true
      else {
        val cName = u.clubId?.let { clubsById[it]?.nameFa } ?: u.clubNameFa.orEmpty()
        u.displayName.lowercase().contains(q) || u.publicId.lowercase().contains(q) || cName.lowercase().contains(q)
      }
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("admin_control_panel_screen"),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "مدیریت کلاب لیگ",
        subtitle = "کنترل موجودی کاربران، اطلاعیه‌های رسمی، افزودن بازیکن آزاد، مسدودسازی و بروزرسانی نسخه",
      )
    }

    item {
      ClubCreamCard {
        Text("دسترسی‌های سریع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { showAnnouncementDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_open_announcement_btn"),
          ) {
            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("اطلاعیه جدید", maxLines = 1)
          }
          Button(
            onClick = { showFreeAgentDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_open_free_agent_btn"),
          ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("بازیکن آزاد", maxLines = 1)
          }
        }
        FilledTonalButton(
          onClick = {
            preselectedGiftUid = null
            showGiftDialog = true
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_open_gift_btn"),
        ) {
          Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("انتقال / تغییر سکه و الماس (انتخاب گروهی یا همه)")
        }
      }
    }

    item {
      ClubCreamCard(modifier = Modifier.testTag("admin_maintenance_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("غیرفعالسازی موقت بازی / بروزرسانی اجباری", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              "نسخه فعلی اپ: ${JalaliCalendar.toPersianDigits(BuildConfig.VERSION_CODE.toString())} • کاربران نسخه‌های پایین‌تر صفحه آپدیت مایکت را می‌بینند (بدون پاک‌شدن دیتابیس).",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = maintEnabled,
            onCheckedChange = { maintEnabled = it },
            modifier = Modifier.testTag("admin_maintenance_switch"),
          )
        }
        OutlinedTextField(
          value = minVersionInput,
          onValueChange = { minVersionInput = it.filter(Char::isDigit).take(4) },
          label = { Text("حداقل versionCode مجاز") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_min_version_input"),
        )
        OutlinedTextField(
          value = maintMessageInput,
          onValueChange = { maintMessageInput = it },
          label = { Text("پیام بروزرسانی / نگهداری برای کاربران") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = maintUrlInput,
          onValueChange = { maintUrlInput = it },
          label = { Text("لینک مایکت") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = {
            onSaveMaintenance(
              maintEnabled,
              minVersionInput.toIntOrNull() ?: (BuildConfig.VERSION_CODE + 1),
              maintMessageInput,
              maintUrlInput,
            ) {}
          },
          enabled = !feedback.isBusyFor("admin_maintenance"),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_save_maintenance_btn"),
        ) { Text("ذخیره تنظیمات وضعیت بازی") }
      }
    }

    item {
      SectionHeader("کاربران ثبت‌شده (${JalaliCalendar.toPersianDigits(filteredUsers.size.toString())})")
    }

    item {
      OutlinedTextField(
        value = userSearchQuery,
        onValueChange = { userSearchQuery = it },
        label = { Text("جست‌وجوی کاربر بر اساس نام، شناسه CL یا باشگاه") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("admin_users_search_input"),
      )
    }

    items(filteredUsers, key = { it.uid }) { user ->
      val clubName = user.clubId?.let { clubsById[it]?.nameFa } ?: user.clubNameFa ?: "بدون باشگاه"
      val isSelfAdmin = AdminAccessPolicy.isGameAdmin(user)
      ClubCreamCard(modifier = Modifier.testTag("admin_user_row_${user.uid}")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          UserAvatarImage(avatarUrl = user.avatarUrl, contentDescription = user.displayName, size = 40.dp)
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              if (user.banned) {
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.errorContainer) {
                  Text(
                    "مسدود",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Text(
              "${user.publicId} • $clubName",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              "سکه: ${JalaliCalendar.toPersianDigits(user.fcTokenBalance.toString())} | الماس: ${JalaliCalendar.toPersianDigits(user.diamondBalance.toString())}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = {
              preselectedGiftUid = user.uid
              showGiftDialog = true
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_gift_user_${user.uid}_btn"),
          ) { Text("سکه / الماس") }
          if (!isSelfAdmin) {
            OutlinedButton(
              onClick = { banTargetUser = user },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_ban_user_${user.uid}_btn"),
            ) {
              Text(
                if (user.banned) "رفع مسدودیت" else "مسدود کردن",
                color = if (user.banned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}
