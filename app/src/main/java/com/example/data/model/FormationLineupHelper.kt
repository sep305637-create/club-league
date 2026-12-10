package com.example.data.model

import kotlin.math.roundToInt

data class TeamLineStrengths(
  val gkPower: Int,
  val dfPower: Int,
  val mfPower: Int,
  val fwPower: Int,
  val teamAvgOvr: Double,
  val readinessPct: Int,
  val chemistryPct: Int,
)

object FormationLineupHelper {
  fun positionFitMultiplier(player: PlayerDto, slot: PitchSlotSpec): Double {
    val det = player.effectiveDetailedPosition.uppercase()
    val slotDet = slot.detailedCode.uppercase()
    if (det == slotDet) return 1.06
    if (player.primaryPosition == slot.group) {
      val lateralMismatch =
        (det in setOf("LB", "LWB", "LW", "LM") && slotDet in setOf("RB", "RWB", "RW", "RM")) ||
          (det in setOf("RB", "RWB", "RW", "RM") && slotDet in setOf("LB", "LWB", "LW", "LM"))
      return if (lateralMismatch) 0.94 else 1.00
    }
    if (slot.group == "GK" || player.primaryPosition == "GK") return 0.45
    val adjacent =
      (player.primaryPosition == "DF" && slot.group == "MF") ||
        (player.primaryPosition == "MF" && slot.group in setOf("DF", "FW")) ||
        (player.primaryPosition == "FW" && slot.group == "MF")
    return if (adjacent) 0.84 else 0.70
  }

  private fun positionSlotScore(player: PlayerDto, slot: PitchSlotSpec): Double {
    val fit = positionFitMultiplier(player, slot)
    val sameGroupBonus = if (player.primaryPosition == slot.group) 24.0 else 0.0
    return (player.effectiveOvrExact * fit) + sameGroupBonus + (player.energy * 0.04)
  }

  fun assignPlayersToFormationSlots(
    formation: FormationType,
    candidates: List<PlayerDto>,
    preferredLineupIds: List<String>? = null,
    preferredBenchIds: List<String>? = null,
    allowInjuredFromPreferred: Boolean = false,
  ): Pair<List<PlayerDto>, List<PlayerDto>> {
    val uniquePool = candidates.distinctBy { it.id }
    val activePool = if (allowInjuredFromPreferred) uniquePool else uniquePool.filter { !it.retired && it.injuryMatchesRemaining <= 0 }
    val byId = uniquePool.associateBy { it.id }
    val usedIds = HashSet<String>()
    val assigned = arrayOfNulls<PlayerDto>(formation.slots.size)

    val hasAnyGk = activePool.any { it.primaryPosition == "GK" }
    if (!preferredLineupIds.isNullOrEmpty() && preferredLineupIds.size == formation.slots.size) {
      val candidateSlots = arrayOfNulls<PlayerDto>(formation.slots.size)
      for (idx in preferredLineupIds.indices) {
        val pid = preferredLineupIds[idx]
        val p = byId[pid]
        if (p != null && pid !in usedIds) {
          if (allowInjuredFromPreferred || (!p.retired && p.injuryMatchesRemaining <= 0)) {
            candidateSlots[idx] = p
            usedIds += pid
          }
        }
      }
      val gkMissingAtZero = hasAnyGk && candidateSlots[0] != null && candidateSlots[0]?.primaryPosition != "GK"
      val severeMismatchCount = candidateSlots.indices.count { i ->
        val p = candidateSlots[i]
        p != null && p.primaryPosition != formation.slots[i].group
      }
      if (!gkMissingAtZero && severeMismatchCount < 4 && usedIds.isNotEmpty()) {
        for (i in candidateSlots.indices) assigned[i] = candidateSlots[i]
      } else {
        usedIds.clear()
      }
    }

    // Phase 1: Assign natural-group healthy players first (GK -> GK, DF -> DF, MF -> MF, FW -> FW)
    for (idx in formation.slots.indices) {
      if (assigned[idx] != null) continue
      val slot = formation.slots[idx]
      val naturalBest =
        activePool
          .filter { it.id !in usedIds && it.primaryPosition == slot.group }
          .maxByOrNull { positionSlotScore(it, slot) }
      if (naturalBest != null) {
        assigned[idx] = naturalBest
        usedIds += naturalBest.id
      }
    }

    // Phase 2: Fill any remaining slots with healthy activePool players first, fallback to uniquePool only if squad < 11
    for (idx in formation.slots.indices) {
      if (assigned[idx] != null) continue
      val slot = formation.slots[idx]
      val bestFallback =
        activePool.filter { it.id !in usedIds }.maxByOrNull { positionSlotScore(it, slot) }
          ?: uniquePool.filter { it.id !in usedIds }.maxByOrNull { positionSlotScore(it, slot) }
      if (bestFallback != null) {
        assigned[idx] = bestFallback
        usedIds += bestFallback.id
      }
    }

    val xi = assigned.filterNotNull()
    val xiSet = xi.map { it.id }.toSet()
    val remaining = uniquePool.filter { it.id !in xiSet }
    val orderedBench =
      if (!preferredBenchIds.isNullOrEmpty()) {
        val prefSet = preferredBenchIds.filter { id -> remaining.any { it.id == id } }.distinct()
        val head = prefSet.mapNotNull { byId[it] }
        val tail = remaining.filter { p -> p.id !in prefSet.toSet() }.sortedByDescending { it.ovr }
        (head + tail).distinctBy { it.id }
      } else {
        remaining.sortedWith(compareBy<PlayerDto> { positionOrder(it.primaryPosition) }.thenByDescending { it.ovr })
      }
    return xi to orderedBench
  }

  /**
   * Re-slots the squad cleanly when switching formation (4-3-3, 4-2-3-1, 4-4-2, 3-5-2, 5-3-2, 4-1-4-1, 3-4-3).
   * Current starters keep priority inside matching lines; any line needing extra players pulls best matching bench players.
   */
  fun realignSquadForFormation(
    formation: FormationType,
    currentXiIds: List<String>,
    candidates: List<PlayerDto>,
  ): Pair<List<PlayerDto>, List<PlayerDto>> {
    val xiPriority = currentXiIds.withIndex().associate { it.value to it.index }
    val prioritized = candidates.distinctBy { it.id }.sortedWith(
      compareBy<PlayerDto> { if (it.id in xiPriority) 0 else 1 }
        .thenByDescending { it.effectiveOvrExact }
    )
    return assignPlayersToFormationSlots(
      formation = formation,
      candidates = prioritized,
      preferredLineupIds = null,
      preferredBenchIds = null,
    )
  }

  private fun positionOrder(group: String): Int =
    when (group.uppercase()) {
      "GK" -> 0
      "DF" -> 1
      "MF" -> 2
      "FW" -> 3
      else -> 4
    }

  fun computeTeamLineStrengths(
    formation: FormationType,
    starters: List<PlayerDto>,
    tactic: TacticType,
    strategy: TeamStrategy,
  ): TeamLineStrengths {
    if (starters.isEmpty()) {
      return TeamLineStrengths(0, 0, 0, 0, 0.0, 0, 0)
    }
    fun lineAvg(group: String): Int {
      val matches =
        starters.mapIndexedNotNull { idx, p ->
          val slot = formation.slots.getOrNull(idx)
          if (slot?.group == group || (slot == null && p.primaryPosition == group)) {
            p.effectiveOvrExact * positionFitMultiplier(p, slot ?: formation.slots.first())
          } else {
            null
          }
        }
      return if (matches.isEmpty()) 60 else matches.average().roundToInt().coerceIn(40, 99)
    }

    val gk = lineAvg("GK")
    val df = (lineAvg("DF") * strategy.defenseFactor * tactic.defenseMult).roundToInt().coerceIn(40, 99)
    val mf = (lineAvg("MF") * tactic.midfieldControl).roundToInt().coerceIn(40, 99)
    val fw = (lineAvg("FW") * strategy.attackFactor * tactic.attackMult).roundToInt().coerceIn(40, 99)
    val avgOvr = starters.map { it.effectiveOvrExact }.average()
    val readiness = starters.map { it.energy }.average().roundToInt().coerceIn(0, 100)
    val fitCount =
      starters.mapIndexed { idx, p ->
        val slot = formation.slots.getOrNull(idx)
        if (slot != null && p.primaryPosition == slot.group) 1.0 else 0.55
      }.average()
    val chemistry = (fitCount * 88.0 + (readiness * 0.12)).roundToInt().coerceIn(45, 99)
    return TeamLineStrengths(
      gkPower = gk,
      dfPower = df,
      mfPower = mf,
      fwPower = fw,
      teamAvgOvr = (avgOvr * 10.0).roundToInt() / 10.0,
      readinessPct = readiness,
      chemistryPct = chemistry,
    )
  }
}
