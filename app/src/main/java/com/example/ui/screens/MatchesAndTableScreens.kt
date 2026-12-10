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
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun MatchesScreen(
  myClub: ClubDto?,
  allClubs: List<ClubDto>,
  allPlayers: List<PlayerDto>,
  matches: List<MatchDto>,
  economy: EconomyConfigDto,
  nowMs: Long = System.currentTimeMillis(),
  pendingNotificationsCount: Int = 0,
  feedback: ClubHubFeedback,
  onScheduleFriendly: (ClubDto, ClubDto, Long) -> Unit,
  onOpenNotifications: () -> Unit = {},
  onOpenClubProfile: (ClubDto) -> Unit = {},
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var showFriendlyDialog by remember { mutableStateOf(false) }
  var selectedOpponentId by remember { mutableStateOf<String?>(null) }
  var friendlyOfferCost by remember(economy) { mutableLongStateOf(economy.friendlyCostMin.coerceAtLeast(100L)) }
  var lineupPreviewMatch by remember { mutableStateOf<MatchDto?>(null) }

  lineupPreviewMatch?.let { pm ->
    MatchLineupPreviewDialog(
      match = pm,
      homeClub = allClubs.find { it.id == pm.homeClubId },
      awayClub = allClubs.find { it.id == pm.awayClubId },
      allPlayers = allPlayers,
      onDismiss = { lineupPreviewMatch = null },
    )
  }

  val opponents = remember(allClubs, myClub?.id) {
    allClubs.filter { it.id != myClub?.id && it.ownerUid.isNotBlank() }
  }

  if (showFriendlyDialog && myClub != null) {
    val pool = opponents.ifEmpty { allClubs.filter { it.id != myClub.id }.take(8) }
    val selectedOpp = pool.find { it.id == selectedOpponentId } ?: pool.firstOrNull()
    val dialogKickoffIrst = if (selectedOpp != null) {
      GameDomainLogic.resolveFriendlyKickoffIrst(
        homeClubId = myClub.id,
        awayClubId = selectedOpp.id,
        homeClubName = myClub.nameFa,
        awayClubName = selectedOpp.nameFa,
      )
    } else {
      GameDomainLogic.DEFAULT_FRIENDLY_KICKOFF_IRST
    }
    AlertDialog(
      onDismissRequest = { showFriendlyDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("درخواست بازی دوستانه (ساعت $dialogKickoffIrst ایران)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (opponents.isEmpty()) {
            Text("در حال حاضر باشگاه دیگری دارای مربی واقعی نیست. می‌توانید دوستانه با حریف انتخابی تمرین کنید.")
          }
          pool.take(6).forEach { opp ->
            val picked = (selectedOpponentId ?: pool.firstOrNull()?.id) == opp.id
            FilterChip(
              selected = picked,
              onClick = { selectedOpponentId = opp.id },
              leadingIcon = {
                ClubLogoBadge(
                  clubId = opp.id,
                  clubNameFa = opp.nameFa,
                  shortCode = opp.shortCode,
                  size = 24.dp,
                )
              },
              label = { Text("${opp.nameFa} (${opp.leagueCode})") },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
          }
          Text(
            "هزینه مسابقه: ${JalaliCalendar.toPersianDigits(friendlyOfferCost.toString())} FC Coin (بازه ${JalaliCalendar.toPersianDigits(economy.friendlyCostMin.toString())} تا ${JalaliCalendar.toPersianDigits(economy.friendlyCostMax.toString())})",
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = friendlyOfferCost.toFloat(),
            onValueChange = { friendlyOfferCost = it.toLong() },
            valueRange = economy.friendlyCostMin.toFloat()..economy.friendlyCostMax.coerceAtLeast(economy.friendlyCostMin + 100L).toFloat(),
          )
        }
      },
      confirmButton = {
        val pool = opponents.ifEmpty { allClubs.filter { it.id != myClub.id } }
        val opp = pool.find { it.id == selectedOpponentId } ?: pool.firstOrNull()
        Button(
          onClick = {
            if (opp != null) onScheduleFriendly(myClub, opp, friendlyOfferCost)
            showFriendlyDialog = false
          },
          enabled = opp != null && !feedback.isBusyFor("schedule_friendly_${opp.id}"),
          modifier = Modifier.testTag("confirm_friendly_btn"),
        ) { Text("ثبت بازی دوستانه") }
      },
      dismissButton = { TextButton(onClick = { showFriendlyDialog = false }) { Text("انصراف") } },
    )
  }

  val myMatches = remember(matches, myClub?.id) {
    matches.filter { myClub != null && (it.homeClubId == myClub.id || it.awayClubId == myClub.id) }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("matches_scroll"),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "مسابقات و تقویم بازی‌ها",
        subtitle = "لیگ: جمعه ساعت ۱۴:۰۰، شنبه ساعت ۱۳:۰۰، یکشنبه ساعت ۱۲:۰۰، دوشنبه ساعت ۱۶:۰۰، سه‌شنبه ساعت ۱۷:۳۰، چهارشنبه ساعت ۲۰:۰۰، پنجشنبه ساعت ۲۱:۰۰ • دوستانه ساعت ۱۹:۰۰ • سوپرکاپ ساعت ۲۲:۰۰",
        trailing =
          if (myClub != null) {
            {
              Button(
                onClick = { showFriendlyDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("open_friendly_dialog_btn"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "دوستانه")
                Spacer(Modifier.width(4.dp))
                Text("دوستانه")
              }
            }
          } else null,
      )
    }

    if (pendingNotificationsCount > 0) {
      item {
        ClubCreamCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "${JalaliCalendar.toPersianDigits(pendingNotificationsCount.toString())} اعلان / دعوت بازی دوستانه جدید",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                "برای قبول یا رد درخواست‌های بازی دوستانه و پیشنهادهای انتقال وارد بخش اعلان‌ها شوید.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
            Button(
              onClick = onOpenNotifications,
              modifier = Modifier.heightIn(min = 48.dp).testTag("matches_open_notifications_btn"),
            ) { Text("مشاهده") }
          }
        }
      }
    }

    if (myMatches.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.SportsSoccer,
          title = "هنوز مسابقه‌ای ثبت نشده است",
          subtitle = "مسابقات لیگ پس از فعال‌سازی لیگ در جمعه ۰۰:۰۰ آغاز می‌شوند. همچنین می‌توانید از پروفایل هر باشگاه یا دکمه «دوستانه» یک بازی دوستانه ثبت کنید.",
        )
      }
    }

    items(myMatches, key = { it.id }) { m ->
      val homeClub = allClubs.find { it.id == m.homeClubId }
      val awayClub = allClubs.find { it.id == m.awayClubId }
      if (m.status == "completed") {
        MatchResultCard(
          match = m,
          myClubId = myClub?.id,
          homeClub = homeClub,
          awayClub = awayClub,
          onOpenClubProfile = onOpenClubProfile,
        )
      } else {
        ClubCreamCard(modifier = Modifier.testTag("match_card_${m.id}")) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = when {
                  m.matchType == "friendly" -> "دوستانه"
                  SuperCupEngine.isSuperCupMatch(m) -> "سوپرکاپ"
                  m.matchType == "knockout" -> "جام حذفی"
                  else -> "لیگ • ${GameDomainLogic.roundTitleFa(m.roundNumber)}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
            Text("${m.kickoffJalali} • ساعت ${m.kickoffIrst}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = { homeClub?.let(onOpenClubProfile) },
              enabled = homeClub != null,
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
              modifier = Modifier.weight(1f),
            ) {
              Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClubLogoBadge(
                  clubId = m.homeClubId,
                  clubNameFa = m.homeClubName,
                  shortCode = homeClub?.shortCode ?: "",
                  size = 32.dp,
                )
                Text(m.homeClubName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
            Surface(
              color = MaterialTheme.colorScheme.primary,
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = "VS",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
            Surface(
              onClick = { awayClub?.let(onOpenClubProfile) },
              enabled = awayClub != null,
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
              modifier = Modifier.weight(1f),
            ) {
              Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClubLogoBadge(
                  clubId = m.awayClubId,
                  clubNameFa = m.awayClubName,
                  shortCode = awayClub?.shortCode ?: "",
                  size = 32.dp,
                )
                Text(m.awayClubName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }

          when (m.status) {
            "scheduled" -> {
              OutlinedButton(
                onClick = { lineupPreviewMatch = m },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("preview_lineup_${m.id}_btn"),
              ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("مشاهده ترکیب و شماره بازیکنان تیم‌ها")
              }
              Text(
                "این مسابقه در زمان مقرر به‌صورت خودکار آغاز و پس از قفل ۳ دقیقه‌ای ثبت می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            "in_progress" -> {
              val liveNowMs by produceState(initialValue = nowMs, key1 = m.id) {
                while (true) {
                  kotlinx.coroutines.delay(1000L)
                  value = System.currentTimeMillis()
                }
              }
              val remainingSec = (((m.revealAtMs ?: 0L) - liveNowMs) / 1000L).coerceAtLeast(0L)
              CountdownRevealChip(remainingSeconds = remainingSec)
              Text(
                if (remainingSec <= 0L) {
                  "در حال ثبت خودکار نتیجه نهایی و اتفاقات بازی..."
                } else {
                  "نتیجه و رویدادهای این دیدار پس از پایان شمارشگر ۳ دقیقه‌ای به‌صورت خودکار نمایش داده می‌شوند."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
