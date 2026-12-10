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
import com.example.ui.theme.ClubPureWhite
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun NewsScreen(
  profile: UserProfileDto,
  leagues: List<LeagueDto> = emptyList(),
  allClubs: List<ClubDto> = emptyList(),
  allPlayers: List<PlayerDto> = emptyList(),
  matches: List<MatchDto> = emptyList(),
  coachesPublic: List<CoachPublicDto> = emptyList(),
  news: List<NewsItemDto>,
  feedback: ClubHubFeedback,
  isAdmin: Boolean = false,
  onPublishAnnouncement: (titleFa: String, body: String, importance: String, onDone: () -> Unit) -> Unit = { _, _, _, done -> done() },
  onDeleteNews: (String) -> Unit = {},
  onLikeNews: (NewsItemDto) -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var tab by remember { mutableIntStateOf(0) } // 0: All, 1: Transfers, 2: Champions, 3: Matches, 4: Announcements
  var selectedLeagueFilter by remember { mutableStateOf("ALL") }
  var showCreateAnnouncement by remember { mutableStateOf(false) }

  val clubsById = remember(allClubs) { allClubs.associateBy { it.id } }
  val leaguesByCode = remember(leagues) { leagues.associateBy { it.code } }
  val coachesByUid = remember(coachesPublic) { coachesPublic.associateBy { it.uid } }

  val automatedNews = remember(news, tab, selectedLeagueFilter, clubsById) {
    news.filter { item ->
      val isSupportedType = item.newsType in listOf("transfer", "match", "champion", "announcement")
      val tabMatch = when (tab) {
        0 -> isSupportedType
        1 -> item.newsType == "transfer"
        2 -> item.newsType == "champion"
        3 -> item.newsType == "match"
        else -> item.newsType == "announcement"
      }
      val resolvedLeague = item.leagueCode ?: clubsById[item.clubId]?.leagueCode
      val leagueMatches =
        item.newsType == "announcement" || selectedLeagueFilter == "ALL" || resolvedLeague == selectedLeagueFilter
      tabMatch && leagueMatches
    }
  }

  val championSummaries = remember(allClubs, allPlayers, matches, selectedLeagueFilter) {
    LeaguesCatalog.LEAGUES
      .filter { selectedLeagueFilter == "ALL" || it.code == selectedLeagueFilter }
      .map { lg -> NewsAndAwardsEngine.computeLeagueSeasonSummary(lg, allClubs, allPlayers, matches) }
  }

  if (showCreateAnnouncement && isAdmin) {
    AdminCreateAnnouncementDialog(
      isBusy = feedback.isBusyFor("admin_publish_announcement"),
      onSubmit = { title, body, importance ->
        onPublishAnnouncement(title, body, importance) {
          showCreateAnnouncement = false
          tab = 4
        }
      },
      onDismiss = { showCreateAnnouncement = false },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "مرکز اخبار و اطلاعیه‌های کلاب لیگ",
        subtitle = "انتقال‌های رسمی، نتایج حساس لیگ‌ها، قهرمانان هر فصل و اطلاعیه‌های رسمی بازی",
      )
    }

    if (isAdmin) {
      item {
        Button(
          onClick = { showCreateAnnouncement = true },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_new_announcement_btn"),
        ) {
          Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("ثبت اطلاعیه جدید بازی")
        }
      }
    }

    item {
      ClubCreamCard {
        val tabTitles = listOf("همه اخبار مهم", "نقل‌وانتقالات", "قهرمان لیگ‌ها", "نتایج مهم", "اطلاعیه‌های بازی")
        ScrollableTabRow(
          selectedTabIndex = tab,
          edgePadding = 0.dp,
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          tabTitles.forEachIndexed { idx, lbl ->
            Tab(
              selected = tab == idx,
              onClick = { tab = idx },
              text = { Text(lbl, maxLines = 1) },
              modifier = Modifier.testTag("news_tab_$idx"),
            )
          }
        }
        if (tab != 4 && leagues.isNotEmpty()) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(
                selected = selectedLeagueFilter == "ALL",
                onClick = { selectedLeagueFilter = "ALL" },
                label = { Text("همه لیگ‌ها") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("news_league_filter_all"),
              )
            }
            items(leagues, key = { it.code }) { lg ->
              FilterChip(
                selected = selectedLeagueFilter == lg.code,
                onClick = { selectedLeagueFilter = lg.code },
                label = { Text(lg.nameFa, maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("news_league_filter_${lg.code}"),
              )
            }
          }
        }
      }
    }

    if (tab == 2) {
      items(championSummaries, key = { it.league.code }) { summary ->
        LeagueSeasonChampionCard(summary = summary, coachesByUid = coachesByUid)
      }
    }

    if (automatedNews.isEmpty() && tab != 2) {
      item {
        EmptyStateCard(
          icon = if (tab == 4) Icons.Rounded.Campaign else Icons.Rounded.Newspaper,
          title = if (tab == 4) "هنوز اطلاعیه‌ای منتشر نشده است" else "هنوز خبری ثبت نشده است",
          subtitle = if (tab == 4) {
            "اطلاعیه‌های رسمی و تغییرات قوانین بازی در این بخش منتشر می‌شوند."
          } else {
            "اخبار به‌صورت خودکار پس از انجام نقل‌وانتقالات رسمی، نتایج مهم مسابقات لیگ و پایان فصل ثبت می‌شوند."
          },
        )
      }
    }

    items(automatedNews, key = { it.id }) { item ->
      val resolvedLeagueCode = item.leagueCode ?: clubsById[item.clubId]?.leagueCode
      val leagueTitle = resolvedLeagueCode?.let { leaguesByCode[it]?.nameFa ?: it }
      if (item.newsType == "transfer") {
        TransferNewsCard(
          item = item,
          clubsById = clubsById,
          leagueTitle = leagueTitle,
          isAdmin = isAdmin,
          onLike = { onLikeNews(item) },
          onDelete = if (isAdmin) {
            { onDeleteNews(item.id) }
          } else null,
        )
      } else {
        val isAnnouncement = item.newsType == "announcement"
        val isImportantAnnouncement = isAnnouncement && item.importance == "important"
        ClubCreamCard(
          containerColor = if (isImportantAnnouncement) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
          else MaterialTheme.colorScheme.surface,
          modifier = Modifier.testTag("news_card_${item.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isImportantAnnouncement) MaterialTheme.colorScheme.errorContainer
                else if (isAnnouncement) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = when (item.newsType) {
                    "announcement" -> if (isImportantAnnouncement) "اطلاعیه فوری بازی" else "اطلاعیه بازی"
                    "champion" -> "قهرمان لیگ"
                    else -> "نتیجه مهم"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (isImportantAnnouncement) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              if (!isAnnouncement && !leagueTitle.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                  Text(
                    text = leagueTitle,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }
            if (isAdmin) {
              IconButton(
                onClick = { onDeleteNews(item.id) },
                modifier = Modifier.testTag("delete_news_${item.id}_btn"),
              ) {
                Icon(
                  Icons.Rounded.DeleteOutline,
                  contentDescription = "حذف خبر",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isAnnouncement) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
              }
            } else if (!item.clubId.isNullOrBlank()) {
              ClubLogoBadge(
                clubId = item.clubId,
                clubNameFa = item.sourceName,
                size = 36.dp,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(item.titleFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                text = "منبع: ${item.sourceName} • تاریخ: ${item.publishedJalali}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          Surface(
            color = ClubPureWhite,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(item.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { onLikeNews(item) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("like_news_${item.id}_btn"),
            ) {
              Icon(Icons.Rounded.ThumbUp, contentDescription = "پسندیدن", modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("پسند (${JalaliCalendar.toPersianDigits(item.likesCount.toString())})")
            }
          }
        }
      }
    }
  }
}
