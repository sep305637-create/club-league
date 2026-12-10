package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClubDto
import com.example.data.model.LeagueDto
import com.example.data.model.LeagueRewardsCatalog
import com.example.ui.components.*
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

private const val LEAGUE_WAITLIST_NOTICE =
  "توجه! لیگ‌ها پس از رسیدن تعداد کاربران به حدنصاب، به‌صورت خودکار آغاز خواهند شد. مسابقات در روز جمعه، ساعت ۰۰:۰۰ قرعه‌کشی شده و لیگ‌ها رسماً شروع خواهند شد.\n\nاز آنجا که این نسخه، نسخه اولیه بازی است، امکانات و تعداد تیم‌های موجود محدود خواهد بود. در به‌روزرسانی‌های آینده، امکانات بیشتری اضافه شده و محدودیت‌های فعلی برطرف خواهند شد."

@Composable
fun LeagueSelectScreen(
  leagues: List<LeagueDto>,
  feedback: ClubHubFeedback,
  onSelectLeague: (LeagueDto) -> Unit,
  onCheckActivation: (String) -> Unit,
  onClearFeedback: () -> Unit,
) {
  var previewPosterLeague by remember { mutableStateOf<LeagueDto?>(null) }
  var rewardsPreviewLeague by remember { mutableStateOf<LeagueDto?>(null) }

  if (rewardsPreviewLeague != null) {
    val lg = rewardsPreviewLeague!!
    AlertDialog(
      onDismissRequest = { rewardsPreviewLeague = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("جوایز و پاداش‌های ${lg.nameFa}", fontWeight = FontWeight.Bold) },
      text = {
        LeagueRewardsHighlightCard(
          rewards = LeagueRewardsCatalog.forLeague(lg.code),
          compact = false,
        )
      },
      confirmButton = {
        Button(onClick = {
          rewardsPreviewLeague = null
          onSelectLeague(lg)
        }) { Text("مشاهده ۱۴ باشگاه") }
      },
      dismissButton = {
        TextButton(onClick = { rewardsPreviewLeague = null }) { Text("بستن") }
      },
    )
  }

  if (previewPosterLeague != null) {
    val lg = previewPosterLeague!!
    val posterId = leaguePosterRes(lg.code)
    if (posterId != null) {
      AlertDialog(
        onDismissRequest = { previewPosterLeague = null },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("نمای کلی باشگاه‌های ${lg.nameFa}", fontWeight = FontWeight.Bold) },
        text = {
          Image(
            painter = painterResource(id = posterId),
            contentDescription = lg.nameFa,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(14.dp)),
          )
        },
        confirmButton = {
          Button(onClick = {
            previewPosterLeague = null
            onSelectLeague(lg)
          }) { Text("انتخاب باشگاه از این لیگ") }
        },
        dismissButton = {
          TextButton(onClick = { previewPosterLeague = null }) { Text("بستن") }
        },
      )
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "انتخاب لیگ حرفه‌ای (۷ لیگ معتبر)",
        subtitle = "هر لیگ دارای ۱۴ باشگاه تأییدشده است و بدون ربات اداره می‌شود. لیگ‌ها جمعه‌ها ساعت ۰۰:۰۰ به وقت ایران با حداقل ۱۱ مربی واقعی فعال می‌شوند.",
      )
    }

    item {
      YellowWarningBanner(
        text = LEAGUE_WAITLIST_NOTICE,
        testTag = "league_select_warning_banner",
      )
    }

    if (leagues.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.EmojiEvents,
          title = "در حال بارگذاری لیگ‌ها",
          subtitle = "داده لیگ‌ها از سرور ابری در حال همگام‌سازی است.",
        )
      }
    }

    items(leagues, key = { it.code }) { league ->
      val posterRes = leaguePosterRes(league.code)
      ClubCreamCard(modifier = Modifier.testTag("league_card_${league.code}")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val posterRes = leaguePosterRes(league.code)
          if (posterRes != null) {
            Surface(
              onClick = { previewPosterLeague = league },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier.size(68.dp),
            ) {
              LeagueLogoBadge(
                leagueCode = league.code,
                contentDescription = league.nameFa,
                size = 68.dp,
              )
            }
          } else {
            LeagueLogoBadge(
              leagueCode = league.code,
              contentDescription = league.nameFa,
              size = 68.dp,
            )
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(league.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (league.active) SuccessContainer else WarningContainer,
              ) {
                Text(
                  text = if (league.active) "فعال" else "در انتظار نصاب",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (league.active) SuccessGreen else WarningAmber,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
            Text("${league.nameOriginal} • ${league.countryFa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "مربیان: ${JalaliCalendar.toPersianDigits(league.realUsersCount.toString())} / ${JalaliCalendar.toPersianDigits(league.capacity.toString())} (حداقل ${JalaliCalendar.toPersianDigits(league.minActiveUsers.toString())})",
                style = MaterialTheme.typography.labelMedium,
              )
              Text(
                text = "ضریب ${JalaliCalendar.toPersianDigits(String.format("%.2f", league.qualityTier))}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        val lgRewards = LeagueRewardsCatalog.forLeague(league.code)
        Text(
          text = "قهرمانی: ${JalaliCalendar.toPersianDigits(lgRewards.championCoins.toString())} سکه + ${JalaliCalendar.toPersianDigits(lgRewards.championDiamonds.toString())} الماس • برد بازی: ${JalaliCalendar.toPersianDigits(lgRewards.winCoins.toString())} سکه",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onSelectLeague(league) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_league_${league.code}_btn"),
          ) {
            Text("مشاهده ۱۴ باشگاه", maxLines = 1)
          }
          OutlinedButton(
            onClick = { rewardsPreviewLeague = league },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("league_rewards_btn_${league.code}"),
          ) {
            Text("جوایز", maxLines = 1)
          }
          OutlinedButton(
            onClick = { onCheckActivation(league.code) },
            enabled = !feedback.isBusyFor("check_league_${league.code}"),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("check_activation_${league.code}_btn"),
          ) {
            Text("وضعیت", maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
fun ClubSelectScreen(
  league: LeagueDto,
  clubs: List<ClubDto>,
  feedback: ClubHubFeedback,
  canClaimClub: (ClubDto) -> Boolean = { true },
  onBackToLeagues: () -> Unit,
  onClaimClub: (ClubDto) -> Unit,
  onClearFeedback: () -> Unit,
) {
  BackHandler { onBackToLeagues() }
  val posterRes = leaguePosterRes(league.code)
  var showPoster by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ClubCreamCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBackToLeagues,
            modifier = Modifier.size(48.dp).testTag("back_to_leagues_btn"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت به لیگ‌ها", tint = MaterialTheme.colorScheme.primary)
          }
          LeagueLogoBadge(
            leagueCode = league.code,
            contentDescription = league.nameFa,
            size = 46.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(league.nameFa, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
              "باشگاه‌های تأییدشده فصل ۲۰۲۵–۲۰۲۶ (${JalaliCalendar.toPersianDigits(clubs.size.toString())} باشگاه)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (posterRes != null) {
            FilledTonalButton(
              onClick = { showPoster = !showPoster },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.Image, contentDescription = "پوستر باشگاه‌ها", modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (showPoster) "بستن پوستر" else "پوستر لیگ")
            }
          }
        }
        if (showPoster && posterRes != null) {
          Image(
            painter = painterResource(id = posterRes),
            contentDescription = league.nameFa,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
          )
        }
      }
    }

    item {
      YellowWarningBanner(
        text = LEAGUE_WAITLIST_NOTICE,
        testTag = "club_select_warning_banner",
      )
    }

    item {
      LeagueRewardsHighlightCard(
        rewards = LeagueRewardsCatalog.forLeague(league.code),
        compact = false,
      )
    }

    items(clubs, key = { it.id }) { club ->
      val isTaken = club.ownerUid.isNotBlank()
      val isClaimBlocked = !canClaimClub(club)
      val isUnavailable = isTaken || isClaimBlocked
      ClubCreamCard(modifier = Modifier.testTag("club_card_${club.id}")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ClubLogoBadge(
            clubId = club.id,
            clubNameFa = club.nameFa,
            shortCode = club.shortCode,
            size = 54.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(club.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  club.shortCode,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
            Text(club.nameOriginal, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          VerificationBadge(verified = club.membershipVerified)
        }

        if (!club.verificationNote.isNullOrBlank()) {
          Text(club.verificationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = when {
              isTaken -> "مربی فعلی: ${club.ownerName}"
              isClaimBlocked -> "در حال حاضر غیرقابل انتخاب"
              else -> "آماده انتخاب توسط مربی واقعی"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (isUnavailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
          )
          val isClaimingThis = feedback.isBusyFor("claim_club_${club.id}")
          Button(
            onClick = { onClaimClub(club) },
            enabled = !isUnavailable && !isClaimingThis,
            shape = RoundedCornerShape(12.dp),
            border = if (isUnavailable) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            modifier = Modifier.heightIn(min = 48.dp).testTag("claim_club_${club.id}_btn"),
          ) {
            Text(
              when {
                isUnavailable -> "اشغال‌شده"
                isClaimingThis -> "در حال ثبت..."
                else -> "انتخاب باشگاه"
              }
            )
          }
        }
      }
    }
  }
}
