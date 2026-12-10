package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun ClubDashboardScreen(
  profile: UserProfileDto,
  club: ClubDto?,
  league: LeagueDto?,
  nextMatch: MatchDto?,
  squadCount: Int,
  nowMs: Long = System.currentTimeMillis(),
  isAdmin: Boolean = false,
  feedback: ClubHubFeedback,
  onClearFeedback: () -> Unit,
  onCompleteTutorial: () -> Unit,
  onNavigateLineup: () -> Unit,
  onNavigatePlayers: () -> Unit,
  onNavigateTraining: () -> Unit,
  onNavigateMatches: () -> Unit,
  onNavigateTransfers: () -> Unit,
  onNavigateStadium: () -> Unit,
  onNavigateNews: () -> Unit,
  onNavigateResume: () -> Unit,
  onNavigateTable: () -> Unit = {},
  onNavigateCoaches: () -> Unit = {},
  onNavigateFinancial: () -> Unit = {},
  onNavigateAdmin: () -> Unit = {},
) {
  var tutorialStep by remember { mutableIntStateOf(0) }
  val tutorialSteps =
    listOf(
      "خوش آمدید! در بخش «بازیکنان» با لمس هر بازیکن ۱۲ ویژگی اعشاری و صفحه تمرین او را ببینید؛ از سن ۳۵ سالگی رشد تمرینی غیرفعال است.",
      "پیش از هر بازی در بخش «ترکیب»، زمین راست و نیمکت چپ، ۷ آرایش، ۱۰ تاکتیک و ۵ استراتژی مستقل در دسترس شماست.",
      "نتایج مسابقات به مدت ۳ دقیقه در وضعیت «در حال اجرا» پنهان می‌مانند و پاداش سکه در داشبورد مالی ثبت می‌شود.",
    )

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ClubCreamCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          ClubLogoBadge(
            clubId = club?.id,
            clubNameFa = club?.nameFa ?: "باشگاه من",
            shortCode = club?.shortCode ?: "",
            size = 54.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              club?.nameFa ?: "باشگاه من",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              UserAvatarImage(
                avatarUrl = profile.avatarUrl,
                contentDescription = profile.displayName,
                size = 24.dp,
              )
              if (league != null) {
                LeagueLogoBadge(
                  leagueCode = league.code,
                  contentDescription = league.nameFa,
                  size = 22.dp,
                )
              }
              Text(
                "${league?.nameFa ?: "بدون لیگ"} • سرمربی: ${profile.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FcTokenBadge(balance = profile.fcTokenBalance, isInfinite = isAdmin)
          DiamondBadge(balance = profile.diamondBalance, isInfinite = isAdmin)
        }
      }
    }

    if (!profile.tutorialCompleted) {
      item {
        ClubCreamCard(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.testTag("tutorial_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "راهنمای شروع سریع (${JalaliCalendar.toPersianDigits((tutorialStep + 1).toString())}/${JalaliCalendar.toPersianDigits(tutorialSteps.size.toString())})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            TextButton(onClick = onCompleteTutorial, modifier = Modifier.testTag("skip_tutorial_btn")) {
              Text("رد کردن")
            }
          }
          Text(
            tutorialSteps[tutorialStep],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
              onClick = {
                if (tutorialStep < tutorialSteps.lastIndex) tutorialStep++ else onCompleteTutorial()
              },
              modifier = Modifier.testTag("next_tutorial_btn"),
            ) {
              Text(if (tutorialStep < tutorialSteps.lastIndex) "مرحله بعد" else "پایان راهنما")
            }
          }
        }
      }
    }

    item {
      ClubCreamCard(modifier = Modifier.testTag("next_match_alert_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.SportsSoccer, contentDescription = "بازی بعدی", tint = MaterialTheme.colorScheme.primary)
          Text("وضعیت مسابقه پیش‌رو", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (nextMatch == null) {
          Text(
            "در حال حاضر مسابقه‌ای برنامه‌ریزی نشده است. می‌توانید از بخش «مسابقات» دیدار دوستانه ثبت کنید.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ClubLogoBadge(
              clubId = nextMatch.homeClubId,
              clubNameFa = nextMatch.homeClubName,
              size = 36.dp,
            )
            Text(
              nextMatch.homeClubName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
            )
            Text(
              "VS",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              nextMatch.awayClubName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
            )
            ClubLogoBadge(
              clubId = nextMatch.awayClubId,
              clubNameFa = nextMatch.awayClubName,
              size = 36.dp,
            )
          }
          Text(
            "تاریخ: ${nextMatch.kickoffJalali} • ساعت ${nextMatch.kickoffIrst} به وقت ایران",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (nextMatch.status == "in_progress") {
            val liveNowMs by produceState(initialValue = nowMs, key1 = nextMatch.id) {
              while (true) {
                kotlinx.coroutines.delay(1000L)
                value = System.currentTimeMillis()
              }
            }
            val remSec = (((nextMatch.revealAtMs ?: 0L) - liveNowMs) / 1000L).coerceAtLeast(0L)
            CountdownRevealChip(remainingSeconds = remSec)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onNavigateLineup,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dash_lineup_btn"),
          ) {
            Text("تنظیم ترکیب")
          }
          OutlinedButton(
            onClick = onNavigateMatches,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dash_matches_btn"),
          ) {
            Text("اتاق مسابقه")
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(
          title = "هواداران باشگاه",
          value = (club?.fansCount ?: 0).toString(),
          icon = Icons.Rounded.Groups,
          modifier = Modifier.weight(1f),
        )
        StatTile(
          title = "روحیه هواداران",
          value = "${club?.fansMood ?: 70}٪",
          icon = Icons.Rounded.Favorite,
          accentColor = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(
          title = "تعداد بازیکنان",
          value = "$squadCount / ۲۰",
          icon = Icons.Rounded.Person,
          modifier = Modifier.weight(1f),
        )
        StatTile(
          title = "امتیاز فصل",
          value = (club?.pts ?: 0).toString(),
          icon = Icons.Rounded.EmojiEvents,
          accentColor = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item { SectionHeader("دسترسی سریع بخش‌های مدیریت") }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickShortcutCard("بازیکنان", Icons.Rounded.Group, onNavigatePlayers, Modifier.weight(1f).testTag("shortcut_players"))
          QuickShortcutCard("باشگاه تمرینی", Icons.Rounded.FitnessCenter, onNavigateTraining, Modifier.weight(1f).testTag("shortcut_training"))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickShortcutCard("مربیان تمرین", Icons.Rounded.Sports, onNavigateCoaches, Modifier.weight(1f).testTag("shortcut_coaches"))
          QuickShortcutCard("داشبورد مالی", Icons.Rounded.AccountBalanceWallet, onNavigateFinancial, Modifier.weight(1f).testTag("shortcut_financial"))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickShortcutCard("نقل‌وانتقالات", Icons.Rounded.SwapHoriz, onNavigateTransfers, Modifier.weight(1f).testTag("shortcut_transfers"))
          QuickShortcutCard("ورزشگاه و هوادار", Icons.Rounded.Stadium, onNavigateStadium, Modifier.weight(1f).testTag("shortcut_stadium"))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickShortcutCard("جدول لیگ", Icons.Rounded.Leaderboard, onNavigateTable, Modifier.weight(1f).testTag("shortcut_table"))
          QuickShortcutCard("اخبار فوتبال", Icons.Rounded.Newspaper, onNavigateNews, Modifier.weight(1f).testTag("shortcut_news"))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickShortcutCard("رزومه مربی", Icons.Rounded.MilitaryTech, onNavigateResume, Modifier.weight(1f).testTag("shortcut_resume"))
          if (isAdmin) {
            QuickShortcutCard("مدیریت کل بازی", Icons.Rounded.AdminPanelSettings, onNavigateAdmin, Modifier.weight(1f).testTag("shortcut_admin"))
          } else {
            Spacer(Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun QuickShortcutCard(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    shadowElevation = 2.dp,
    modifier = modifier.heightIn(min = 54.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(32.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
      }
      Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }
  }
}
