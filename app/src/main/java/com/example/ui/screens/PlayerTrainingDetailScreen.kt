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
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun PlayerTrainingDetailScreen(
  myClub: ClubDto?,
  squad: List<PlayerDto>,
  initialPlayerId: String?,
  activeCoach: FixedCoachSpec?,
  feedback: ClubHubFeedback,
  onRunTrainingSession: (
    club: ClubDto,
    players: List<PlayerDto>,
    attributesByPlayerId: Map<String, List<PlayerAttributeKey>>,
    program: TrainingProgram,
    activeCoach: FixedCoachSpec?,
  ) -> Unit,
  onOpenTrainingClub: () -> Unit,
  onOpenCoaches: () -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  val levelSpec = CoachesCatalog.levelSpec(myClub?.trainingClubLevel ?: 1)
  val orderedSquad = remember(squad) { squad.filter { !it.retired }.sortedByDescending { it.effectiveOvrExact } }
  val firstEligible = orderedSquad.firstOrNull { it.id == initialPlayerId } ?: orderedSquad.firstOrNull()

  var inspectedPlayerId by remember(initialPlayerId, orderedSquad.size) { mutableStateOf(firstEligible?.id) }
  var selectedProgram by remember { mutableStateOf(TrainingProgram.TECHNICAL_LAB) }

  val selectedPlayerIds = remember(myClub?.id, initialPlayerId) {
    mutableStateListOf<String>().apply {
      if (firstEligible != null) add(firstEligible.id)
    }
  }
  val attributesByPlayer = remember(myClub?.id, initialPlayerId) {
    mutableStateMapOf<String, List<PlayerAttributeKey>>().apply {
      if (firstEligible != null) {
        val defaultAttr = when (firstEligible.primaryPosition) {
          "GK" -> listOf(PlayerAttributeKey.GOALKEEPING, PlayerAttributeKey.REACTIONS)
          "DF" -> listOf(PlayerAttributeKey.DEFENDING, PlayerAttributeKey.TACKLING)
          "MF" -> listOf(PlayerAttributeKey.PASSING, PlayerAttributeKey.BALL_CONTROL)
          else -> listOf(PlayerAttributeKey.SHOOTING, PlayerAttributeKey.DRIBBLING)
        }.take(levelSpec.maxAttributesPerPlayer)
        put(firstEligible.id, defaultAttr)
      }
    }
  }

  val inspectedPlayer = orderedSquad.find { it.id == inspectedPlayerId } ?: firstEligible
  val selectedPlayers = orderedSquad.filter { it.id in selectedPlayerIds }
  val attrsMapSnapshot = selectedPlayers.associate { p -> p.id to attributesByPlayer[p.id].orEmpty() }

  val quote = remember(myClub, selectedPlayers, attrsMapSnapshot, selectedProgram, activeCoach) {
    myClub?.let {
      TrainingAndValuationEngine.computeTrainingQuote(it, selectedPlayers, attrsMapSnapshot, selectedProgram, activeCoach)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("player_training_scroll"),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "تمرین بازیکن و ۱۲ ویژگی",
        subtitle = "${levelSpec.titleFa} • حداکثر ${JalaliCalendar.toPersianDigits(levelSpec.maxPlayersPerSession.toString())} بازیکن و ${JalaliCalendar.toPersianDigits(levelSpec.maxAttributesPerPlayer.toString())} ویژگی برای هر بازیکن",
        trailing = {
          OutlinedButton(onClick = onOpenTrainingClub, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("سطوح کمپ")
          }
        },
      )
    }

    item {
      ClubCreamCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "مربی فعال: ${activeCoach?.let { "${it.nameFa} (OVR ${JalaliCalendar.toPersianDigits(it.ovr.toString())} • ${it.specialty.titleFa})" } ?: "بدون مربی تخصصی (پایه)"}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text("می‌توانید مربی و برنامه تمرینی را مستقل از ویژگی‌های انتخابی تغییر دهید.", style = MaterialTheme.typography.labelSmall)
          }
          TextButton(onClick = onOpenCoaches, modifier = Modifier.testTag("goto_coaches_from_training_btn")) {
            Text("مربیان")
          }
        }
      }
    }

    item { SectionHeader("۱. انتخاب بازیکنان جلسه (${JalaliCalendar.toPersianDigits(selectedPlayers.size.toString())}/${JalaliCalendar.toPersianDigits(levelSpec.maxPlayersPerSession.toString())})") }
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(orderedSquad, key = { it.id }) { p ->
          val inSession = p.id in selectedPlayerIds
          val isInspected = p.id == inspectedPlayer?.id
          Surface(
            onClick = {
              inspectedPlayerId = p.id
              if (!inSession && selectedPlayerIds.size < levelSpec.maxPlayersPerSession) {
                selectedPlayerIds.add(p.id)
                if (attributesByPlayer[p.id].isNullOrEmpty()) {
                  val defAttr = if (p.primaryPosition == "GK") PlayerAttributeKey.GOALKEEPING else PlayerAttributeKey.PASSING
                  attributesByPlayer[p.id] = listOf(defAttr)
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            color = when {
              isInspected -> MaterialTheme.colorScheme.primaryContainer
              inSession -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(if (inSession) 1.5.dp else 1.dp, if (inSession) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.heightIn(min = 52.dp).testTag("training_pick_player_${p.id}"),
          ) {
            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
              Text("${p.nameFa.substringAfterLast(" ")} (${JalaliCalendar.toPersianDigits(p.ovr.toString())})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              if (p.injuryMatchesRemaining > 0) {
                InjuryStatusBadge(matchesRemaining = p.injuryMatchesRemaining, compact = true)
              }
              if (p.age >= 35) {
                Text("۳۵+", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
              } else if (inSession) {
                IconButton(
                  onClick = { selectedPlayerIds.remove(p.id) },
                  modifier = Modifier.size(24.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "حذف از جلسه", modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
      }
    }

    if (inspectedPlayer != null) {
      val blockReason = TrainingAndValuationEngine.trainingBlockReasonFa(inspectedPlayer)
      val chosenForInspected = attributesByPlayer[inspectedPlayer.id].orEmpty()

      item {
        ClubCreamCard(modifier = Modifier.testTag("training_inspected_player_card")) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerOvrBadge(ovr = inspectedPlayer.ovr)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayerJerseyBadge(shirtNumber = inspectedPlayer.effectiveShirtNumber, compact = true)
                Text(inspectedPlayer.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              }
              if (inspectedPlayer.injuryMatchesRemaining > 0) {
                InjuryStatusBadge(matchesRemaining = inspectedPlayer.injuryMatchesRemaining)
              }
              Text(
                "${inspectedPlayer.effectiveDetailedPosition} • پای ${inspectedPlayer.preferredFootFa} • OVR دقیق ${JalaliCalendar.toPersianDigits(String.format("%.2f", inspectedPlayer.effectiveOvrExact))} • سن ${JalaliCalendar.toPersianDigits(inspectedPlayer.age.toString())} • استعداد ${JalaliCalendar.toPersianDigits(inspectedPlayer.talentRating.toString())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (blockReason != null) {
            YellowWarningBanner(text = blockReason, testTag = "age35_training_lock_banner")
          } else {
            Text(
              "۲. انتخاب ویژگی‌های هدف برای ${inspectedPlayer.nameFa} (${JalaliCalendar.toPersianDigits(chosenForInspected.size.toString())}/${JalaliCalendar.toPersianDigits(levelSpec.maxAttributesPerPlayer.toString())}):",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          PlayerAttributeKey.entries.chunked(3).forEach { rowAttrs ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              rowAttrs.forEach { attr ->
                val active = attr in chosenForInspected
                val currentVal = attr.readFrom(inspectedPlayer)
                val delta = if (blockReason == null && active) {
                  TrainingAndValuationEngine.computeExpectedAttributeDelta(inspectedPlayer, attr, levelSpec, selectedProgram, activeCoach)
                } else 0.0
                Surface(
                  onClick = {
                    if (blockReason == null) {
                      if (inspectedPlayer.id !in selectedPlayerIds && selectedPlayerIds.size < levelSpec.maxPlayersPerSession) {
                        selectedPlayerIds.add(inspectedPlayer.id)
                      }
                      val cur = attributesByPlayer[inspectedPlayer.id].orEmpty().toMutableList()
                      if (attr in cur) {
                        cur.remove(attr)
                      } else if (cur.size < levelSpec.maxAttributesPerPlayer) {
                        cur.add(attr)
                      }
                      attributesByPlayer[inspectedPlayer.id] = cur
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                  border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                  modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("attr_chip_${attr.key}"),
                ) {
                  Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(attr.titleFa, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                      JalaliCalendar.toPersianDigits(String.format("%.2f", currentVal)) +
                        if (delta > 0.0) " (+${JalaliCalendar.toPersianDigits(String.format("%.2f", delta))})" else "",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    item { SectionHeader("۳. انتخاب برنامه تمرینی (مستقل از ویژگی‌ها)") }
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(TrainingProgram.entries, key = { it.key }) { prog ->
          val picked = selectedProgram == prog
          Surface(
            onClick = { selectedProgram = prog },
            shape = RoundedCornerShape(12.dp),
            color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (picked) 1.5.dp else 1.dp, if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            modifier = Modifier.widthIn(min = 165.dp, max = 210.dp).heightIn(min = 60.dp).testTag("program_${prog.key}"),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(prog.titleFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              Text(
                "بازده ${JalaliCalendar.toPersianDigits((prog.efficiencyMultiplier * 100).toInt().toString())}٪ • انرژی -${JalaliCalendar.toPersianDigits(prog.energyCost.toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }

    if (myClub != null && quote != null) {
      item {
        ClubCreamCard(modifier = Modifier.testTag("training_quote_preview_card")) {
          Text("۴. پیش‌نمایش هزینه و نتیجه قبل از کسر سکه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(
            "مجموع هزینه دقیق جلسه: ${JalaliCalendar.toPersianDigits(quote.totalCoinCost.toString())} FC Coin",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          quote.playerPreviews.forEach { pv ->
            Text(
              text = if (pv.eligible) "• ${pv.playerName}: OVR جدید ~ ${JalaliCalendar.toPersianDigits(String.format("%.2f", pv.expectedNewOvrExact))}"
              else "• ${pv.playerName}: ${pv.blockReasonFa}",
              style = MaterialTheme.typography.labelMedium,
              color = if (pv.eligible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
          }
          if (!quote.validationErrorFa.isNullOrBlank()) {
            Text(quote.validationErrorFa, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onRunTrainingSession(myClub, selectedPlayers, attrsMapSnapshot, selectedProgram, activeCoach) },
              enabled = quote.isValid && !feedback.isBusyFor("run_training"),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("confirm_training_session_btn"),
            ) {
              Text("تایید و تمرین (${JalaliCalendar.toPersianDigits(quote.totalCoinCost.toString())} FC Coin)")
            }
            OutlinedButton(
              onClick = onBack,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.heightIn(min = 50.dp).testTag("cancel_training_session_btn"),
            ) { Text("انصراف") }
          }
        }
      }
    }
  }
}
