package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FormationType
import com.example.data.model.PitchSlotSpec
import com.example.data.model.PlayerDto
import com.example.util.JalaliCalendar
import kotlin.math.roundToInt

fun positionGroupMarkerColor(group: String): Color =
  when (group.uppercase()) {
    "GK" -> Color(0xFF141619)
    "DF" -> Color(0xFFF4C430)
    "MF" -> Color(0xFF1E6BE6)
    "FW" -> Color(0xFFD92D20)
    else -> Color(0xFF1E6BE6)
  }

fun positionGroupContentColor(group: String): Color =
  when (group.uppercase()) {
    "DF" -> Color(0xFF1A1C1E)
    else -> Color.White
  }

@Composable
fun LineupPitchCanvas(
  formation: FormationType,
  xiPlayers: List<PlayerDto>,
  selectedSlotIndex: Int?,
  captainId: String?,
  onSelectSlot: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    shape = RoundedCornerShape(18.dp),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
    modifier = modifier.testTag("lineup_pitch_panel"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Attack direction banner
      Surface(
        color = Color(0xFF103F24),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Rounded.ArrowUpward,
            contentDescription = "جهت حمله",
            tint = Color(0xFFFFD54F),
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = "سمت حمله (${JalaliCalendar.toPersianDigits(formation.code)})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
          )
        }
      }

      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(415.dp)
            .background(Color(0xFF1B5E20)),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeCount = 8
            val stripeH = size.height / stripeCount
            for (i in 0 until stripeCount) {
              drawRect(
                color = if (i % 2 == 0) Color(0xFF1E6B34) else Color(0xFF17592B),
                topLeft = Offset(0f, i * stripeH),
                size = Size(size.width, stripeH),
              )
            }

            val lineColor = Color.White.copy(alpha = 0.58f)
            val stroke = Stroke(width = 2.5f)
            val padX = size.width * 0.045f
            val padY = size.height * 0.032f
            val fieldW = size.width - padX * 2f
            val fieldH = size.height - padY * 2f

            // Outer boundary
            drawRect(color = lineColor, topLeft = Offset(padX, padY), size = Size(fieldW, fieldH), style = stroke)
            // Halfway line & center circle
            drawLine(
              color = lineColor,
              start = Offset(padX, padY + fieldH / 2f),
              end = Offset(padX + fieldW, padY + fieldH / 2f),
              strokeWidth = 2.5f,
            )
            drawCircle(
              color = lineColor,
              radius = fieldW * 0.14f,
              center = Offset(padX + fieldW / 2f, padY + fieldH / 2f),
              style = stroke,
            )
            drawCircle(color = lineColor, radius = 4f, center = Offset(padX + fieldW / 2f, padY + fieldH / 2f))

            // Top (Attacking) Penalty & Goal Boxes
            val penW = fieldW * 0.52f
            val penH = fieldH * 0.14f
            val goalBoxW = fieldW * 0.26f
            val goalBoxH = fieldH * 0.055f
            drawRect(
              color = lineColor,
              topLeft = Offset(padX + (fieldW - penW) / 2f, padY),
              size = Size(penW, penH),
              style = stroke,
            )
            drawRect(
              color = lineColor,
              topLeft = Offset(padX + (fieldW - goalBoxW) / 2f, padY),
              size = Size(goalBoxW, goalBoxH),
              style = stroke,
            )

            // Bottom (Defending) Penalty & Goal Boxes
            drawRect(
              color = lineColor,
              topLeft = Offset(padX + (fieldW - penW) / 2f, padY + fieldH - penH),
              size = Size(penW, penH),
              style = stroke,
            )
            drawRect(
              color = lineColor,
              topLeft = Offset(padX + (fieldW - goalBoxW) / 2f, padY + fieldH - goalBoxH),
              size = Size(goalBoxW, goalBoxH),
              style = stroke,
            )

            // Upward attack guide arrow along center channel
            val arrowX = size.width / 2f
            drawLine(
              color = Color(0xFFFFD54F).copy(alpha = 0.25f),
              start = Offset(arrowX, size.height * 0.65f),
              end = Offset(arrowX, size.height * 0.34f),
              strokeWidth = 5f,
            )
            drawLine(
              color = Color(0xFFFFD54F).copy(alpha = 0.30f),
              start = Offset(arrowX, size.height * 0.34f),
              end = Offset(arrowX - 12f, size.height * 0.38f),
              strokeWidth = 4f,
            )
            drawLine(
              color = Color(0xFFFFD54F).copy(alpha = 0.30f),
              start = Offset(arrowX, size.height * 0.34f),
              end = Offset(arrowX + 12f, size.height * 0.38f),
              strokeWidth = 4f,
            )
          }

          // Raw physical pixel placement (never mirrored by RTL)
          Layout(
            content = {
              formation.slots.forEachIndexed { idx, slot ->
                val player = xiPlayers.getOrNull(idx)
                val displayShirt = player?.effectiveShirtNumber ?: (slot.slotIndex + 1)
                PitchSlotMarker(
                  slot = slot,
                  player = player,
                  shirtNumber = displayShirt,
                  isSelected = selectedSlotIndex == idx,
                  isCaptain = player != null && player.id == captainId,
                  onClick = { onSelectSlot(idx) },
                )
              }
            },
            modifier = Modifier.fillMaxSize(),
          ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val placeables = measurables.map { it.measure(childConstraints) }
            layout(w, h) {
              placeables.forEachIndexed { idx, placeable ->
                val slot = formation.slots.getOrNull(idx) ?: return@forEachIndexed
                val cx = (w * slot.xNorm.coerceIn(0.10f, 0.90f)).roundToInt()
                val cy = (h * slot.yNorm.coerceIn(0.09f, 0.91f)).roundToInt()
                val maxX = (w - placeable.width - 2).coerceAtLeast(2)
                val maxY = (h - placeable.height - 2).coerceAtLeast(2)
                val x = (cx - placeable.width / 2).coerceIn(2, maxX)
                val y = (cy - placeable.height / 2).coerceIn(2, maxY)
                placeable.place(x, y)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PitchSlotMarker(
  slot: PitchSlotSpec,
  player: PlayerDto?,
  shirtNumber: Int,
  isSelected: Boolean,
  isCaptain: Boolean,
  onClick: () -> Unit,
) {
  val markerGroup = player?.primaryPosition ?: slot.group
  val bg = positionGroupMarkerColor(markerGroup)
  val fg = positionGroupContentColor(markerGroup)
  val isInjured = player != null && player.injuryMatchesRemaining > 0
  val isOutOfPosition = player != null && player.primaryPosition != slot.group
  val ringColor = when {
    isInjured -> Color(0xFFD32F2F)
    isSelected -> Color(0xFFFFEA00)
    isOutOfPosition -> Color(0xFFFF9800)
    else -> Color.White.copy(alpha = 0.9f)
  }

  Column(
    modifier = Modifier
      .widthIn(min = 48.dp, max = 56.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .testTag("pitch_slot_${slot.slotIndex}"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(contentAlignment = Alignment.TopEnd) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .background(bg)
          .border(if (isSelected || isInjured) 2.5.dp else 1.5.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = JalaliCalendar.toPersianDigits(shirtNumber.toString()),
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = fg,
        )
      }
      if (isInjured) {
        Image(
          painter = painterResource(id = R.drawable.ic_event_injury),
          contentDescription = "مصدوم",
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(14.dp).align(Alignment.TopStart),
        )
      }
      if (isCaptain) {
        Surface(
          shape = CircleShape,
          color = Color(0xFFFFD54F),
          modifier = Modifier.size(13.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text("C", fontSize = 7.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
          }
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(5.dp),
      color = if (isSelected) Color(0xFFFFD54F) else Color.Black.copy(alpha = 0.80f),
      border = if (isSelected) BorderStroke(1.dp, Color.Black) else null,
      modifier = Modifier.padding(top = 1.dp),
    ) {
      val nameShort = player?.nameFa?.trim()?.substringAfterLast(" ")?.take(7) ?: slot.detailedCode
      val ovrText = player?.let { JalaliCalendar.toPersianDigits(it.ovr.toString()) } ?: "--"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
      ) {
        Text(
          text = nameShort,
          fontSize = 7.5.sp,
          lineHeight = 9.sp,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) Color.Black else Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${slot.detailedCode}·$ovrText",
          fontSize = 7.sp,
          lineHeight = 8.sp,
          fontWeight = FontWeight.Medium,
          color = if (isSelected) Color(0xFF1B1B1B) else Color(0xFFFFE082),
          maxLines = 1,
        )
      }
    }
  }
}
