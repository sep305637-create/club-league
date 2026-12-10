package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar
import kotlin.math.roundToInt

@Composable
fun JerseyNumberEditorDialog(
  club: ClubDto,
  squad: List<PlayerDto>,
  feedback: ClubHubFeedback,
  onSaveShirtNumber: (clubId: String, playerId: String, desiredNumber: Int) -> Unit,
  onClearFeedback: () -> Unit,
  onDismiss: () -> Unit,
) {
  val activeSquad = remember(squad) {
    squad.filter { !it.retired && !it.freeAgent }.sortedWith(
      compareBy<PlayerDto> { it.effectiveShirtNumber ?: 999 }.thenByDescending { it.ovr },
    )
  }

  if (activeSquad.isEmpty()) {
    AlertDialog(
      onDismissRequest = onDismiss,
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("ویرایش شماره بازیکنان", fontWeight = FontWeight.Bold) },
      text = { Text("هیچ بازیکن فعالی در ترکیب این باشگاه وجود ندارد.") },
      confirmButton = {
        Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("بستن") }
      },
    )
    return
  }

  var selectedPlayerId by remember(activeSquad.size) {
    mutableStateOf(activeSquad.first().id)
  }
  val selectedPlayer = activeSquad.find { it.id == selectedPlayerId } ?: activeSquad.first()

  var sliderNumber by remember(selectedPlayer.id, selectedPlayer.effectiveShirtNumber) {
    val initial = selectedPlayer.effectiveShirtNumber
      ?: JerseyNumberEngine.findFirstFreeNumber(
        usedNumbers = activeSquad.mapNotNull { it.effectiveShirtNumber }.toSet(),
        preferredCandidates = JerseyNumberEngine.preferredNumberPoolForPosition(
          selectedPlayer.primaryPosition,
          selectedPlayer.effectiveDetailedPosition,
        ),
      )
      ?: 1
    mutableIntStateOf(initial)
  }

  val occupiedByPlayer = remember(activeSquad, selectedPlayer.id) {
    activeSquad.filter { it.id != selectedPlayer.id && it.effectiveShirtNumber != null }
      .associateBy { it.effectiveShirtNumber!! }
  }

  val updatePlan = remember(selectedPlayer, sliderNumber, activeSquad) {
    JerseyNumberEngine.computeAtomicUpdatePlan(
      targetPlayer = selectedPlayer,
      desiredNumber = sliderNumber,
      clubSquad = activeSquad,
    )
  }

  val isUnchanged = selectedPlayer.effectiveShirtNumber == sliderNumber
  val occupantAtSlider = occupiedByPlayer[sliderNumber]

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Checkroom, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
          Text("ویرایش شماره بازیکنان", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            "${club.nameFa} • شماره ۱ تا ۹۹ با جابه‌جایی خودکار بدون تکرار",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!feedback.error.isNullOrBlank()) ErrorBanner(feedback.error, onDismiss = onClearFeedback)
        if (!feedback.success.isNullOrBlank()) SuccessBanner(feedback.success, onDismiss = onClearFeedback)

        Text("۱. بازیکن مورد نظر را انتخاب کنید:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("jersey_player_picker")) {
          items(activeSquad, key = { it.id }) { player ->
            val picked = player.id == selectedPlayer.id
            Surface(
              onClick = { selectedPlayerId = player.id },
              shape = RoundedCornerShape(12.dp),
              color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              border = BorderStroke(
                width = if (picked) 1.5.dp else 1.dp,
                color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              ),
              modifier = Modifier.heightIn(min = 52.dp).testTag("jersey_pick_player_${player.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                PlayerJerseyBadge(shirtNumber = player.effectiveShirtNumber, compact = true)
                Column {
                  Text(
                    player.nameFa.substringAfterLast(" "),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(player.effectiveDetailedPosition, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }

        // Large prominent number preview card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().testTag("jersey_selected_number_display"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(selectedPlayer.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                text = "شماره فعلی: ${
                  selectedPlayer.effectiveShirtNumber?.let { JalaliCalendar.toPersianDigits(it.toString()) } ?: "نامشخص"
                } • ${selectedPlayer.effectiveDetailedPosition}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(64.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = JalaliCalendar.toPersianDigits(sliderNumber.toString()),
                  style = MaterialTheme.typography.headlineMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }

        // Live availability / auto-swap preview banner
        val swapPlan = updatePlan.getOrNull()
        val planError = updatePlan.exceptionOrNull()?.message
        val (bannerBg, bannerBorder, bannerFg, bannerMsg) = when {
          isUnchanged -> listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            "این شماره هم‌اکنون پیراهن فعلی ${selectedPlayer.nameFa} است.",
          )
          swapPlan == null -> listOf(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.onErrorContainer,
            planError ?: "شماره پیراهن انتخابی معتبر نیست.",
          )
          swapPlan.displacedPlayerName != null && swapPlan.displacedNewNumber != null -> listOf(
            WarningContainer,
            WarningAmber,
            MaterialTheme.colorScheme.onSurface,
            "شماره ${JalaliCalendar.toPersianDigits(sliderNumber.toString())} اشغال است (در اختیار ${swapPlan.displacedPlayerName}). با ذخیره، شماره او به‌طور خودکار به ${JalaliCalendar.toPersianDigits(swapPlan.displacedNewNumber.toString())} تغییر می‌کند.",
          )
          else -> listOf(
            SuccessContainer,
            SuccessGreen,
            SuccessGreen,
            "شماره ${JalaliCalendar.toPersianDigits(sliderNumber.toString())} آزاد و آماده ثبت است.",
          )
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = bannerBg as androidx.compose.ui.graphics.Color,
          border = BorderStroke(1.2.dp, bannerBorder as androidx.compose.ui.graphics.Color),
          modifier = Modifier.fillMaxWidth().testTag("jersey_number_status_banner"),
        ) {
          Text(
            text = bannerMsg as String,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = bannerFg as androidx.compose.ui.graphics.Color,
            modifier = Modifier.padding(10.dp),
          )
        }

        // Slider with touch/drag + step buttons
        Text("۲. انتخاب شماره با اسلایدر (۱ تا ۹۹):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            IconButton(
              onClick = { if (sliderNumber > JerseyNumberEngine.MIN_JERSEY_NUMBER) sliderNumber -= 1 },
              enabled = sliderNumber > JerseyNumberEngine.MIN_JERSEY_NUMBER,
              modifier = Modifier.size(48.dp).testTag("jersey_decrement_btn"),
            ) {
              Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "کاهش شماره")
            }
            Slider(
              value = sliderNumber.toFloat(),
              onValueChange = { raw ->
                sliderNumber = raw.roundToInt().coerceIn(
                  JerseyNumberEngine.MIN_JERSEY_NUMBER,
                  JerseyNumberEngine.MAX_JERSEY_NUMBER,
                )
              },
              valueRange = JerseyNumberEngine.MIN_JERSEY_NUMBER.toFloat()..JerseyNumberEngine.MAX_JERSEY_NUMBER.toFloat(),
              steps = 97,
              modifier = Modifier.weight(1f).testTag("jersey_number_slider"),
            )
            IconButton(
              onClick = { if (sliderNumber < JerseyNumberEngine.MAX_JERSEY_NUMBER) sliderNumber += 1 },
              enabled = sliderNumber < JerseyNumberEngine.MAX_JERSEY_NUMBER,
              modifier = Modifier.size(48.dp).testTag("jersey_increment_btn"),
            ) {
              Icon(Icons.Rounded.AddCircleOutline, contentDescription = "افزایش شماره")
            }
          }
        }

        // Occupied numbers in team indicator
        Text(
          "شماره‌های اشغال‌شده تیم (${JalaliCalendar.toPersianDigits(occupiedByPlayer.size.toString())} بازیکن):",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("jersey_occupied_grid")) {
          items(occupiedByPlayer.keys.sorted(), key = { it }) { num ->
            val owner = occupiedByPlayer[num] ?: return@items
            val isTarget = occupantAtSlider?.id == owner.id
            Surface(
              onClick = { sliderNumber = num },
              shape = RoundedCornerShape(8.dp),
              color = if (isTarget) WarningContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              border = BorderStroke(1.dp, if (isTarget) WarningAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              modifier = Modifier.heightIn(min = 36.dp),
            ) {
              Text(
                text = "#${JalaliCalendar.toPersianDigits(num.toString())} ${owner.nameFa.substringAfterLast(" ")}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      val resolvedPlan = updatePlan.getOrNull()
      val isSavingJersey = feedback.isBusyFor("save_jersey_${selectedPlayer.id}")
      Button(
        onClick = { onSaveShirtNumber(club.id, selectedPlayer.id, sliderNumber) },
        enabled = !isSavingJersey && !isUnchanged && resolvedPlan != null,
        modifier = Modifier.heightIn(min = 48.dp).testTag("save_jersey_number_btn"),
      ) {
        Text(
          when {
            isSavingJersey -> "در حال ثبت..."
            resolvedPlan?.displacedPlayerId != null -> "ثبت و جابه‌جایی خودکار"
            else -> "ثبت شماره پیراهن"
          },
          fontWeight = FontWeight.Bold,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp).testTag("close_jersey_dialog_btn")) {
        Text("بستن")
      }
    },
  )
}
