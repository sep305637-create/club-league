package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.util.JalaliCalendar
import kotlinx.coroutines.delay

private const val TABLE_WAITLIST_NOTICE =
  "توجه! لیگ‌ها پس از رسیدن تعداد کاربران به حدنصاب، به‌صورت خودکار آغاز خواهند شد. مسابقات در روز جمعه، ساعت ۰۰:۰۰ قرعه‌کشی شده و لیگ‌ها رسماً شروع خواهند شد.\nمسابقات لیگ از جمعه شروع و تا پنجشنبه دو هفته بعد تمام می‌شوند (جمعه ساعت ۱۴:۰۰، شنبه ساعت ۱۳:۰۰، یکشنبه ساعت ۱۲:۰۰، دوشنبه ساعت ۱۶:۰۰، سه‌شنبه ساعت ۱۷:۳۰، چهارشنبه ساعت ۲۰:۰۰ و پنجشنبه ساعت ۲۱:۰۰).\n\nاز آنجا که این نسخه، نسخه اولیه بازی است، امکانات و تعداد تیم‌های موجود محدود خواهد بود. در به‌روزرسانی‌های آینده، امکانات بیشتری اضافه شده و محدودیت‌های فعلی برطرف خواهند شد."

@Composable
fun LeagueTableScreen(
  leagues: List<LeagueDto>,
  clubs: List<ClubDto>,
  allPlayers: List<PlayerDto> = emptyList(),
  matches: List<MatchDto> = emptyList(),
  seasons: List<SeasonDto>,
  defaultLeagueCode: String?,
  onSyncLeagueSchedule: (String) -> Unit = {},
  onOpenClubProfile: (ClubDto) -> Unit = {},
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var tab by remember { mutableIntStateOf(0) }
  var selectedLeagueCode by remember(defaultLeagueCode, leagues.size) {
    mutableStateOf(defaultLeagueCode ?: leagues.firstOrNull()?.code ?: "epl")
  }
  var selectedWeekFilter by remember { mutableIntStateOf(0) } // 0 = همه هفته‌ها، 1..13 = هفته اول..سیزدهم
  var superCupStatusMsg by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(selectedLeagueCode) {
    if (selectedLeagueCode.isNotBlank()) {
      onSyncLeagueSchedule(selectedLeagueCode)
    }
  }

  val currentSeason = seasons.firstOrNull()?.seasonNumber ?: 1
  val activeLeague = leagues.find { it.code == selectedLeagueCode }
  val liveNowMs by produceState(
    initialValue = System.currentTimeMillis(),
    key1 = activeLeague?.code,
    key2 = activeLeague?.drawRevealAtMs,
  ) {
    while (true) {
      delay(1000L)
      value = System.currentTimeMillis()
    }
  }
  val drawHidden = GameDomainLogic.isMatchHiddenByDrawCountdown(activeLeague, liveNowMs)
  val leagueClubsRaw = remember(clubs, selectedLeagueCode) {
    clubs.filter { it.leagueCode == selectedLeagueCode }
  }
  val leagueMatches = remember(matches, selectedLeagueCode) {
    matches
      .filter { it.leagueCode == selectedLeagueCode && it.matchType == "league" }
      .sortedWith(compareBy<MatchDto> { it.roundNumber }.thenBy { it.scheduledAtMs })
  }
  val standings = remember(leagueClubsRaw, leagueMatches) {
    GameDomainLogic.computeLeagueStandings(leagueClubsRaw, leagueMatches)
  }
  val topScorers = remember(leagueClubsRaw, allPlayers, leagueMatches) {
    GameDomainLogic.computeTopScorers(leagueClubsRaw, allPlayers, leagueMatches)
  }
  val topAssists = remember(leagueClubsRaw, allPlayers, leagueMatches) {
    GameDomainLogic.computeTopAssists(leagueClubsRaw, allPlayers, leagueMatches)
  }
  val clubsById = remember(clubs) { clubs.associateBy { it.id } }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "جدول لیگ، برنامه بازی‌ها و آمار",
        subtitle = "رده‌بندی ۷ لیگ ۱۴ تیمه، بازی‌ها و نتایج ۱۳ هفته (شروع از جمعه و پایان تا پنجشنبه دو هفته بعد)، آقای گل‌ها، بهترین پاسورها و سوپرکاپ کلاب لیگ",
      )
    }

    item {
      YellowWarningBanner(
        text = TABLE_WAITLIST_NOTICE,
        testTag = "league_table_warning_banner",
      )
    }

    item {
      ClubCreamCard {
        val tabTitles = listOf("جدول لیگ", "بازی‌ها و نتایج", "جدول آقای گل‌ها", "جدول بهترین پاسورها", "سوپرکاپ")
        ScrollableTabRow(
          selectedTabIndex = tab,
          edgePadding = 0.dp,
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          tabTitles.forEachIndexed { idx, label ->
            Tab(
              selected = tab == idx,
              onClick = { tab = idx },
              text = { Text(label, maxLines = 1) },
              modifier = Modifier.testTag("league_subtab_$idx"),
            )
          }
        }
      }
    }

    if (tab in 0..3) {
      item {
        ClubCreamCard {
          if (activeLeague != null) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LeagueLogoBadge(
                leagueCode = activeLeague.code,
                contentDescription = activeLeague.nameFa,
                size = 42.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(activeLeague.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  "${activeLeague.nameOriginal} • ${activeLeague.countryFa} • ${if (activeLeague.active) "فعال" else "در انتظار حدنصاب ۱۱ مربی"}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          ScrollableLeagueTabs(
            leagues = leagues,
            selectedCode = selectedLeagueCode,
            onSelect = { selectedLeagueCode = it },
          )
        }
      }
    }

    when (tab) {
      0 -> {
        item {
          Card(
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
              Text("تیم (برای پروفایل لمس کنید)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f))
              Text("بازی", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.6f))
              Text("تفاضل", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.7f))
              Text("امتیاز", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.7f))
            }
          }
        }

        items(standings.indices.toList(), key = { standings[it].id }) { idx ->
          val c = standings[idx]
          Surface(
            onClick = { onOpenClubProfile(c) },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("table_club_row_${c.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1.8f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ClubLogoBadge(
                  clubId = c.id,
                  clubNameFa = c.nameFa,
                  shortCode = c.shortCode,
                  size = 30.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text("${JalaliCalendar.toPersianDigits((idx + 1).toString())}. ${c.nameFa}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                  if (c.ownerName.isNotBlank()) {
                    Text(c.ownerName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  }
                }
              }
              Text(JalaliCalendar.toPersianDigits(c.played.toString()), modifier = Modifier.weight(0.6f))
              Text(JalaliCalendar.toPersianDigits(c.goalDifference.toString()), modifier = Modifier.weight(0.7f))
              Text(
                JalaliCalendar.toPersianDigits(c.pts.toString()),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(0.7f),
              )
            }
          }
        }

        item {
          LeagueRewardsHighlightCard(
            rewards = LeagueRewardsCatalog.forLeague(selectedLeagueCode),
            compact = false,
          )
        }
      }

      1 -> {
        item {
          ClubCreamCard {
            Text("انتخاب هفته (هفته اول تا هفته سیزدهم)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              item {
                FilterChip(
                  selected = selectedWeekFilter == 0,
                  onClick = { selectedWeekFilter = 0 },
                  label = { Text("همه هفته‌ها") },
                  modifier = Modifier.heightIn(min = 48.dp).testTag("week_filter_all"),
                )
              }
              items((1..13).toList(), key = { it }) { week ->
                FilterChip(
                  selected = selectedWeekFilter == week,
                  onClick = { selectedWeekFilter = week },
                  label = { Text(GameDomainLogic.roundTitleFa(week)) },
                  modifier = Modifier.heightIn(min = 48.dp).testTag("week_filter_$week"),
                )
              }
            }
          }
        }

        if (drawHidden && activeLeague != null) {
          val remSec = ((activeLeague.drawRevealAtMs - liveNowMs) / 1000L).coerceAtLeast(0L)
          val remMin = remSec / 60L
          val remSecPart = remSec % 60L
          val timerFa = "${JalaliCalendar.toPersianDigits(remMin.toString().padStart(2, '0'))}:${JalaliCalendar.toPersianDigits(remSecPart.toString().padStart(2, '0'))}"
          item {
            Surface(
              color = WarningContainer,
              border = BorderStroke(1.5.dp, WarningAmber),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth().testTag("draw_countdown_banner"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  "مراسم قرعه‌کشی رسمی لیگ (جمعه ساعت ۰۰:۰۰)",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  "برنامه کامل ۱۳ هفته تا پایان شمارش معکوس ۵ دقیقه‌ای نمایش داده نمی‌شود. زمان باقی‌مانده تا اعلام جدول بازی‌ها: $timerFa",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }

        val shownFixtures = leagueMatches.filter {
          (selectedWeekFilter == 0 || it.roundNumber == selectedWeekFilter) &&
            (!drawHidden || it.status == "completed")
        }
        if (shownFixtures.isEmpty()) {
          val activeManagers = activeLeague?.realUsersCount ?: 0
          item {
            EmptyStateCard(
              icon = Icons.Rounded.CalendarMonth,
              title = when {
                drawHidden -> "در انتظار پایان قرعه‌کشی ۵ دقیقه‌ای"
                activeLeague?.active == true -> "برنامه مسابقات در حال همگام‌سازی است"
                else -> "لیگ هنوز به حدنصاب نرسیده است"
              },
              subtitle = when {
                drawHidden -> "پس از اتمام شمارش معکوس قرعه‌کشی، برنامه کامل هفته اول تا سیزدهم به‌صورت خودکار آشکار می‌شود."
                activeLeague?.active == true -> "قرعه‌کشی ۱۳ هفته به‌صورت خودکار در سرور در حال آماده‌سازی است."
                else -> "این لیگ هم‌اکنون ${JalaliCalendar.toPersianDigits(activeManagers.toString())} از ۱۱ مربی واقعی دارد. پس از رسیدن به حدنصاب و قرعه‌کشی جمعه ساعت ۰۰:۰۰، تمام بازی‌های هفته اول تا سیزدهم اینجا نمایش داده می‌شوند."
              },
            )
          }
        } else {
          items(shownFixtures, key = { it.id }) { m ->
            val hClub = clubsById[m.homeClubId]
            val aClub = clubsById[m.awayClubId]
            ClubCreamCard(modifier = Modifier.testTag("fixture_row_${m.id}")) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  color = WarningContainer,
                  border = BorderStroke(1.2.dp, WarningAmber),
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = GameDomainLogic.roundTitleFa(m.roundNumber),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                  )
                }
                Text("${m.kickoffJalali} • ساعت ${m.kickoffIrst}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  onClick = { hClub?.let(onOpenClubProfile) },
                  enabled = hClub != null,
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                  modifier = Modifier.weight(1f),
                ) {
                  Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClubLogoBadge(clubId = m.homeClubId, clubNameFa = m.homeClubName, shortCode = hClub?.shortCode ?: "", size = 28.dp)
                    Text(m.homeClubName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                  }
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (m.status == "completed") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                ) {
                  Text(
                    text = if (m.status == "completed")
                      "${JalaliCalendar.toPersianDigits((m.homeScore ?: 0).toString())} - ${JalaliCalendar.toPersianDigits((m.awayScore ?: 0).toString())}"
                    else "VS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (m.status == "completed") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                Surface(
                  onClick = { aClub?.let(onOpenClubProfile) },
                  enabled = aClub != null,
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                  modifier = Modifier.weight(1f),
                ) {
                  Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClubLogoBadge(clubId = m.awayClubId, clubNameFa = m.awayClubName, shortCode = aClub?.shortCode ?: "", size = 28.dp)
                    Text(m.awayClubName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }

      2 -> {
        item { SectionHeader("جدول آقای گل‌های ${activeLeague?.nameFa ?: "لیگ"}") }
        if (topScorers.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.EmojiEvents,
              title = "هنوز گلی در این لیگ ثبت نشده است",
              subtitle = "پس از پایان و ثبت نتایج مسابقات لیگ، آمار گلزنان برتر به‌صورت خودکار اینجا رتبه‌بندی می‌شود.",
            )
          }
        } else {
          items(topScorers.indices.toList(), key = { topScorers[it].player.id }) { idx ->
            val entry = topScorers[idx]
            val pClub = clubsById[entry.player.clubId]
            ClubCreamCard {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${JalaliCalendar.toPersianDigits((idx + 1).toString())}.", fontWeight = FontWeight.Bold)
                ClubLogoBadge(clubId = entry.player.clubId, clubNameFa = entry.clubNameFa, shortCode = pClub?.shortCode ?: "", size = 30.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerJerseyBadge(shirtNumber = entry.player.effectiveShirtNumber, compact = true)
                    Text(entry.player.nameFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  }
                  Text("${entry.clubNameFa} • ${entry.player.positionTitleFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                  Text(
                    text = "${JalaliCalendar.toPersianDigits(entry.count.toString())} گل",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }
        }
      }

      3 -> {
        item { SectionHeader("جدول بهترین پاسورهای ${activeLeague?.nameFa ?: "لیگ"}") }
        if (topAssists.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Assistant,
              title = "هنوز پاس گلی در این لیگ ثبت نشده است",
              subtitle = "پس از پایان مسابقات لیگ، برترین پاسورها به‌صورت خودکار در این جدول نمایش داده می‌شوند.",
            )
          }
        } else {
          items(topAssists.indices.toList(), key = { topAssists[it].player.id }) { idx ->
            val entry = topAssists[idx]
            val pClub = clubsById[entry.player.clubId]
            ClubCreamCard {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${JalaliCalendar.toPersianDigits((idx + 1).toString())}.", fontWeight = FontWeight.Bold)
                ClubLogoBadge(clubId = entry.player.clubId, clubNameFa = entry.clubNameFa, shortCode = pClub?.shortCode ?: "", size = 30.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerJerseyBadge(shirtNumber = entry.player.effectiveShirtNumber, compact = true)
                    Text(entry.player.nameFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  }
                  Text("${entry.clubNameFa} • ${entry.player.positionTitleFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                  Text(
                    text = "${JalaliCalendar.toPersianDigits(entry.count.toString())} پاس گل",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }
        }
      }

      else -> {
        if (!superCupStatusMsg.isNullOrBlank()) {
          item {
            YellowWarningBanner(
              text = superCupStatusMsg!!,
              testTag = "supercup_status_banner",
            )
          }
        }
        item {
          SuperCupBracketScreen(
            leagues = leagues,
            clubs = clubs,
            allPlayers = allPlayers,
            matches = matches,
            seasonNumber = currentSeason,
            onOpenClubProfile = onOpenClubProfile,
            onStatusMessage = { superCupStatusMsg = it },
          )
        }
      }
    }
  }
}

@Composable
private fun ScrollableLeagueTabs(
  leagues: List<LeagueDto>,
  selectedCode: String,
  onSelect: (String) -> Unit,
) {
  val selectedIndex = leagues.indexOfFirst { it.code == selectedCode }.coerceAtLeast(0)
  if (leagues.isEmpty()) return
  ScrollableTabRow(
    selectedTabIndex = selectedIndex,
    edgePadding = 0.dp,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    leagues.forEach { lg ->
      Tab(
        selected = lg.code == selectedCode,
        onClick = { onSelect(lg.code) },
        text = { Text(lg.nameFa, maxLines = 1) },
      )
    }
  }
}
