package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.JerseyNumberEngine
import com.example.data.model.PitchSlotSpec
import com.example.data.model.PlayerDto
import com.example.data.model.TeamLineStrengths
import com.example.ui.components.ClubCreamCard
import com.example.ui.components.InjuryStatusBadge
import com.example.ui.components.PlayerJerseyBadge
import com.example.ui.components.PlayerOvrBadge
import com.example.ui.components.positionGroupMarkerColor
import com.example.util.JalaliCalendar

@Composable
internal fun TeamStrengthsSummaryCard(strengths: TeamLineStrengths, autoCaptain: PlayerDto?) {
  ClubCreamCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      MiniLineBadge("GK", strengths.gkPower, positionGroupMarkerColor("GK"))
      MiniLineBadge("DF", strengths.dfPower, positionGroupMarkerColor("DF"))
      MiniLineBadge("MF", strengths.mfPower, positionGroupMarkerColor("MF"))
      MiniLineBadge("FW", strengths.fwPower, positionGroupMarkerColor("FW"))
      MiniLineBadge("آمادگی", strengths.readinessPct, MaterialTheme.colorScheme.primary)
      MiniLineBadge("هماهنگی", strengths.chemistryPct, MaterialTheme.colorScheme.secondary)
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(
        "میانگین OVR ترکیب: ${JalaliCalendar.toPersianDigits(String.format("%.1f", strengths.teamAvgOvr))}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      if (autoCaptain != null) {
        Text(
          "کاپیتان: ${JerseyNumberEngine.formatNameWithJersey(autoCaptain)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun MiniLineBadge(label: String, value: Int, dotColor: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
      Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(JalaliCalendar.toPersianDigits(value.toString()), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
  }
}

@Composable
internal fun BenchPlayersPane(
  benchPlayers: List<PlayerDto>,
  selectedBenchId: String?,
  hasPitchSelection: Boolean,
  onTapBenchPlayer: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  ClubCreamCard(modifier = modifier.testTag("lineup_bench_panel")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("نیمکت (${JalaliCalendar.toPersianDigits(benchPlayers.size.toString())})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text("اسکرول ↕", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
      if (hasPitchSelection) "برای تعویض، بازیکن نیمکت را لمس کنید" else "برای دیدن بقیه، این لیست را بالا/پایین بکشید",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
    )
    androidx.compose.foundation.lazy.LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .height(355.dp)
        .testTag("bench_scroll_list"),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      items(benchPlayers.size, key = { idx -> benchPlayers[idx].id }) { idx ->
        val p = benchPlayers[idx]
        val picked = selectedBenchId == p.id
        val injured = p.injuryMatchesRemaining > 0
        Surface(
          onClick = { onTapBenchPlayer(p.id) },
          shape = RoundedCornerShape(10.dp),
          color = when {
            picked -> MaterialTheme.colorScheme.primaryContainer
            injured -> Color(0xFFFDECEC)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
          },
          border = BorderStroke(
            if (picked || injured) 1.5.dp else 1.dp,
            when {
              picked -> MaterialTheme.colorScheme.primary
              injured -> Color(0xFFD32F2F)
              else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            },
          ),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bench_player_${p.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(
              modifier = Modifier.size(10.dp).clip(CircleShape).background(positionGroupMarkerColor(p.primaryPosition)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
                Text(
                  p.nameFa.substringAfterLast(" "),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  color = if (injured && !picked) Color(0xFF7F1D1D) else MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                "${p.effectiveDetailedPosition} • ${JalaliCalendar.toPersianDigits(p.ovr.toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = if (injured && !picked) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
              if (injured) {
                InjuryStatusBadge(matchesRemaining = p.injuryMatchesRemaining, compact = true)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun SelectedLineupPlayerCard(
  player: PlayerDto,
  slotSpec: PitchSlotSpec?,
  isCaptain: Boolean,
  isPenaltyTaker: Boolean,
  isFreeKickTaker: Boolean,
  onTogglePenalty: () -> Unit,
  onToggleFreeKick: () -> Unit,
  onOpenEnergyDrink: () -> Unit = {},
) {
  ClubCreamCard(modifier = Modifier.testTag("lineup_selected_player_card")) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      PlayerOvrBadge(ovr = player.ovr)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PlayerJerseyBadge(shirtNumber = player.effectiveShirtNumber, compact = true)
          Text(
            "${player.nameFa}${if (isCaptain) " (کاپیتان)" else ""}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }
        if (player.injuryMatchesRemaining > 0) {
          InjuryStatusBadge(matchesRemaining = player.injuryMatchesRemaining)
        }
        Text(
          "پست: ${player.effectiveDetailedPosition}${if (slotSpec != null) " در جایگاه ${slotSpec.detailedCode}" else ""} • OVR دقیق: ${JalaliCalendar.toPersianDigits(String.format("%.2f", player.effectiveOvrExact))} • سن ${JalaliCalendar.toPersianDigits(player.age.toString())}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          "انرژی: ${JalaliCalendar.toPersianDigits(player.energy.toString())}٪ • شوت ${JalaliCalendar.toPersianDigits(player.shooting.toString())} • پاس ${JalaliCalendar.toPersianDigits(player.passing.toString())} • دفاع ${JalaliCalendar.toPersianDigits(player.defending.toString())} • استقامت ${JalaliCalendar.toPersianDigits(player.effectiveStamina.toInt().toString())}",
          style = MaterialTheme.typography.labelSmall,
          color = if (player.energy < 55) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
      }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilterChip(selected = isPenaltyTaker, onClick = onTogglePenalty, label = { Text("زننده پنالتی") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
      FilterChip(selected = isFreeKickTaker, onClick = onToggleFreeKick, label = { Text("ضربه ایستگاهی") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
    }
    FilledTonalButton(
      onClick = onOpenEnergyDrink,
      enabled = player.energy < 100,
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lineup_energy_drink_btn"),
    ) {
      Icon(Icons.Rounded.Bolt, contentDescription = "انرژی‌زا", modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(
        text = if (player.energy >= 100) "انرژی‌زا (انرژی کامل ۱۰۰٪)" else "انرژی‌زا (انرژی فعلی ${JalaliCalendar.toPersianDigits(player.energy.toString())}٪)",
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
internal fun SelectableOptionCard(
  title: String,
  subtitle: String,
  selected: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    shadowElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(tag),
  ) {
    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = "فعال", tint = MaterialTheme.colorScheme.primary)
    }
  }
}
