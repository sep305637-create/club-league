package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun LineupTacticsScreen(
  myClub: ClubDto?,
  squad: List<PlayerDto>,
  scheduledMatches: List<MatchDto>,
  fcTokenBalance: Long = 0L,
  diamondBalance: Long = 0L,
  feedback: ClubHubFeedback,
  onSaveMatchLineup: (
    match: MatchDto,
    isHome: Boolean,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ) -> Unit,
  onSaveClubDefaultLineup: (
    clubId: String,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ) -> Unit = { _, _, _, _, _, _, _, _ -> },
  onUpdatePlayerShirtNumber: (clubId: String, playerId: String, desiredNumber: Int) -> Unit = { _, _, _ -> },
  onGiveEnergyDrinkTier: (PlayerDto, Int) -> Unit = { _, _ -> },
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }
  var showJerseyEditorDialog by remember { mutableStateOf(false) }
  var energyDrinkTargetId by remember { mutableStateOf<String?>(null) }

  val availableMatches = scheduledMatches.filter {
    it.status == "scheduled" && myClub != null && (it.homeClubId == myClub.id || it.awayClubId == myClub.id)
  }
  var selectedMatchId by remember(availableMatches) { mutableStateOf(availableMatches.firstOrNull()?.id) }
  val activeMatch = availableMatches.firstOrNull { it.id == selectedMatchId } ?: availableMatches.firstOrNull()
  val isHome = activeMatch != null && myClub != null && activeMatch.homeClubId == myClub.id

  val stateKey = activeMatch?.id ?: "club_${myClub?.id.orEmpty()}"
  var subTab by remember { mutableIntStateOf(0) } // 0 ترکیب, 1 آرایش, 2 تاکتیک, 3 استراتژی

  var formation by remember(stateKey) {
    val savedCode =
      if (activeMatch != null) (if (isHome) activeMatch.homeFormation else activeMatch.awayFormation)
      else myClub?.defaultFormation
    mutableStateOf(FormationType.fromCode(savedCode))
  }
  var tactic by remember(stateKey) {
    val savedKey =
      if (activeMatch != null) (if (isHome) activeMatch.homeTactic else activeMatch.awayTactic)
      else myClub?.defaultTactic
    mutableStateOf(TacticType.fromKey(savedKey))
  }
  var strategy by remember(stateKey) {
    val savedStrat =
      if (activeMatch != null) (if (isHome) activeMatch.homeStrategy else activeMatch.awayStrategy)
      else myClub?.defaultStrategy
    mutableStateOf(TeamStrategy.fromKey(savedStrat))
  }

  val eligible = remember(squad) {
    squad.filter { !it.retired }.distinctBy { it.id }.sortedByDescending { it.ovr }
  }
  val healthyEligible = remember(eligible) {
    eligible.filter { it.injuryMatchesRemaining == 0 }
  }
  val eligibleById = remember(eligible) { eligible.associateBy { it.id } }

  val selectedXiIds = remember(stateKey, eligible.size) {
    mutableStateListOf<String>().apply {
      val savedXi =
        if (activeMatch != null) (if (isHome) activeMatch.homeLineupIds else activeMatch.awayLineupIds)
        else myClub?.defaultLineupIds
      val savedBench =
        if (activeMatch != null) (if (isHome) activeMatch.homeBenchIds else activeMatch.awayBenchIds)
        else myClub?.defaultBenchIds
      val (xi, _) = FormationLineupHelper.assignPlayersToFormationSlots(
        formation = formation,
        candidates = eligible,
        preferredLineupIds = savedXi,
        preferredBenchIds = savedBench,
        allowInjuredFromPreferred = true,
      )
      addAll(xi.map { it.id }.distinct())
    }
  }
  val benchIdsState = remember(stateKey, eligible.size) {
    mutableStateListOf<String>().apply {
      val savedXi =
        if (activeMatch != null) (if (isHome) activeMatch.homeLineupIds else activeMatch.awayLineupIds)
        else myClub?.defaultLineupIds
      val savedBench =
        if (activeMatch != null) (if (isHome) activeMatch.homeBenchIds else activeMatch.awayBenchIds)
        else myClub?.defaultBenchIds
      val (_, bench) = FormationLineupHelper.assignPlayersToFormationSlots(
        formation = formation,
        candidates = eligible,
        preferredLineupIds = savedXi,
        preferredBenchIds = savedBench,
        allowInjuredFromPreferred = true,
      )
      addAll(bench.map { it.id }.filter { it !in selectedXiIds }.distinct())
    }
  }

  var selectedPitchSlotIdx by remember(stateKey) { mutableStateOf<Int?>(null) }
  var selectedBenchPlayerId by remember(stateKey) { mutableStateOf<String?>(null) }

  val xiPlayers = selectedXiIds.mapNotNull { eligibleById[it] }
  val benchPlayers = benchIdsState.filter { it !in selectedXiIds }.mapNotNull { eligibleById[it] }
  val autoCaptain = xiPlayers.maxByOrNull { it.effectiveOvrExact }

  var penaltyTakerId by remember(stateKey, eligible.size) {
    val savedP = if (activeMatch != null) (if (isHome) activeMatch.homePenaltyTakerId else activeMatch.awayPenaltyTakerId) else myClub?.defaultPenaltyTakerId
    mutableStateOf(savedP ?: autoCaptain?.id)
  }
  var freeKickTakerId by remember(stateKey, eligible.size) {
    val savedFk = if (activeMatch != null) (if (isHome) activeMatch.homeFreeKickTakerId else activeMatch.awayFreeKickTakerId) else myClub?.defaultFreeKickTakerId
    mutableStateOf(savedFk ?: autoCaptain?.id)
  }

  fun applyAutoAlignment(targetFormation: FormationType, keepCurrentStartersPriority: Boolean) {
    val (newXi, newBench) = if (keepCurrentStartersPriority) {
      FormationLineupHelper.realignSquadForFormation(targetFormation, selectedXiIds.toList(), eligible)
    } else {
      FormationLineupHelper.assignPlayersToFormationSlots(
        formation = targetFormation,
        candidates = healthyEligible.ifEmpty { eligible },
        preferredLineupIds = null,
        preferredBenchIds = null,
        allowInjuredFromPreferred = false,
      )
    }
    selectedXiIds.clear()
    selectedXiIds.addAll(newXi.map { it.id }.distinct())
    benchIdsState.clear()
    val allBenchIds = (newBench.map { it.id } + eligible.filter { it.injuryMatchesRemaining > 0 }.map { it.id })
      .filter { it !in selectedXiIds }
      .distinct()
    benchIdsState.addAll(allBenchIds)
    selectedPitchSlotIdx = null
    selectedBenchPlayerId = null
  }

  fun performSwapPitchAndBench(slotIdx: Int, benchId: String) {
    val currentPitchId = selectedXiIds.getOrNull(slotIdx) ?: return
    val benchIdx = benchIdsState.indexOf(benchId)
    if (benchIdx < 0 || benchId in selectedXiIds) return
    selectedXiIds[slotIdx] = benchId
    benchIdsState[benchIdx] = currentPitchId
    selectedPitchSlotIdx = slotIdx
    selectedBenchPlayerId = null
  }

  fun performSwapTwoPitchSlots(slotA: Int, slotB: Int) {
    if (slotA == slotB || slotA !in selectedXiIds.indices || slotB !in selectedXiIds.indices) return
    val tmp = selectedXiIds[slotA]
    selectedXiIds[slotA] = selectedXiIds[slotB]
    selectedXiIds[slotB] = tmp
    selectedPitchSlotIdx = slotB
    selectedBenchPlayerId = null
  }

  val strengths = remember(formation, xiPlayers, tactic, strategy) {
    FormationLineupHelper.computeTeamLineStrengths(formation, xiPlayers, tactic, strategy)
  }

  val activeSelectedPlayer: PlayerDto? =
    selectedBenchPlayerId?.let { eligibleById[it] }
      ?: selectedPitchSlotIdx?.let { xiPlayers.getOrNull(it) }

  energyDrinkTargetId?.let { targetId ->
    val targetPlayer = eligibleById[targetId]
    if (targetPlayer != null) {
      EnergyDrinkDialog(
        player = targetPlayer,
        fcTokenBalance = fcTokenBalance,
        diamondBalance = diamondBalance,
        isBusy = feedback.isBusyFor("energy_tier_${targetPlayer.id}"),
        onApplyTier = { tier -> onGiveEnergyDrinkTier(targetPlayer, tier) },
        onDismiss = { energyDrinkTargetId = null },
      )
    }
  }

  if (showJerseyEditorDialog && myClub != null) {
    JerseyNumberEditorDialog(
      club = myClub,
      squad = squad,
      feedback = feedback,
      onSaveShirtNumber = onUpdatePlayerShirtNumber,
      onClearFeedback = onClearFeedback,
      onDismiss = { showJerseyEditorDialog = false },
    )
  }

  Column(modifier = Modifier.fillMaxSize()) {
    val tabs = listOf("ترکیب", "آرایش", "تاکتیک", "استراتژی")
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), shadowElevation = 2.dp) {
      TabRow(selectedTabIndex = subTab, containerColor = Color.Transparent) {
        tabs.forEachIndexed { idx, title ->
          Tab(
            selected = subTab == idx,
            onClick = { subTab = idx },
            text = { Text(title, fontWeight = FontWeight.Bold, maxLines = 1) },
            modifier = Modifier.testTag("lineup_subtab_$idx"),
          )
        }
      }
    }
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).testTag("lineup_scroll"),
      contentPadding = PaddingValues(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
    item {
      ScreenTitleHeader(
        title = "ترکیب، آرایش، تاکتیک و استراتژی",
        subtitle = "زمین در سمت راست و نیمکت در سمت چپ • بدون تکرار بازیکن",
        trailing = if (myClub != null) {
          { ClubLogoBadge(clubId = myClub.id, clubNameFa = myClub.nameFa, shortCode = myClub.shortCode, size = 40.dp) }
        } else null,
      )
    }

    if (activeMatch != null) {
      item {
        ClubCreamCard {
          Text("مسابقه پیش‌رو:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableMatches.take(4), key = { it.id }) { m ->
              FilterChip(
                selected = m.id == activeMatch.id,
                onClick = { selectedMatchId = m.id },
                label = { Text("${m.homeClubName} - ${m.awayClubName}", maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }
    }

    item { TeamStrengthsSummaryCard(strengths = strengths, autoCaptain = autoCaptain) }

    val injuredInXi = xiPlayers.filter { it.injuryMatchesRemaining > 0 }
    val injuredOnBench = benchPlayers.filter { it.injuryMatchesRemaining > 0 }
    if (injuredInXi.isNotEmpty() || injuredOnBench.isNotEmpty()) {
      item {
        val text = if (injuredInXi.isNotEmpty()) {
          val names = injuredInXi.joinToString("، ") { p ->
            "${p.nameFa} (${JalaliCalendar.toPersianDigits(p.injuryMatchesRemaining.toString())} بازی)"
          }
          "هشدار مصدومیت در ترکیب اصلی: $names مصدوم هستند! لطفاً با بازیکن سالم جایگزین کنید؛ در غیر این صورت هنگام شروع مسابقه به‌صورت خودکار جایگزین می‌شوند."
        } else {
          val names = injuredOnBench.joinToString("، ") { p ->
            "${p.nameFa} (${JalaliCalendar.toPersianDigits(p.injuryMatchesRemaining.toString())} بازی)"
          }
          "بازیکنان مصدوم در تیم شما: $names تا پایان دوران نقاهت نمی‌توانند در مسابقه بازی کنند."
        }
        YellowWarningBanner(
          text = text,
          testTag = "lineup_injury_warning_banner",
        )
      }
    }

    when (subTab) {
      0 -> {
        item {
          // Enforce strict LTR Row: Bench on LEFT, Pitch on RIGHT
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
              modifier = Modifier.fillMaxWidth().testTag("lineup_split_board"),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              // LEFT: Bench panel
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BenchPlayersPane(
                  benchPlayers = benchPlayers,
                  selectedBenchId = selectedBenchPlayerId,
                  hasPitchSelection = selectedPitchSlotIdx != null,
                  onTapBenchPlayer = { benchId ->
                    val targetPitchIdx = selectedPitchSlotIdx
                    if (targetPitchIdx != null && targetPitchIdx in selectedXiIds.indices) {
                      performSwapPitchAndBench(targetPitchIdx, benchId)
                    } else {
                      selectedBenchPlayerId = if (selectedBenchPlayerId == benchId) null else benchId
                    }
                  },
                  modifier = Modifier.weight(0.36f),
                )
              }

              // RIGHT: Football pitch
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                LineupPitchCanvas(
                  formation = formation,
                  xiPlayers = xiPlayers,
                  selectedSlotIndex = selectedPitchSlotIdx,
                  captainId = autoCaptain?.id,
                  onSelectSlot = { tappedSlotIdx ->
                    val pendingBench = selectedBenchPlayerId
                    val pendingPitch = selectedPitchSlotIdx
                    when {
                      pendingBench != null -> performSwapPitchAndBench(tappedSlotIdx, pendingBench)
                      pendingPitch != null && pendingPitch != tappedSlotIdx -> performSwapTwoPitchSlots(pendingPitch, tappedSlotIdx)
                      else -> selectedPitchSlotIdx = if (pendingPitch == tappedSlotIdx) null else tappedSlotIdx
                    }
                  },
                  modifier = Modifier.weight(0.64f),
                )
              }
            }
          }
        }

        item {
          OutlinedButton(
            onClick = { applyAutoAlignment(formation, keepCurrentStartersPriority = false) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("auto_align_lineup_btn"),
          ) {
            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "چینش خودکار")
            Spacer(Modifier.width(6.dp))
            Text("چینش خودکار بهترین ترکیب در پست‌های اصلی (${JalaliCalendar.toPersianDigits(formation.code)})", fontWeight = FontWeight.Bold)
          }
        }

        if (myClub != null && squad.any { !it.retired && !it.freeAgent }) {
          item {
            FilledTonalButton(
              onClick = { showJerseyEditorDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_jersey_editor_btn"),
            ) {
              Icon(Icons.Rounded.Checkroom, contentDescription = "ویرایش شماره بازیکنان")
              Spacer(Modifier.width(6.dp))
              Text("ویرایش شماره بازیکنان", fontWeight = FontWeight.Bold)
            }
          }
        }

        if (activeSelectedPlayer != null) {
          item {
            SelectedLineupPlayerCard(
              player = activeSelectedPlayer,
              slotSpec = selectedPitchSlotIdx?.let { formation.slots.getOrNull(it) },
              isCaptain = activeSelectedPlayer.id == autoCaptain?.id,
              isPenaltyTaker = penaltyTakerId == activeSelectedPlayer.id,
              isFreeKickTaker = freeKickTakerId == activeSelectedPlayer.id,
              onTogglePenalty = { penaltyTakerId = activeSelectedPlayer.id },
              onToggleFreeKick = { freeKickTakerId = activeSelectedPlayer.id },
              onOpenEnergyDrink = { energyDrinkTargetId = activeSelectedPlayer.id },
            )
          }
        }
      }

      1 -> {
        item { SectionHeader("انتخاب آرایش تاکتیکی (۷ آرایش استاندارد)") }
        items(FormationType.entries, key = { it.code }) { f ->
          val picked = formation == f
          SelectableOptionCard(
            title = "${JalaliCalendar.toPersianDigits(f.code)} • ${f.labelFa}",
            subtitle = "دفاع: ${JalaliCalendar.toPersianDigits(f.defenders.toString())} • هافبک: ${JalaliCalendar.toPersianDigits(f.midfielders.toString())} • حمله: ${JalaliCalendar.toPersianDigits(f.forwards.toString())}",
            selected = picked,
            tag = "formation_${f.code}",
            onClick = {
              formation = f
              applyAutoAlignment(f, keepCurrentStartersPriority = true)
            },
          )
        }
      }

      2 -> {
        item { SectionHeader("انتخاب تاکتیک بازی (۱۰ تاکتیک)") }
        items(TacticType.entries, key = { it.key }) { t ->
          SelectableOptionCard(
            title = t.titleFa,
            subtitle = t.descriptionFa,
            selected = tactic == t,
            tag = "tactic_${t.key}",
            onClick = { tactic = t },
          )
        }
      }

      else -> {
        item { SectionHeader("انتخاب استراتژی تیمی (۵ استراتژی)") }
        items(TeamStrategy.entries, key = { it.key }) { s ->
          SelectableOptionCard(
            title = s.titleFa,
            subtitle = "${s.descriptionFa} • ضریب حمله ${JalaliCalendar.toPersianDigits((s.attackFactor * 100).toInt().toString())}٪ / دفاع ${JalaliCalendar.toPersianDigits((s.defenseFactor * 100).toInt().toString())}٪",
            selected = strategy == s,
            tag = "strategy_${s.key}",
            onClick = { strategy = s },
          )
        }
      }
    }

    if (myClub != null) {
      item {
        Button(
          onClick = {
            if (activeMatch != null) {
              onSaveMatchLineup(
                activeMatch, isHome, formation.code, tactic.key, strategy.key,
                selectedXiIds.distinct().take(11), benchIdsState.filter { it !in selectedXiIds }.take(12),
                penaltyTakerId, freeKickTakerId,
              )
            } else {
              onSaveClubDefaultLineup(
                myClub.id, formation.code, tactic.key, strategy.key,
                selectedXiIds.distinct().take(11), benchIdsState.filter { it !in selectedXiIds }.take(12),
                penaltyTakerId, freeKickTakerId,
              )
            }
          },
          enabled = !feedback.isBusyFor(if (activeMatch != null) "save_match_lineup_${activeMatch.id}" else "save_lineup"),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_match_lineup_btn"),
        ) {
          Icon(Icons.Rounded.Save, contentDescription = "ذخیره ترکیب")
          Spacer(Modifier.width(8.dp))
          Text(
            if (activeMatch != null) "ثبت ترکیب و تاکتیک مسابقه" else "ذخیره ترکیب، آرایش و استراتژی باشگاه",
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
  }
}
