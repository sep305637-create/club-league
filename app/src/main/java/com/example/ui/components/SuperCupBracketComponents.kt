package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.util.JalaliCalendar

@Composable
fun SuperCupInteractiveBracketCard(
  bracket: SuperCupBracketState,
  zoomFactor: Float,
  selectedLeagueFilter: String,
  searchQuery: String,
  onOpenClubProfile: (ClubDto) -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f
  val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
  val pulseAlpha by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
    label = "pulse_alpha",
  )

  val nodeWidth: Dp = (170f * zoomFactor).dp
  val nodeHeight: Dp = (116f * zoomFactor).dp
  val gapV: Dp = (22f * zoomFactor).dp
  val colGap: Dp = (30f * zoomFactor).dp
  val totalColumnH = nodeHeight * 2 + gapV + (18f * zoomFactor).dp
  val hScroll = rememberScrollState()

  val qfNodes = bracket.qfNodes
  val sfNodes = bracket.sfNodes
  val finalNode = bracket.finalNode

  fun isNodeHighlighted(node: SuperCupBracketNode): Boolean {
    val q = searchQuery.trim().lowercase()
    val clubs = listOfNotNull(node.homeClub, node.awayClub)
    val leagueMatch = selectedLeagueFilter == "ALL" || clubs.any { it.leagueCode == selectedLeagueFilter }
    val searchMatch = q.isEmpty() || clubs.any {
      it.nameFa.lowercase().contains(q) || it.nameOriginal.lowercase().contains(q)
    }
    return leagueMatch && searchMatch
  }

  ClubCreamCard(modifier = Modifier.testTag("supercup_interactive_bracket_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFC98A00))
        Text("نمودار حذفی سوپرکاپ (۸ تیم برتر)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
      Text("ساعت ۲۲:۰۰ ایران", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(hScroll)
          .padding(vertical = 8.dp),
      ) {
        val totalW = nodeWidth * 5 + colGap * 4
        Box(modifier = Modifier.width(totalW).height(totalColumnH)) {
          val lineColor = if (isDark) Color(0xFF78909C) else Color(0xFF90A4AE)
          val goldColor = Color(0xFFD4AF37)
          Canvas(modifier = Modifier.fillMaxSize()) {
            val wCol = nodeWidth.toPx()
            val gCol = colGap.toPx()
            val hCard = nodeHeight.toPx()
            val vGap = gapV.toPx()
            val topPad = (18f * zoomFactor).dp.toPx()

            val qf1Cy = topPad + hCard / 2f
            val qf2Cy = topPad + hCard + vGap + hCard / 2f
            val sfCy = (qf1Cy + qf2Cy) / 2f

            val xQfLeftEnd = wCol
            val xSfLeftStart = wCol + gCol
            val xSfLeftMid = xQfLeftEnd + gCol / 2f
            val xSfLeftEnd = xSfLeftStart + wCol
            val xFinStart = xSfLeftEnd + gCol
            val xFinEnd = xFinStart + wCol
            val xSfRightStart = xFinEnd + gCol
            val xSfRightEnd = xSfRightStart + wCol
            val xQfRightStart = xSfRightEnd + gCol
            val xSfRightMid = xSfRightEnd + gCol / 2f

            drawLine(lineColor, Offset(xQfLeftEnd, qf1Cy), Offset(xSfLeftMid, qf1Cy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xQfLeftEnd, qf2Cy), Offset(xSfLeftMid, qf2Cy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfLeftMid, qf1Cy), Offset(xSfLeftMid, qf2Cy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfLeftMid, sfCy), Offset(xSfLeftStart, sfCy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(goldColor, Offset(xSfLeftEnd, sfCy), Offset(xFinStart, sfCy), strokeWidth = 4f, cap = StrokeCap.Round)

            drawLine(goldColor, Offset(xFinEnd, sfCy), Offset(xSfRightStart, sfCy), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfRightEnd, sfCy), Offset(xSfRightMid, sfCy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfRightMid, qf1Cy), Offset(xSfRightMid, qf2Cy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfRightMid, qf1Cy), Offset(xQfRightStart, qf1Cy), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(xSfRightMid, qf2Cy), Offset(xQfRightStart, qf2Cy), strokeWidth = 3f, cap = StrokeCap.Round)
          }

          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(colGap),
          ) {
            Column(
              modifier = Modifier.width(nodeWidth).fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(gapV, Alignment.CenterVertically),
            ) {
              qfNodes.getOrNull(0)?.let { n ->
                BracketMatchNodeCard("یک‌چهارم ۱", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
              qfNodes.getOrNull(1)?.let { n ->
                BracketMatchNodeCard("یک‌چهارم ۲", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
            }
            Box(modifier = Modifier.width(nodeWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
              sfNodes.getOrNull(0)?.let { n ->
                BracketMatchNodeCard("نیمه‌نهایی ۱", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
            }
            Box(modifier = Modifier.width(nodeWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
              BracketMatchNodeCard("فینال سوپرکاپ", finalNode, true, isNodeHighlighted(finalNode), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
            }
            Box(modifier = Modifier.width(nodeWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
              sfNodes.getOrNull(1)?.let { n ->
                BracketMatchNodeCard("نیمه‌نهایی ۲", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
            }
            Column(
              modifier = Modifier.width(nodeWidth).fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(gapV, Alignment.CenterVertically),
            ) {
              qfNodes.getOrNull(2)?.let { n ->
                BracketMatchNodeCard("یک‌چهارم ۳", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
              qfNodes.getOrNull(3)?.let { n ->
                BracketMatchNodeCard("یک‌چهارم ۴", n, false, isNodeHighlighted(n), pulseAlpha, nodeWidth, nodeHeight, onOpenClubProfile)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BracketMatchNodeCard(
  stageLabel: String,
  node: SuperCupBracketNode,
  isFinal: Boolean,
  highlighted: Boolean,
  pulseAlpha: Float,
  width: Dp,
  height: Dp,
  onOpenClubProfile: (ClubDto) -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f
  val status = node.match?.status
  val bg = when {
    isFinal && status == "completed" -> if (isDark) Color(0xFF3E3008) else Color(0xFFFFF8E1)
    status == "completed" -> if (isDark) Color(0xFF153220) else Color(0xFFEAF7EF)
    status == "in_progress" -> if (isDark) Color(0xFF3A2D0B) else WarningContainer
    else -> MaterialTheme.colorScheme.surface
  }
  val borderCol = when {
    isFinal -> Color(0xFFD4AF37)
    status == "completed" -> SuccessGreen
    status == "in_progress" -> WarningAmber.copy(alpha = pulseAlpha)
    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = bg.copy(alpha = if (highlighted) 1f else 0.42f),
    border = BorderStroke(if (isFinal) 2.dp else 1.2.dp, borderCol.copy(alpha = if (highlighted) 1f else 0.35f)),
    modifier = Modifier.width(width).height(height).testTag("bracket_node_${node.slotCode}"),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(7.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stageLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (isFinal) Color(0xFFC98A00) else MaterialTheme.colorScheme.primary)
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = when (status) {
            "completed" -> SuccessGreen.copy(alpha = 0.16f)
            "in_progress" -> WarningAmber.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surfaceVariant
          },
        ) {
          Text(
            text = node.statusLabelFa,
            style = MaterialTheme.typography.labelSmall,
            color = when (status) {
              "completed" -> SuccessGreen
              "in_progress" -> WarningAmber
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }

      BracketTeamRow(
        club = node.homeClub,
        fallbackName = node.match?.homeClubName ?: "نامشخص",
        score = node.match?.homeScore,
        isWinner = node.winnerClubId != null && node.winnerClubId == node.homeClub?.id,
        isLoser = node.winnerClubId != null && node.homeClub?.id != null && node.winnerClubId != node.homeClub.id,
        onClickClub = onOpenClubProfile,
      )
      BracketTeamRow(
        club = node.awayClub,
        fallbackName = node.match?.awayClubName ?: "نامشخص",
        score = node.match?.awayScore,
        isWinner = node.winnerClubId != null && node.winnerClubId == node.awayClub?.id,
        isLoser = node.winnerClubId != null && node.awayClub?.id != null && node.winnerClubId != node.awayClub.id,
        onClickClub = onOpenClubProfile,
      )

      val footerText = node.penaltyLabelFa ?: node.match?.let { "${it.kickoffJalali} • ساعت ${it.kickoffIrst}" } ?: "ساعت ۲۲:۰۰"
      Text(
        text = footerText,
        style = MaterialTheme.typography.labelSmall,
        color = if (node.penaltyLabelFa != null) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (node.penaltyLabelFa != null) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun BracketTeamRow(
  club: ClubDto?,
  fallbackName: String,
  score: Int?,
  isWinner: Boolean,
  isLoser: Boolean,
  onClickClub: (ClubDto) -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f
  val rowBg = when {
    isWinner -> if (isDark) Color(0xFF1D4B2D) else Color(0xFFD8F3E0)
    isLoser -> if (isDark) Color(0xFF471C1C) else Color(0xFFFCE3E3)
    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
  }
  Surface(
    onClick = { club?.let(onClickClub) },
    enabled = club != null,
    shape = RoundedCornerShape(7.dp),
    color = rowBg,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      ClubLogoBadge(clubId = club?.id, clubNameFa = club?.nameFa ?: fallbackName, shortCode = club?.shortCode ?: "", size = 18.dp)
      Text(
        text = club?.nameFa ?: fallbackName,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = score?.let { JalaliCalendar.toPersianDigits(it.toString()) } ?: "-",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
      )
    }
  }
}
