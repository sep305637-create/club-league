package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.SuccessGreen
import com.example.util.JalaliCalendar

data class ProfileWldStats(
  val wins: Int,
  val draws: Int,
  val losses: Int,
) {
  val total: Int get() = wins + draws + losses
}

fun computeClubAllMatchesWld(
  clubId: String?,
  allMatches: List<MatchDto>,
  fallbackClub: ClubDto? = null,
  fallbackManager: CoachPublicDto? = null,
): ProfileWldStats {
  if (!clubId.isNullOrBlank()) {
    val completed = allMatches.filter {
      it.status == "completed" &&
        it.homeScore != null &&
        it.awayScore != null &&
        (it.homeClubId == clubId || it.awayClubId == clubId)
    }
    if (completed.isNotEmpty()) {
      var wins = 0
      var draws = 0
      var losses = 0
      completed.forEach { m ->
        val hs = m.homeScore ?: return@forEach
        val awayS = m.awayScore ?: return@forEach
        val isHome = m.homeClubId == clubId
        val myGoals = if (isHome) hs else awayS
        val oppGoals = if (isHome) awayS else hs
        when {
          myGoals > oppGoals -> wins++
          myGoals < oppGoals -> losses++
          else -> draws++
        }
      }
      return ProfileWldStats(wins = wins, draws = draws, losses = losses)
    }
  }
  return when {
    fallbackManager != null && (fallbackManager.careerMatches > 0 || fallbackManager.careerWins > 0) ->
      ProfileWldStats(
        wins = fallbackManager.careerWins,
        draws = fallbackManager.careerDraws,
        losses = fallbackManager.careerLosses,
      )
    fallbackClub != null ->
      ProfileWldStats(
        wins = fallbackClub.wins,
        draws = fallbackClub.draws,
        losses = fallbackClub.losses,
      )
    else -> ProfileWldStats(0, 0, 0)
  }
}

@Composable
fun ProfileWldSummaryRow(
  stats: ProfileWldStats,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().testTag("profile_wld_summary_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    WldBadgeItem(
      dotColor = Color(0xFF1E8E3E),
      label = "برد",
      count = stats.wins,
      containerTint = Color(0xFFEAF7EF),
      textColor = Color(0xFF104B24),
      modifier = Modifier.weight(1f).testTag("wld_wins_tile"),
    )
    WldBadgeItem(
      dotColor = Color(0xFFD32F2F),
      label = "باخت",
      count = stats.losses,
      containerTint = Color(0xFFFDECEC),
      textColor = Color(0xFF7A1515),
      modifier = Modifier.weight(1f).testTag("wld_losses_tile"),
    )
    WldBadgeItem(
      dotColor = Color(0xFF78828C),
      label = "مساوی",
      count = stats.draws,
      containerTint = Color(0xFFF1F3F5),
      textColor = Color(0xFF343A40),
      modifier = Modifier.weight(1f).testTag("wld_draws_tile"),
    )
  }
}

@Composable
private fun WldBadgeItem(
  dotColor: Color,
  label: String,
  count: Int,
  containerTint: Color,
  textColor: Color,
  modifier: Modifier = Modifier,
) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f
  val bg = if (isDark) dotColor.copy(alpha = 0.20f) else containerTint
  val fg = if (isDark) Color.White else textColor
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = bg,
    border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(11.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = "${JalaliCalendar.toPersianDigits(count.toString())} $label",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = fg,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun ExpandableCompletedMatchesCard(
  clubId: String,
  matches: List<MatchDto>,
  allClubs: List<ClubDto>,
  onOpenClubProfile: (ClubDto) -> Unit = {},
  maxItems: Int = 5,
  titleFa: String = "۵ بازی آخر (با احتساب دوستانه)",
) {
  val clubsById = remember(allClubs) { allClubs.associateBy { it.id } }
  val recentCompleted = remember(matches, clubId, maxItems) {
    matches
      .filter {
        it.status == "completed" &&
          it.homeScore != null &&
          it.awayScore != null &&
          (it.homeClubId == clubId || it.awayClubId == clubId)
      }
      .sortedByDescending { it.scheduledAtMs }
      .take(maxItems)
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "$titleFa • ${JalaliCalendar.toPersianDigits(recentCompleted.size.toString())} بازی",
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    if (recentCompleted.isEmpty()) {
      Text(
        text = "هنوز مسابقه‌ای برای این تیم به پایان نرسیده است.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      recentCompleted.forEach { m ->
        ProfileExpandableMatchRow(
          match = m,
          subjectClubId = clubId,
          homeClub = clubsById[m.homeClubId],
          awayClub = clubsById[m.awayClubId],
          onOpenClubProfile = onOpenClubProfile,
        )
      }
    }
  }
}

@Composable
private fun ProfileExpandableMatchRow(
  match: MatchDto,
  subjectClubId: String,
  homeClub: ClubDto?,
  awayClub: ClubDto?,
  onOpenClubProfile: (ClubDto) -> Unit,
) {
  var expanded by remember(match.id) { mutableStateOf(false) }
  val hs = match.homeScore ?: 0
  val awayS = match.awayScore ?: 0
  val isHome = match.homeClubId == subjectClubId
  val myG = if (isHome) hs else awayS
  val oppG = if (isHome) awayS else hs
  val dotColor = when {
    myG > oppG -> Color(0xFF1E8E3E)
    myG < oppG -> Color(0xFFD32F2F)
    else -> Color(0xFF78828C)
  }
  val events = remember(match.id, match.reportSummary, match.scorerNames) {
    MatchEventCodec.decodeEvents(match)
  }
  val homeEvents = remember(events) { events.filter { it.side == MatchEventSide.HOME }.sortedBy { it.minute } }
  val awayEvents = remember(events) { events.filter { it.side == MatchEventSide.AWAY }.sortedBy { it.minute } }

  Surface(
    onClick = { expanded = !expanded },
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, dotColor.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().testTag("profile_match_row_${match.id}"),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dotColor))
        val typeLabel = when {
          match.matchType == "friendly" -> "دوستانه"
          SuperCupEngine.isSuperCupMatch(match) -> "سوپرکاپ"
          else -> GameDomainLogic.roundTitleFa(match.roundNumber)
        }
        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surface) {
          Text(
            text = typeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        Text(
          text = "${match.homeClubName} ${JalaliCalendar.toPersianDigits(hs.toString())} - ${JalaliCalendar.toPersianDigits(awayS.toString())} ${match.awayClubName}",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
          contentDescription = "مشاهده اتفاقات بازی",
          modifier = Modifier.size(18.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${match.kickoffJalali} • ساعت ${match.kickoffIrst}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (match.penaltyHomeScore != null && match.penaltyAwayScore != null) {
          Text(
            text = "پنالتی: ${JalaliCalendar.toPersianDigits(match.penaltyHomeScore.toString())} - ${JalaliCalendar.toPersianDigits(match.penaltyAwayScore.toString())}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = SuccessGreen,
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("profile_match_events_${match.id}"),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HorizontalDivider()
          CompactTeamEventsBlock(
            teamName = "${match.homeClubName} (میزبان)",
            events = homeEvents,
            onClickClub = homeClub?.let { c -> { onOpenClubProfile(c) } },
          )
          CompactTeamEventsBlock(
            teamName = "${match.awayClubName} (میهمان)",
            events = awayEvents,
            onClickClub = awayClub?.let { c -> { onOpenClubProfile(c) } },
          )
        }
      }
    }
  }
}

@Composable
private fun CompactTeamEventsBlock(
  teamName: String,
  events: List<MatchEventItem>,
  onClickClub: (() -> Unit)?,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(teamName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        if (onClickClub != null) {
          TextButton(onClick = onClickClub, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
            Text("مشاهده تیم", style = MaterialTheme.typography.labelSmall)
          }
        }
      }
      if (events.isEmpty()) {
        Text(
          "بدون گل یا مصدومیت",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        events.forEach { ev ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "'${JalaliCalendar.toPersianDigits(ev.minute.toString())}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            MatchEventIcon(type = ev.type, isAssist = false, size = 15.dp)
            val txt = when (ev.type) {
              MatchEventType.GOAL -> "گل: ${ev.playerName}"
              MatchEventType.PENALTY -> "پنالتی: ${ev.playerName}"
              MatchEventType.OWN_GOAL -> "گل به خودی: ${ev.playerName}"
              MatchEventType.INJURY -> "مصدومیت: ${ev.playerName}"
            }
            Text(txt, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            if (!ev.assisterName.isNullOrBlank() && (ev.type == MatchEventType.GOAL || ev.type == MatchEventType.PENALTY)) {
              MatchEventIcon(type = ev.type, isAssist = true, size = 13.dp)
              Text(ev.assisterName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}
