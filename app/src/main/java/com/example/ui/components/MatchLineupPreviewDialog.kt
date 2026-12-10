package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClubDto
import com.example.data.model.FormationLineupHelper
import com.example.data.model.FormationType
import com.example.data.model.MatchDto
import com.example.data.model.PlayerDto
import com.example.util.JalaliCalendar

@Composable
fun MatchLineupPreviewDialog(
  match: MatchDto,
  homeClub: ClubDto?,
  awayClub: ClubDto?,
  allPlayers: List<PlayerDto>,
  onDismiss: () -> Unit,
) {
  val homePool = remember(allPlayers, match.homeClubId) {
    allPlayers.filter { it.clubId == match.homeClubId && !it.retired }
  }
  val awayPool = remember(allPlayers, match.awayClubId) {
    allPlayers.filter { it.clubId == match.awayClubId && !it.retired }
  }
  val homeFormation = remember(match.homeFormation, homeClub?.defaultFormation) {
    FormationType.fromCode(match.homeFormation?.takeIf { it.isNotBlank() } ?: homeClub?.defaultFormation ?: "4-3-3")
  }
  val awayFormation = remember(match.awayFormation, awayClub?.defaultFormation) {
    FormationType.fromCode(match.awayFormation?.takeIf { it.isNotBlank() } ?: awayClub?.defaultFormation ?: "4-3-3")
  }
  val (homeXi, homeBench) = remember(homePool, match.homeLineupIds, match.homeBenchIds, homeFormation) {
    FormationLineupHelper.assignPlayersToFormationSlots(
      formation = homeFormation,
      candidates = homePool,
      preferredLineupIds = match.homeLineupIds.orEmpty().ifEmpty { homeClub?.defaultLineupIds },
      preferredBenchIds = match.homeBenchIds.orEmpty().ifEmpty { homeClub?.defaultBenchIds },
    )
  }
  val (awayXi, awayBench) = remember(awayPool, match.awayLineupIds, match.awayBenchIds, awayFormation) {
    FormationLineupHelper.assignPlayersToFormationSlots(
      formation = awayFormation,
      candidates = awayPool,
      preferredLineupIds = match.awayLineupIds.orEmpty().ifEmpty { awayClub?.defaultLineupIds },
      preferredBenchIds = match.awayBenchIds.orEmpty().ifEmpty { awayClub?.defaultBenchIds },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Column {
        Text("ترکیب تیم‌ها (${match.homeClubName} - ${match.awayClubName})", fontWeight = FontWeight.Bold)
        Text(
          "${match.kickoffJalali} • ساعت ${match.kickoffIrst}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TeamLineupBlock(
          teamName = match.homeClubName,
          formationCode = homeFormation.code,
          xi = homeXi,
          bench = homeBench,
        )
        HorizontalDivider()
        TeamLineupBlock(
          teamName = match.awayClubName,
          formationCode = awayFormation.code,
          xi = awayXi,
          bench = awayBench,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("close_match_lineup_preview_btn"),
      ) { Text("بستن") }
    },
  )
}

@Composable
private fun TeamLineupBlock(
  teamName: String,
  formationCode: String,
  xi: List<PlayerDto>,
  bench: List<PlayerDto>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(
      "$teamName (${JalaliCalendar.toPersianDigits(formationCode)})",
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    if (xi.isEmpty()) {
      Text("بازیکنی ثبت نشده است.", style = MaterialTheme.typography.bodySmall)
    } else {
      xi.forEach { p ->
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
          Text(p.nameFa, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          if (p.injuryMatchesRemaining > 0) {
            InjuryStatusBadge(matchesRemaining = p.injuryMatchesRemaining, compact = true)
          }
          Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
              "${p.effectiveDetailedPosition} • ${JalaliCalendar.toPersianDigits(p.ovr.toString())}",
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }
      if (bench.isNotEmpty()) {
        Text("نیمکت ذخیره:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        bench.take(7).forEach { b ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PlayerJerseyBadge(shirtNumber = b.effectiveShirtNumber, compact = true)
            Text(b.nameFa, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            if (b.injuryMatchesRemaining > 0) {
              InjuryStatusBadge(matchesRemaining = b.injuryMatchesRemaining, compact = true)
            }
            Text(b.effectiveDetailedPosition, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}
