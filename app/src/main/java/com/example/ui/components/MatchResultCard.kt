package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.util.JalaliCalendar

private data class MatchResultCardPalette(
  val container: Color,
  val border: Color,
  val titleInk: Color,
  val subInk: Color,
  val scoreBg: Color,
  val scoreInk: Color,
  val resultLabel: String?,
)

@Composable
fun MatchResultCard(
  match: MatchDto,
  myClubId: String?,
  homeClub: ClubDto?,
  awayClub: ClubDto?,
  onOpenClubProfile: (ClubDto) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember(match.id) { mutableStateOf(false) }

  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f
  val homeScore = match.homeScore ?: 0
  val awayScore = match.awayScore ?: 0

  val palette = remember(match.id, homeScore, awayScore, myClubId, isDark) {
    val isUserHome = !myClubId.isNullOrBlank() && match.homeClubId == myClubId
    val isUserAway = !myClubId.isNullOrBlank() && match.awayClubId == myClubId
    val isDraw = homeScore == awayScore
    val userWon = (isUserHome && homeScore > awayScore) || (isUserAway && awayScore > homeScore)
    val userLost = (isUserHome && homeScore < awayScore) || (isUserAway && awayScore < homeScore)

    when {
      userWon ->
        if (isDark) {
          MatchResultCardPalette(
            container = Color(0xFF163522),
            border = Color(0xFF2E9E5B),
            titleInk = Color(0xFFE9F7EE),
            subInk = Color(0xFFA7D7B8),
            scoreBg = Color(0xFF1F7A43),
            scoreInk = Color.White,
            resultLabel = "برد",
          )
        } else {
          MatchResultCardPalette(
            container = Color(0xFFEAF7EF),
            border = Color(0xFF248F52),
            titleInk = Color(0xFF102A1C),
            subInk = Color(0xFF27543A),
            scoreBg = Color(0xFF1E8248),
            scoreInk = Color.White,
            resultLabel = "برد",
          )
        }

      userLost ->
        if (isDark) {
          MatchResultCardPalette(
            container = Color(0xFF3C1717),
            border = Color(0xFFD94A4A),
            titleInk = Color(0xFFFDECEC),
            subInk = Color(0xFFE7B2B2),
            scoreBg = Color(0xFFB71C1C),
            scoreInk = Color.White,
            resultLabel = "باخت",
          )
        } else {
          MatchResultCardPalette(
            container = Color(0xFFFDECEC),
            border = Color(0xFFD32F2F),
            titleInk = Color(0xFF3B1111),
            subInk = Color(0xFF6B2626),
            scoreBg = Color(0xFFC62828),
            scoreInk = Color.White,
            resultLabel = "باخت",
          )
        }

      isDraw && (isUserHome || isUserAway) ->
        if (isDark) {
          MatchResultCardPalette(
            container = Color(0xFF262A2E),
            border = Color(0xFF6D7680),
            titleInk = Color(0xFFEDF0F2),
            subInk = Color(0xFFB5BDC4),
            scoreBg = Color(0xFF474E56),
            scoreInk = Color.White,
            resultLabel = "مساوی",
          )
        } else {
          MatchResultCardPalette(
            container = Color(0xFFF3F4F6),
            border = Color(0xFF9EA6B0),
            titleInk = Color(0xFF1D2227),
            subInk = Color(0xFF4B525A),
            scoreBg = Color(0xFF4B525A),
            scoreInk = Color.White,
            resultLabel = "مساوی",
          )
        }

      else ->
        if (isDark) {
          MatchResultCardPalette(
            container = Color(0xFF23262A),
            border = Color(0xFF565E66),
            titleInk = Color(0xFFECEFF1),
            subInk = Color(0xFFB0B8C0),
            scoreBg = Color(0xFF3F4852),
            scoreInk = Color.White,
            resultLabel = null,
          )
        } else {
          MatchResultCardPalette(
            container = Color(0xFFF7F7F5),
            border = Color(0xFFB8BEC4),
            titleInk = Color(0xFF1B1F23),
            subInk = Color(0xFF525860),
            scoreBg = Color(0xFF3A4149),
            scoreInk = Color.White,
            resultLabel = null,
          )
        }
    }
  }

  val allEvents = remember(match.id, match.reportSummary, match.scorerNames) {
    MatchEventCodec.decodeEvents(match)
  }
  val homeEvents = remember(allEvents) {
    allEvents.filter { it.side == MatchEventSide.HOME }.sortedBy { it.minute }
  }
  val awayEvents = remember(allEvents) {
    allEvents.filter { it.side == MatchEventSide.AWAY }.sortedBy { it.minute }
  }

  val neutralArrowBg = if (isDark) Color(0xFF35393E) else Color(0xFFE6E8EB)
  val neutralArrowBorder = if (isDark) Color(0xFF626A73) else Color(0xFFBDC3CB)
  val neutralArrowTint = if (isDark) Color(0xFFE2E6EA) else Color(0xFF343A40)

  ElevatedCard(
    modifier = modifier.fillMaxWidth().testTag("match_card_${match.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.elevatedCardColors(
      containerColor = palette.container,
      contentColor = palette.titleInk,
    ),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
  ) {
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(18.dp),
      border = BorderStroke(1.35.dp, palette.border),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
              color = palette.scoreBg.copy(alpha = 0.14f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = when {
                  match.matchType == "friendly" -> "دوستانه"
                  SuperCupEngine.isSuperCupMatch(match) -> "سوپرکاپ"
                  match.matchType == "knockout" -> "جام حذفی"
                  else -> "لیگ • ${GameDomainLogic.roundTitleFa(match.roundNumber)}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.titleInk,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
            if (palette.resultLabel != null) {
              Surface(
                color = palette.scoreBg,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = palette.resultLabel,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = palette.scoreInk,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
              }
            }
          }
          Text(
            text = "${match.kickoffJalali} • ساعت ${match.kickoffIrst}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.subInk,
          )
        }

        // Teams + Score + small neutral expand chevron directly below score
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            onClick = { homeClub?.let(onOpenClubProfile) },
            enabled = homeClub != null,
            shape = RoundedCornerShape(10.dp),
            color = palette.scoreBg.copy(alpha = 0.08f),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ClubLogoBadge(
                clubId = match.homeClubId,
                clubNameFa = match.homeClubName,
                shortCode = homeClub?.shortCode ?: "",
                size = 32.dp,
              )
              Text(
                text = match.homeClubName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.titleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              color = palette.scoreBg,
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = "${JalaliCalendar.toPersianDigits(homeScore.toString())} - ${JalaliCalendar.toPersianDigits(awayScore.toString())}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.scoreInk,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              )
            }
            if (match.penaltyHomeScore != null && match.penaltyAwayScore != null) {
              Surface(
                color = palette.scoreBg.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = "پنالتی ${JalaliCalendar.toPersianDigits(match.penaltyHomeScore.toString())} - ${JalaliCalendar.toPersianDigits(match.penaltyAwayScore.toString())}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = palette.titleInk,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }

            // Small neutral expand/collapse chevron centered right under score
            Surface(
              onClick = { expanded = !expanded },
              shape = RoundedCornerShape(999.dp),
              color = neutralArrowBg,
              border = BorderStroke(1.dp, neutralArrowBorder),
              modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 28.dp)
                .testTag("match_expand_btn_${match.id}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
              ) {
                Icon(
                  imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                  contentDescription = if (expanded) "بستن جزئیات مسابقه" else "نمایش جزئیات مسابقه",
                  tint = neutralArrowTint,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          Surface(
            onClick = { awayClub?.let(onOpenClubProfile) },
            enabled = awayClub != null,
            shape = RoundedCornerShape(10.dp),
            color = palette.scoreBg.copy(alpha = 0.08f),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ClubLogoBadge(
                clubId = match.awayClubId,
                clubNameFa = match.awayClubName,
                shortCode = awayClub?.shortCode ?: "",
                size = 32.dp,
              )
              Text(
                text = match.awayClubName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.titleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        AnimatedVisibility(visible = expanded) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp)
              .testTag("match_events_panel_${match.id}"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HorizontalDivider(color = palette.border.copy(alpha = 0.4f))
            TeamEventsSection(
              teamName = "${match.homeClubName} (میزبان)",
              events = homeEvents,
              isDark = isDark,
              titleInk = palette.titleInk,
              subInk = palette.subInk,
              testTag = "match_home_events_${match.id}",
            )
            TeamEventsSection(
              teamName = "${match.awayClubName} (میهمان)",
              events = awayEvents,
              isDark = isDark,
              titleInk = palette.titleInk,
              subInk = palette.subInk,
              testTag = "match_away_events_${match.id}",
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TeamEventsSection(
  teamName: String,
  events: List<MatchEventItem>,
  isDark: Boolean,
  titleInk: Color,
  subInk: Color,
  testTag: String,
) {
  val sectionBg = if (isDark) Color(0xFF1B1E22).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.75f)
  val borderCol = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = sectionBg,
    border = BorderStroke(1.dp, borderCol),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = teamName,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = titleInk,
      )
      if (events.isEmpty()) {
        Text(
          text = "بدون گل یا مصدومیت ثبت‌شده",
          style = MaterialTheme.typography.labelSmall,
          color = subInk,
        )
      } else {
        events.forEach { ev ->
          MatchEventTimelineRow(
            event = ev,
            titleInk = titleInk,
            subInk = subInk,
          )
        }
      }
    }
  }
}

@Composable
private fun MatchEventTimelineRow(
  event: MatchEventItem,
  titleInk: Color,
  subInk: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = titleInk.copy(alpha = 0.10f),
      ) {
        Text(
          text = "'${JalaliCalendar.toPersianDigits(event.minute.toString())}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.ExtraBold,
          color = titleInk,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }

      MatchEventIcon(type = event.type, isAssist = false, size = 18.dp)

      val headline = when (event.type) {
        MatchEventType.GOAL -> "گل: ${event.playerName}"
        MatchEventType.PENALTY -> "گل پنالتی: ${event.playerName}"
        MatchEventType.OWN_GOAL -> "گل به خودی: ${event.playerName}"
        MatchEventType.INJURY -> {
          val games = event.injuryMatches.coerceIn(1, 2)
          "مصدومیت: ${event.playerName} (${JalaliCalendar.toPersianDigits(games.toString())} بازی)"
        }
      }
      Text(
        text = headline,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (event.type == MatchEventType.INJURY) Color(0xFFC62828) else titleInk,
        modifier = Modifier.weight(1f),
      )
    }

    if (!event.assisterName.isNullOrBlank() &&
      (event.type == MatchEventType.GOAL || event.type == MatchEventType.PENALTY)
    ) {
      Row(
        modifier = Modifier.padding(start = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        MatchEventIcon(type = event.type, isAssist = true, size = 15.dp)
        Text(
          text = "پاس گل: ${event.assisterName}",
          style = MaterialTheme.typography.labelSmall,
          color = subInk,
        )
      }
    }
  }
}
