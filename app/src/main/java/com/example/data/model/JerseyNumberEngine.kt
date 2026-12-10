package com.example.data.model

import com.example.util.JalaliCalendar

data class JerseySwapPlan(
  val clubId: String,
  val targetPlayerId: String,
  val targetPlayerName: String,
  val targetOldNumber: Int?,
  val targetNewNumber: Int,
  val displacedPlayerId: String? = null,
  val displacedPlayerName: String? = null,
  val displacedNewNumber: Int? = null,
  val additionalRepairs: Map<String, Int> = emptyMap(),
)

object JerseyNumberEngine {
  const val MIN_JERSEY_NUMBER = 1
  const val MAX_JERSEY_NUMBER = 99
  const val UNASSIGNED_JERSEY_NUMBER = 0

  fun effectiveShirtNumber(player: PlayerDto): Int? =
    if (player.freeAgent || player.clubId.isBlank() || player.shirtNumber !in MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER) {
      null
    } else {
      player.shirtNumber
    }

  fun formatShortBadge(shirtNumber: Int?): String? =
    shirtNumber?.takeIf { it in MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER }?.let {
      "#${JalaliCalendar.toPersianDigits(it.toString())}"
    }

  fun formatNameWithJersey(player: PlayerDto): String {
    val num = effectiveShirtNumber(player) ?: return player.nameFa
    return "${player.nameFa} (#${JalaliCalendar.toPersianDigits(num.toString())})"
  }

  fun findFirstFreeNumber(
    usedNumbers: Set<Int>,
    preferredCandidates: List<Int> = emptyList(),
  ): Int? {
    preferredCandidates.firstOrNull { it in MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER && it !in usedNumbers }?.let { return it }
    return (MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER).firstOrNull { it !in usedNumbers }
  }

  fun preferredNumberPoolForPosition(primaryPosition: String, detailedPosition: String): List<Int> =
    when (detailedPosition.uppercase()) {
      "GK" -> listOf(1, 12, 13, 22, 23, 25, 30, 31)
      "RB", "RWB" -> listOf(2, 12, 15, 22, 24)
      "LB", "LWB" -> listOf(3, 13, 19, 25, 27)
      "CB" -> listOf(4, 5, 14, 15, 16, 24, 26)
      "CDM" -> listOf(6, 16, 18, 21, 28)
      "CM" -> listOf(8, 14, 17, 18, 20, 21)
      "CAM" -> listOf(10, 20, 21, 23, 27)
      "RW", "RM" -> listOf(7, 17, 19, 21, 29)
      "LW", "LM" -> listOf(11, 17, 19, 20, 27)
      "ST", "CF" -> listOf(9, 11, 19, 20, 29, 99)
      else -> when (primaryPosition.uppercase()) {
        "GK" -> listOf(1, 12, 13, 22, 23)
        "DF" -> listOf(2, 3, 4, 5, 14, 15, 16)
        "MF" -> listOf(6, 8, 10, 14, 16, 18, 20)
        else -> listOf(7, 9, 11, 17, 19, 21)
      }
    }

  /**
   * Computes an atomic jersey number assignment for [targetPlayer] -> [desiredNumber] within [clubSquad].
   * If [desiredNumber] is held by another clubmate, automatically reallocates that clubmate to a free
   * number in 1..99 without duplicating any number in the squad.
   */
  fun computeAtomicUpdatePlan(
    targetPlayer: PlayerDto,
    desiredNumber: Int,
    clubSquad: List<PlayerDto>,
  ): Result<JerseySwapPlan> {
    if (desiredNumber !in MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER) {
      return Result.failure(IllegalArgumentException("شماره پیراهن باید بین ۱ تا ۹۹ باشد."))
    }
    if (targetPlayer.freeAgent || targetPlayer.clubId.isBlank()) {
      return Result.failure(IllegalStateException("بازیکن آزاد شماره پیراهن ندارد."))
    }

    val clubMates = clubSquad.filter { !it.freeAgent && it.clubId == targetPlayer.clubId && !it.retired }
    val targetOld = effectiveShirtNumber(targetPlayer)
    val occupant = clubMates.firstOrNull { it.id != targetPlayer.id && it.shirtNumber == desiredNumber }
    val extraConflicting = clubMates.filter { it.id != targetPlayer.id && it.id != occupant?.id && it.shirtNumber == desiredNumber }

    // Reserve all currently active club numbers plus desiredNumber so an occupied swap picks a genuinely free number,
    // and if all 1..99 numbers are already occupied in the team, safely abort with an informative error.
    val occupiedNumbers = clubMates.mapNotNull(::effectiveShirtNumber).toMutableSet()
    occupiedNumbers.add(desiredNumber)

    var displacedNew: Int? = null
    if (occupant != null) {
      val freeNum = findFirstFreeNumber(occupiedNumbers)
        ?: return Result.failure(
          IllegalStateException("هیچ شماره آزادی بین ۱ تا ۹۹ در این باشگاه وجود ندارد و تغییر شماره انجام نشد.")
        )
      displacedNew = freeNum
      occupiedNumbers.add(freeNum)
    }

    val additionalRepairs = linkedMapOf<String, Int>()
    for (extra in extraConflicting) {
      val freeNum = findFirstFreeNumber(occupiedNumbers) ?: break
      additionalRepairs[extra.id] = freeNum
      occupiedNumbers.add(freeNum)
    }

    return Result.success(
      JerseySwapPlan(
        clubId = targetPlayer.clubId,
        targetPlayerId = targetPlayer.id,
        targetPlayerName = targetPlayer.nameFa,
        targetOldNumber = targetOld,
        targetNewNumber = desiredNumber,
        displacedPlayerId = occupant?.id,
        displacedPlayerName = occupant?.nameFa,
        displacedNewNumber = displacedNew,
        additionalRepairs = additionalRepairs,
      )
    )
  }

  /**
   * Resolves a collision-free shirt number in 1..99 when a player transfers or is signed into [destinationSquad].
   * Keeps [incomingPlayer]'s existing number only if valid (1..99), non-free-agent, and unoccupied in [destinationSquad].
   */
  fun resolveDestinationShirtNumber(
    incomingPlayer: PlayerDto,
    destinationSquad: List<PlayerDto>,
  ): Result<Int> {
    val used = destinationSquad
      .filter { it.id != incomingPlayer.id && !it.freeAgent && !it.retired }
      .mapNotNull(::effectiveShirtNumber)
      .toSet()

    val current = if (!incomingPlayer.freeAgent && incomingPlayer.shirtNumber in MIN_JERSEY_NUMBER..MAX_JERSEY_NUMBER) {
      incomingPlayer.shirtNumber
    } else null

    if (current != null && current !in used) {
      return Result.success(current)
    }

    val preferred = preferredNumberPoolForPosition(incomingPlayer.primaryPosition, incomingPlayer.effectiveDetailedPosition)
    val assigned = findFirstFreeNumber(used, preferred)
      ?: return Result.failure(IllegalStateException("در باشگاه مقصد هیچ شماره پیراهن آزادی بین ۱ تا ۹۹ باقی نمانده است."))
    return Result.success(assigned)
  }

  /**
   * Assigns unique 1..99 numbers to a club seed list and ensures 0 (unassigned) for free agents.
   */
  fun assignUniqueCatalogNumbers(records: List<PlayerSeedRecord>): List<PlayerSeedRecord> {
    val used = HashSet<Int>()
    return records.map { rec ->
      if (rec.freeAgent || rec.clubId.isBlank()) {
        rec.copy(shirtNumber = UNASSIGNED_JERSEY_NUMBER)
      } else {
        val preferred = listOf(rec.shirtNumber) + preferredNumberPoolForPosition(rec.primaryPosition, rec.detailedPosition)
        val assigned = findFirstFreeNumber(used, preferred) ?: MIN_JERSEY_NUMBER
        used.add(assigned)
        rec.copy(shirtNumber = assigned)
      }
    }
  }
}
