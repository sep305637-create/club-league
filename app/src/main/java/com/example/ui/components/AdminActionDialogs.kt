package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.*
import com.example.data.repository.CustomFreeAgentSpec
import com.example.util.JalaliCalendar

@Composable
fun BannedAccountScreen(
  profile: UserProfileDto,
  onLogout: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(20.dp)
      .testTag("banned_account_screen"),
    contentAlignment = Alignment.Center,
  ) {
    ClubCreamCard(modifier = Modifier.widthIn(max = 500.dp)) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          Icons.Rounded.GppBad,
          contentDescription = "حساب مسدود",
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(64.dp),
        )
        Text(
          "حساب کاربری مسدود شده است",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
        )
        Text(
          text = profile.bannedReason?.takeIf { it.isNotBlank() }
            ?: "حساب کاربری شما به دلیل نقض قوانین کلاب لیگ مسدود شده است.",
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "نام حساب: ${profile.displayName} (${profile.publicId})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = onLogout,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("banned_logout_btn"),
        ) {
          Icon(Icons.Rounded.Logout, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("خروج از حساب")
        }
      }
    }
  }
}

@Composable
fun MaintenanceBlockedScreen(
  config: AppStatusConfigDto,
  onSignInForAdminCheck: (() -> Unit)? = null,
  onLogout: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(20.dp)
      .testTag("maintenance_blocked_screen"),
    contentAlignment = Alignment.Center,
  ) {
    ClubCreamCard(modifier = Modifier.widthIn(max = 520.dp)) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(
          Icons.Rounded.SystemUpdate,
          contentDescription = "بروزرسانی اجباری",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(64.dp),
        )
        Text(
          "بروزرسانی جدید کلاب لیگ",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = config.messageFa.ifBlank {
            "بازی به دلیل انتشار نسخه جدید به‌صورت موقت غیرفعال شده است. برای ادامه، لطفاً آخرین نسخه را از مایکت دریافت و نصب کنید."
          },
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "نسخه فعلی نصب‌شده: ${JalaliCalendar.toPersianDigits(BuildConfig.VERSION_CODE.toString())} • حداقل نسخه موردنیاز: ${JalaliCalendar.toPersianDigits(config.minRequiredVersionCode.toString())}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = {
            val url = config.updateUrl.ifBlank { "https://myket.ir/app/ir.aliibnabitalib.schoolapp" }
            runCatching {
              context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("maintenance_update_myket_btn"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("دریافت نسخه جدید از مایکت")
        }
        if (onSignInForAdminCheck != null) {
          TextButton(
            onClick = onSignInForAdminCheck,
            modifier = Modifier.fillMaxWidth().testTag("maintenance_admin_signin_btn"),
          ) {
            Text("ورود با حساب دیگر / بررسی دسترسی")
          }
        }
        if (onLogout != null) {
          OutlinedButton(
            onClick = onLogout,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("maintenance_logout_btn"),
          ) { Text("خروج از حساب") }
        }
      }
    }
  }
}

@Composable
fun AdminGiftCurrencyDialog(
  users: List<UserProfileDto>,
  clubsById: Map<String, ClubDto>,
  preselectedUid: String? = null,
  isBusy: Boolean,
  onSubmit: (recipientUids: List<String>, coinDelta: Long, diamondDelta: Long, noteFa: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val selectedUids = remember(preselectedUid) {
    mutableStateListOf<String>().apply {
      if (!preselectedUid.isNullOrBlank()) add(preselectedUid)
    }
  }
  var coinText by remember { mutableStateOf("5000") }
  var diamondText by remember { mutableStateOf("10") }
  var noteText by remember { mutableStateOf("") }

  val filteredUsers = remember(users, searchQuery, clubsById) {
    val q = searchQuery.trim().lowercase()
    users.filter { u ->
      if (q.isEmpty()) true
      else {
        val clubName = u.clubId?.let { clubsById[it]?.nameFa } ?: u.clubNameFa.orEmpty()
        u.displayName.lowercase().contains(q) ||
          u.publicId.lowercase().contains(q) ||
          clubName.lowercase().contains(q)
      }
    }
  }

  val allFilteredSelected = filteredUsers.isNotEmpty() && filteredUsers.all { it.uid in selectedUids }
  val coinDelta = coinText.trim().toLongOrNull() ?: 0L
  val diamondDelta = diamondText.trim().toLongOrNull() ?: 0L

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("انتقال / تغییر سکه و الماس کاربران", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (preselectedUid == null) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("جست‌وجوی نام، شناسه CL یا باشگاه") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("gift_user_search_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = allFilteredSelected,
                onCheckedChange = { checked ->
                  if (checked) {
                    filteredUsers.forEach { u -> if (u.uid !in selectedUids) selectedUids.add(u.uid) }
                  } else {
                    filteredUsers.forEach { u -> selectedUids.remove(u.uid) }
                  }
                },
                modifier = Modifier.testTag("gift_select_all_checkbox"),
              )
              Text("انتخاب همه (${JalaliCalendar.toPersianDigits(filteredUsers.size.toString())})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Text("انتخاب‌شده: ${JalaliCalendar.toPersianDigits(selectedUids.size.toString())}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          }
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(filteredUsers, key = { it.uid }) { user ->
              val checked = user.uid in selectedUids
              val clubTitle = user.clubId?.let { clubsById[it]?.nameFa } ?: user.clubNameFa ?: "بدون باشگاه"
              Surface(
                onClick = {
                  if (checked) selectedUids.remove(user.uid) else selectedUids.add(user.uid)
                },
                shape = RoundedCornerShape(10.dp),
                color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = checked,
                    onCheckedChange = { c ->
                      if (c) {
                        if (user.uid !in selectedUids) selectedUids.add(user.uid)
                      } else selectedUids.remove(user.uid)
                    },
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${user.displayName} (${user.publicId})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("$clubTitle • سکه: ${JalaliCalendar.toPersianDigits(user.fcTokenBalance.toString())} | الماس: ${JalaliCalendar.toPersianDigits(user.diamondBalance.toString())}", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }
        } else {
          val singleUser = users.find { it.uid == preselectedUid }
          if (singleUser != null) {
            Text(
              "کاربر مقصد: ${singleUser.displayName} (${singleUser.publicId})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = coinText,
            onValueChange = { coinText = it.filterIndexed { i, c -> c.isDigit() || (i == 0 && c == '-') }.take(10) },
            label = { Text("سکه (+/-)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("gift_coin_input"),
          )
          OutlinedTextField(
            value = diamondText,
            onValueChange = { diamondText = it.filterIndexed { i, c -> c.isDigit() || (i == 0 && c == '-') }.take(7) },
            label = { Text("الماس (+/-)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("gift_diamond_input"),
          )
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(selected = coinDelta == 10000L, onClick = { coinText = "10000" }, label = { Text("+۱۰٬۰۰۰ سکه", maxLines = 1, softWrap = false) })
          FilterChip(selected = diamondDelta == 25L, onClick = { diamondText = "25" }, label = { Text("+۲۵ الماس", maxLines = 1, softWrap = false) })
          FilterChip(selected = coinDelta == -5000L, onClick = { coinText = "-5000" }, label = { Text("-۵٬۰۰۰ سکه", maxLines = 1, softWrap = false) })
        }
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text("توضیح اختیاری در داشبورد مالی کاربر") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("gift_note_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(selectedUids.toList(), coinDelta, diamondDelta, noteText) },
        enabled = !isBusy && selectedUids.isNotEmpty() && (coinDelta != 0L || diamondDelta != 0L),
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_gift_currency_btn"),
      ) { Text("اعمال تغییر") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("انصراف") }
    },
  )
}

@Composable
fun AdminCreateAnnouncementDialog(
  isBusy: Boolean,
  onSubmit: (titleFa: String, body: String, importance: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var importance by remember { mutableStateOf("important") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = { Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("ثبت اطلاعیه رسمی بازی", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("عنوان اطلاعیه") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("announcement_title_input"),
        )
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("متن کامل اطلاعیه") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth().testTag("announcement_body_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = importance == "important",
            onClick = { importance = "important" },
            label = { Text("فوری و مهم") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          )
          FilterChip(
            selected = importance == "normal",
            onClick = { importance = "normal" },
            label = { Text("اطلاعیه عادی") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(title, body, importance) },
        enabled = !isBusy && title.trim().length >= 2 && body.trim().length >= 2,
        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_announcement_btn"),
      ) { Text("انتشار اطلاعیه") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("انصراف") }
    },
  )
}

@Composable
fun AdminCreateFreeAgentDialog(
  isBusy: Boolean,
  onSubmit: (CustomFreeAgentSpec) -> Unit,
  onDismiss: () -> Unit,
) {
  var nameFa by remember { mutableStateOf("") }
  var nameOrig by remember { mutableStateOf("") }
  var nationality by remember { mutableStateOf("ایران") }
  var ageText by remember { mutableStateOf("23") }
  var primaryPos by remember { mutableStateOf("FW") }
  var detailedPos by remember { mutableStateOf("ST") }
  var preferredFoot by remember { mutableStateOf("راست") }
  var ovrText by remember { mutableStateOf("84") }
  var coinPriceText by remember { mutableStateOf("8500") }
  var diamondPriceText by remember { mutableStateOf("10") }

  var paceText by remember { mutableStateOf("84") }
  var shootingText by remember { mutableStateOf("85") }
  var passingText by remember { mutableStateOf("80") }
  var defendingText by remember { mutableStateOf("45") }
  var physicalText by remember { mutableStateOf("81") }
  var dribblingText by remember { mutableStateOf("84") }
  var gkText by remember { mutableStateOf("18") }
  var ballCtrlText by remember { mutableStateOf("83") }
  var staminaText by remember { mutableStateOf("82") }
  var tacklingText by remember { mutableStateOf("44") }
  var positioningText by remember { mutableStateOf("84") }
  var reactionsText by remember { mutableStateOf("83") }

  fun applyPresetsForOvrAndPos(pos: String, ovr: Int) {
    val safeOvr = ovr.coerceIn(45, 99)
    val isGk = pos == "GK"
    val isDf = pos == "DF"
    val isFw = pos == "FW"
    paceText = (if (isGk) (safeOvr - 26) else (safeOvr + 1)).coerceIn(20, 99).toString()
    shootingText = (if (isFw) safeOvr + 2 else if (isGk) 20 else safeOvr - 12).coerceIn(15, 99).toString()
    passingText = (safeOvr - if (isGk) 15 else 2).coerceIn(20, 99).toString()
    defendingText = (if (isDf) safeOvr + 2 else if (isGk) 25 else safeOvr - 26).coerceIn(15, 99).toString()
    physicalText = safeOvr.coerceIn(25, 99).toString()
    dribblingText = (if (isGk) 25 else safeOvr).coerceIn(20, 99).toString()
    gkText = (if (isGk) safeOvr + 2 else 15).coerceIn(10, 99).toString()
    ballCtrlText = (if (isGk) 35 else safeOvr).coerceIn(20, 99).toString()
    staminaText = (safeOvr - 2).coerceIn(30, 99).toString()
    tacklingText = (if (isDf) safeOvr + 1 else safeOvr - 25).coerceIn(15, 99).toString()
    positioningText = safeOvr.coerceIn(25, 99).toString()
    reactionsText = safeOvr.coerceIn(25, 99).toString()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("افزودن بازیکن آزاد اختصاصی", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(value = nameFa, onValueChange = { nameFa = it }, label = { Text("نام فارسی بازیکن*") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("fa_name_input"))
        OutlinedTextField(value = nameOrig, onValueChange = { nameOrig = it }, label = { Text("نام انگلیسی (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = nationality, onValueChange = { nationality = it }, label = { Text("ملیت") }, singleLine = true, modifier = Modifier.weight(1.2f))
          OutlinedTextField(value = ageText, onValueChange = { ageText = it.filter(Char::isDigit).take(2) }, label = { Text("سن") }, singleLine = true, modifier = Modifier.weight(0.8f).testTag("fa_age_input"))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("GK" to "GK", "DF" to "DF", "MF" to "MF", "FW" to "FW").forEach { (k, lbl) ->
            FilterChip(
              selected = primaryPos == k,
              onClick = {
                primaryPos = k
                detailedPos = when (k) {
                  "GK" -> "GK"
                  "DF" -> "CB"
                  "MF" -> "CM"
                  else -> "ST"
                }
                applyPresetsForOvrAndPos(k, ovrText.toIntOrNull() ?: 80)
              },
              label = { Text(lbl) },
              modifier = Modifier.weight(1f),
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = detailedPos, onValueChange = { detailedPos = it.uppercase().take(6) }, label = { Text("پست دقیق") }, singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(
            value = ovrText,
            onValueChange = {
              ovrText = it.filter(Char::isDigit).take(2)
              ovrText.toIntOrNull()?.let { o -> applyPresetsForOvrAndPos(primaryPos, o) }
            },
            label = { Text("OVR (۴۰-۹۹)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fa_ovr_input"),
          )
        }
        Text("پای تخصصی:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf("راست", "چپ", "هر دو").forEach { foot ->
            FilterChip(
              selected = preferredFoot == foot,
              onClick = { preferredFoot = foot },
              label = { Text(foot, maxLines = 1, softWrap = false) },
              modifier = Modifier.testTag("fa_foot_$foot"),
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = coinPriceText, onValueChange = { coinPriceText = it.filter(Char::isDigit).take(6) }, label = { Text("قیمت سکه") }, singleLine = true, modifier = Modifier.weight(1f).testTag("fa_coin_price_input"))
          OutlinedTextField(value = diamondPriceText, onValueChange = { diamondPriceText = it.filter(Char::isDigit).take(3) }, label = { Text("قیمت الماس") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        HorizontalDivider()
        Text("۱۲ ویژگی فنی بازیکن (۱ تا ۹۹)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AttrNumField("شوت", shootingText, { shootingText = it }, Modifier.weight(1f))
          AttrNumField("سرعت", paceText, { paceText = it }, Modifier.weight(1f))
          AttrNumField("پاس", passingText, { passingText = it }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AttrNumField("دریبل", dribblingText, { dribblingText = it }, Modifier.weight(1f))
          AttrNumField("دفاع", defendingText, { defendingText = it }, Modifier.weight(1f))
          AttrNumField("قدرت", physicalText, { physicalText = it }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AttrNumField("دروازه", gkText, { gkText = it }, Modifier.weight(1f))
          AttrNumField("کنترل", ballCtrlText, { ballCtrlText = it }, Modifier.weight(1f))
          AttrNumField("استقامت", staminaText, { staminaText = it }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AttrNumField("تکل", tacklingText, { tacklingText = it }, Modifier.weight(1f))
          AttrNumField("جای‌گیری", positioningText, { positioningText = it }, Modifier.weight(1f))
          AttrNumField("واکنش", reactionsText, { reactionsText = it }, Modifier.weight(1f))
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val safeOvr = (ovrText.toIntOrNull() ?: 80).coerceIn(40, 99)
          onSubmit(
            CustomFreeAgentSpec(
              nameFa = nameFa,
              nameOriginal = nameOrig,
              nationalityFa = nationality,
              age = (ageText.toIntOrNull() ?: 23).coerceIn(17, 45),
              primaryPosition = primaryPos,
              detailedPosition = detailedPos,
              preferredFootFa = preferredFoot,
              ovr = safeOvr,
              pace = (paceText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              shooting = (shootingText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              passing = (passingText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              defending = (defendingText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              physical = (physicalText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              dribbling = (dribblingText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              goalkeeping = (gkText.toIntOrNull() ?: 15).coerceIn(1, 99),
              ballControl = (ballCtrlText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              stamina = (staminaText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              tackling = (tacklingText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              positioning = (positioningText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              reactions = (reactionsText.toIntOrNull() ?: safeOvr).coerceIn(1, 99),
              coinPrice = (coinPriceText.toLongOrNull() ?: 5000L).coerceAtLeast(500L),
              diamondPrice = (diamondPriceText.toIntOrNull() ?: 0).coerceAtLeast(0),
            )
          )
        },
        enabled = !isBusy && nameFa.trim().length >= 2,
        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_custom_fa_btn"),
      ) { Text("ثبت بازیکن آزاد") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}

@Composable
private fun AttrNumField(
  label: String,
  value: String,
  onChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = { onChange(it.filter(Char::isDigit).take(2)) },
    label = { Text(label, maxLines = 1) },
    singleLine = true,
    modifier = modifier,
  )
}

@Composable
fun AdminBanConfirmDialog(
  targetName: String,
  currentlyBanned: Boolean,
  isBusy: Boolean,
  onConfirm: (reasonFa: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Icon(
        if (currentlyBanned) Icons.Rounded.LockOpen else Icons.Rounded.Block,
        contentDescription = null,
        tint = if (currentlyBanned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
      )
    },
    title = {
      Text(
        if (currentlyBanned) "رفع مسدودیت $targetName" else "مسدودسازی حساب $targetName",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          if (currentlyBanned) "با تأیید این گزینه، این کاربر دوباره می‌تواند وارد کلاب لیگ شود."
          else "پس از مسدودسازی، این کاربر امکان ورود و ادامه بازی را نخواهد داشت.",
          style = MaterialTheme.typography.bodyMedium,
        )
        if (!currentlyBanned) {
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("دلیل مسدودسازی (اختیاری)") },
            modifier = Modifier.fillMaxWidth().testTag("ban_reason_input"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(reason) },
        enabled = !isBusy,
        colors = if (currentlyBanned) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_ban_action_btn"),
      ) {
        Text(if (currentlyBanned) "رفع مسدودیت" else "مسدودسازی")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}
