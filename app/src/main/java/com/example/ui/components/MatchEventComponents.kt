package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MatchEventType
import com.example.util.JalaliCalendar

@DrawableRes
fun matchEventDrawableRes(type: MatchEventType, isAssist: Boolean = false): Int =
  when {
    isAssist -> R.drawable.ic_event_assist
    type == MatchEventType.GOAL -> R.drawable.ic_event_goal
    type == MatchEventType.PENALTY -> R.drawable.ic_event_penalty
    type == MatchEventType.OWN_GOAL -> R.drawable.ic_event_own_goal
    type == MatchEventType.INJURY -> R.drawable.ic_event_injury
    else -> R.drawable.ic_event_goal
  }

@Composable
fun MatchEventIcon(
  type: MatchEventType,
  isAssist: Boolean = false,
  size: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  val desc = if (isAssist) "پاس گل" else type.titleFa
  Image(
    painter = painterResource(id = matchEventDrawableRes(type, isAssist)),
    contentDescription = desc,
    contentScale = ContentScale.Fit,
    modifier = modifier.size(size),
  )
}

@Composable
fun InjuryStatusBadge(
  matchesRemaining: Int,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  if (matchesRemaining <= 0) return
  val clamped = matchesRemaining.coerceIn(1, 2)
  Surface(
    shape = RoundedCornerShape(if (compact) 7.dp else 9.dp),
    color = Color(0xFFFDECEC),
    border = BorderStroke(1.dp, Color(0xFFD32F2F).copy(alpha = 0.55f)),
    modifier = modifier.testTag("injury_badge_$clamped"),
  ) {
    Row(
      modifier = Modifier.padding(
        horizontal = if (compact) 5.dp else 8.dp,
        vertical = if (compact) 2.dp else 3.dp,
      ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.ic_event_injury),
        contentDescription = "مصدوم",
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(if (compact) 12.dp else 15.dp),
      )
      Text(
        text = if (compact) {
          "مصدوم (${JalaliCalendar.toPersianDigits(clamped.toString())})"
        } else {
          "مصدوم (${JalaliCalendar.toPersianDigits(clamped.toString())} بازی)"
        },
        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color(0xFFB71C1C),
        maxLines = 1,
      )
    }
  }
}
