package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.util.JalaliCalendar

@Composable
fun PublicUserProfileDialog(
  target: CoachPublicDto,
  currentUid: String,
  clubsById: Map<String, ClubDto>,
  leaguesByCode: Map<String, LeagueDto>,
  allMatches: List<MatchDto> = emptyList(),
  isBusy: Boolean,
  isBusyFor: (String) -> Boolean = { isBusy },
  isAdmin: Boolean = false,
  allUsersForAdmin: List<UserProfileDto> = emptyList(),
  onGiftCurrency: (List<String>, Long, Long, String, () -> Unit) -> Unit = { _, _, _, _, done -> done() },
  onSetBanStatus: (String, Boolean, String?, () -> Unit) -> Unit = { _, _, _, done -> done() },
  onOpenClubProfile: (ClubDto) -> Unit = {},
  onReportUser: (CoachPublicDto) -> Unit,
  onDismiss: () -> Unit,
) {
  val isMe = target.uid == currentUid
  val targetClub = target.clubId?.let { clubsById[it] }
  val leagueName = (target.leagueCode ?: targetClub?.leagueCode)?.let { leaguesByCode[it]?.nameFa }
  val targetAdminUser = remember(allUsersForAdmin, target.uid) {
    allUsersForAdmin.find { it.uid == target.uid }
  }
  val isTargetBanned = targetAdminUser?.banned == true

  var showGiftDialog by remember { mutableStateOf(false) }
  var showBanDialog by remember { mutableStateOf(false) }

  if (showGiftDialog && isAdmin) {
    AdminGiftCurrencyDialog(
      users = allUsersForAdmin.ifEmpty {
        listOf(
          UserProfileDto(
            uid = target.uid,
            displayName = target.displayName,
            publicId = target.publicId,
            clubId = target.clubId,
            clubNameFa = target.clubNameFa,
          )
        )
      },
      clubsById = clubsById,
      preselectedUid = target.uid,
      isBusy = isBusy,
      onSubmit = { recipientUids, coinDelta, diamondDelta, noteFa ->
        onGiftCurrency(recipientUids, coinDelta, diamondDelta, noteFa) {
          showGiftDialog = false
        }
      },
      onDismiss = { showGiftDialog = false },
    )
  }

  if (showBanDialog && isAdmin) {
    AdminBanConfirmDialog(
      targetName = target.displayName,
      currentlyBanned = isTargetBanned,
      isBusy = isBusy,
      onConfirm = { reasonFa ->
        onSetBanStatus(target.uid, !isTargetBanned, reasonFa) {
          showBanDialog = false
        }
      },
      onDismiss = { showBanDialog = false },
    )
  }

  val wldStats = remember(target.clubId, allMatches, targetClub, target) {
    computeClubAllMatchesWld(
      clubId = target.clubId,
      allMatches = allMatches,
      fallbackClub = targetClub,
      fallbackManager = target,
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        UserAvatarImage(
          avatarUrl = target.avatarUrl,
          contentDescription = target.displayName,
          size = 54.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(target.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          if (target.publicId.isNotBlank()) {
            Text(
              "آیدی عمومی: ${target.publicId}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 480.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = { if (targetClub != null) onOpenClubProfile(targetClub) },
          enabled = targetClub != null,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (!target.clubId.isNullOrBlank()) {
                ClubLogoBadge(
                  clubId = target.clubId,
                  clubNameFa = target.clubNameFa ?: targetClub?.nameFa ?: "",
                  shortCode = targetClub?.shortCode ?: "",
                  size = 28.dp,
                )
              }
              Text(
                text = if (!target.clubNameFa.isNullOrBlank()) {
                  "باشگاه: ${target.clubNameFa}${if (leagueName != null) " ($leagueName)" else ""}"
                } else {
                  "وضعیت: مربی آزاد"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              if (targetClub != null) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "مشاهده تیم", tint = MaterialTheme.colorScheme.primary)
              }
            }
            if (target.joinedJalali.isNotBlank()) {
              Text(
                "تاریخ عضویت: ${target.joinedJalali}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (!isMe && !target.privacyShowClubStats) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              "نمایش آمار باشگاه و سابقه فنی توسط این کاربر محدود شده است.",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(10.dp),
            )
          }
        } else {
          ProfileWldSummaryRow(stats = wldStats)
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "کل مسابقات (لیگ، سوپرکاپ و دوستانه): ${JalaliCalendar.toPersianDigits(wldStats.total.toString())} بازی",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                "جام‌ها: ${JalaliCalendar.toPersianDigits(target.careerTitles.toString())} • امتیاز جهانی: ${JalaliCalendar.toPersianDigits(target.globalRankScore.toString())}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          if (!target.clubId.isNullOrBlank()) {
            ExpandableCompletedMatchesCard(
              clubId = target.clubId,
              matches = allMatches,
              allClubs = clubsById.values.toList(),
              onOpenClubProfile = onOpenClubProfile,
              maxItems = 5,
            )
          }
        }

        if (isAdmin && !isMe && target.uid.isNotBlank()) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { showGiftDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("public_profile_admin_gift_btn"),
            ) {
              Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("سکه / الماس", maxLines = 1)
            }
            OutlinedButton(
              onClick = { showBanDialog = true },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("public_profile_admin_ban_btn"),
            ) {
              Icon(
                if (isTargetBanned) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (isTargetBanned) "رفع مسدودیت" else "مسدودسازی", color = MaterialTheme.colorScheme.error, maxLines = 1)
            }
          }
        }

        if (!isMe) {
          OutlinedButton(
            onClick = { onReportUser(target) },
            enabled = !isBusyFor("report_${target.uid}"),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("public_profile_report_btn"),
          ) {
            Icon(Icons.Rounded.Flag, contentDescription = "گزارش تخلف", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("گزارش تخلف")
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("بستن") }
    },
  )
}
