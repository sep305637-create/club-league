package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun PlayersScreen(
  squad: List<PlayerDto>,
  economy: EconomyConfigDto,
  leagueQualityTier: Double = 0.90,
  feedback: ClubHubFeedback,
  onOpenPlayerTraining: (PlayerDto) -> Unit,
  onGiveEnergyDrink: (PlayerDto, Long) -> Unit,
  onRenewContract: (PlayerDto, Int, Long) -> Unit,
  onReleaseFree: (PlayerDto) -> Unit,
  onListPlayerForTransfer: (player: PlayerDto, onTransferList: Boolean, listedPrice: Long?, currencyType: String, diamondPrice: Int?) -> Unit = { _, _, _, _, _ -> },
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var contractTarget by remember { mutableStateOf<PlayerDto?>(null) }
  var selectedYears by remember { mutableIntStateOf(2) }
  var releaseTarget by remember { mutableStateOf<PlayerDto?>(null) }
  var sellTarget by remember { mutableStateOf<PlayerDto?>(null) }

  if (sellTarget != null) {
    val p = sellTarget!!
    val valuation = remember(p.id, leagueQualityTier) {
      GameDomainLogic.computePlayerValuation(p, leagueQualityTier)
    }
    val coinRange = remember(p.id, leagueQualityTier) {
      TrainingAndValuationEngine.computeSellCoinRange(p, leagueQualityTier)
    }
    val diamondRange = remember(p.id, leagueQualityTier) {
      TrainingAndValuationEngine.computeSellDiamondRange(p, leagueQualityTier)
    }
    val canDiamond = diamondRange.first > 0 && diamondRange.last > diamondRange.first
    var sellCurrency by remember(p.id) {
      mutableStateOf(if (p.listedCurrencyType == "diamond" && canDiamond) "diamond" else "coin")
    }
    var coinSliderVal by remember(p.id) {
      val initial = (p.listedPrice ?: valuation.baseValue).coerceIn(coinRange.start, coinRange.endInclusive)
      mutableLongStateOf(initial)
    }
    var diamondSliderVal by remember(p.id) {
      val initial = if (canDiamond) {
        val listedDia = p.listedDiamondPrice ?: 0
        val baseD = if (listedDia > 0) listedDia else p.diamondPrice
        baseD.coerceIn(diamondRange.first, diamondRange.last)
      } else 0
      mutableIntStateOf(initial)
    }

    AlertDialog(
      onDismissRequest = { sellTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      icon = { Icon(Icons.Rounded.Sell, contentDescription = "فروش بازیکن", tint = MaterialTheme.colorScheme.primary) },
      title = { Text("فروش بازیکن • ${p.nameFa}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "ارزش واقعی بازیکن: OVR ${JalaliCalendar.toPersianDigits(String.format("%.2f", p.effectiveOvrExact))} • شهرت ${JalaliCalendar.toPersianDigits(valuation.popularityScore.toString())}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                "بازه مجاز قیمت سکه: ${JalaliCalendar.toPersianDigits(coinRange.start.toString())} تا ${JalaliCalendar.toPersianDigits(coinRange.endInclusive.toString())} FC Coin",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (canDiamond) {
                Text(
                  "بازه مجاز الماس: ${JalaliCalendar.toPersianDigits(diamondRange.first.toString())} تا ${JalaliCalendar.toPersianDigits(diamondRange.last.toString())} الماس",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF006064),
                )
              }
            }
          }

          if (canDiamond) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = sellCurrency == "coin",
                onClick = { sellCurrency = "coin" },
                label = { Text("فروش با FC Coin") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sell_currency_coin_chip"),
              )
              FilterChip(
                selected = sellCurrency == "diamond",
                onClick = { sellCurrency = "diamond" },
                label = { Text("فروش با الماس") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sell_currency_diamond_chip"),
              )
            }
          }

          if (sellCurrency == "diamond" && canDiamond) {
            Text(
              "قیمت انتخابی: ${JalaliCalendar.toPersianDigits(diamondSliderVal.toString())} الماس",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF00838F),
            )
            Slider(
              value = diamondSliderVal.toFloat(),
              onValueChange = { diamondSliderVal = it.toInt().coerceIn(diamondRange.first, diamondRange.last) },
              valueRange = diamondRange.first.toFloat()..diamondRange.last.toFloat(),
              modifier = Modifier.fillMaxWidth().testTag("sell_price_slider"),
            )
          } else {
            val step = 50L
            Text(
              "قیمت انتخابی: ${JalaliCalendar.toPersianDigits(coinSliderVal.toString())} FC Coin",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Slider(
              value = coinSliderVal.toFloat(),
              onValueChange = { raw ->
                val snapped = ((raw.toLong() / step) * step).coerceIn(coinRange.start, coinRange.endInclusive)
                coinSliderVal = snapped.coerceAtLeast(500L)
              },
              valueRange = coinRange.start.toFloat()..coinRange.endInclusive.toFloat(),
              modifier = Modifier.fillMaxWidth().testTag("sell_price_slider"),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (sellCurrency == "diamond" && canDiamond) {
              onListPlayerForTransfer(p, true, coinSliderVal, "diamond", diamondSliderVal)
            } else {
              onListPlayerForTransfer(p, true, coinSliderVal, "coin", null)
            }
            sellTarget = null
          },
          enabled = !feedback.isBusyFor("sell_${p.id}"),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_sell_player_btn"),
        ) { Text(if (p.onTransferList) "به‌روزرسانی قیمت" else "قرار دادن در لیست فروش") }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (p.onTransferList) {
            OutlinedButton(
              onClick = {
                onListPlayerForTransfer(p, false, null, "coin", null)
                sellTarget = null
              },
              enabled = !feedback.isBusyFor("sell_${p.id}"),
              modifier = Modifier.heightIn(min = 48.dp).testTag("unlist_player_btn"),
            ) { Text("حذف از لیست") }
          }
          TextButton(onClick = { sellTarget = null }) { Text("انصراف") }
        }
      },
    )
  }

  if (contractTarget != null) {
    val p = contractTarget!!
    val cost = economy.contractCost(selectedYears)
    AlertDialog(
      onDismissRequest = { contractTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("تمدید قرارداد ${p.nameFa}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("مدت تمدید قرارداد (۱ تا ۵ سال) را انتخاب کنید:")
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { y ->
              FilterChip(
                selected = selectedYears == y,
                onClick = { selectedYears = y },
                label = { Text("${JalaliCalendar.toPersianDigits(y.toString())}س") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              )
            }
          }
          Text(
            "هزینه تمدید: ${JalaliCalendar.toPersianDigits(cost.toString())} FC Coin",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRenewContract(p, selectedYears, cost)
            contractTarget = null
          },
          modifier = Modifier.testTag("confirm_contract_renew_btn"),
        ) { Text("تمدید قرارداد") }
      },
      dismissButton = { TextButton(onClick = { contractTarget = null }) { Text("انصراف") } },
    )
  }

  if (releaseTarget != null) {
    ConfirmActionDialog(
      title = "اخراج رایگان بازیکن",
      message = "آیا از آزادسازی ${releaseTarget!!.nameFa} مطمئن هستید؟ این بازیکن بدون هزینه به فهرست بازیکنان آزاد منتقل می‌شود.",
      confirmLabel = "آزادسازی بازیکن",
      isDestructive = true,
      onDismiss = { releaseTarget = null },
      onConfirm = {
        onReleaseFree(releaseTarget!!)
        releaseTarget = null
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      val emptySlots = (20 - squad.size).coerceAtLeast(0)
      ScreenTitleHeader(
        title = "بازیکنان و مدیریت قرارداد",
        subtitle = "برای مشاهده ۱۲ ویژگی و تمرین تخصصی، هر بازیکن را لمس کنید • ظرفیت: ${JalaliCalendar.toPersianDigits(squad.size.toString())} / ۲۰" +
          if (emptySlots > 0) " (${JalaliCalendar.toPersianDigits(emptySlots.toString())} جایگاه خالی)" else "",
      )
    }

    if (squad.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.PersonSearch,
          title = "هنوز بازیکنی همگام‌سازی نشده است",
          subtitle = "پس از همگام‌سازی پایگاه داده یا خرید از بازار نقل‌وانتقالات، بازیکنان در اینجا نمایش داده می‌شوند.",
        )
      }
    }

    items(squad, key = { it.id }) { player ->
      val expiringSoon = player.contractYears <= 1
      val ageLocked = player.age >= 35
      ClubCreamCard(modifier = Modifier.clickable { onOpenPlayerTraining(player) }.testTag("player_card_${player.id}")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            PlayerOvrBadge(ovr = player.ovr)
            Column {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayerJerseyBadge(shirtNumber = player.effectiveShirtNumber, compact = true)
                Text(player.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              }
              Text(
                "${player.effectiveDetailedPosition} (${player.positionTitleFa}) • پای ${player.preferredFootFa} • OVR ${JalaliCalendar.toPersianDigits(String.format("%.2f", player.effectiveOvrExact))} • سن ${JalaliCalendar.toPersianDigits(player.age.toString())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              val diamondTxt = if (player.diamondPrice > 0) " | ${JalaliCalendar.toPersianDigits(player.diamondPrice.toString())} الماس" else ""
              Text(
                "ارزش: ${JalaliCalendar.toPersianDigits(player.marketValueMin.toString())}..${JalaliCalendar.toPersianDigits(player.marketValueMax.toString())} FC Coin$diamondTxt",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          if (ageLocked) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.errorContainer) {
              Text("۳۵+ قفل تمرین", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
          } else {
            VerificationBadge(verified = player.verified)
          }
        }

        if (player.onTransferList) {
          val listedDia = player.listedDiamondPrice ?: 0
          val listedText = if (player.listedCurrencyType == "diamond" && listedDia > 0) {
            "${JalaliCalendar.toPersianDigits(listedDia.toString())} الماس"
          } else {
            "${JalaliCalendar.toPersianDigits((player.listedPrice ?: player.marketValueMin).toString())} FC Coin"
          }
          Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
            Text(
              "در لیست فروش • قیمت: $listedText",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }

        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
          Text(
            "شوت ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectiveShooting))} | پاس ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectivePassing))} | دریبل ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectiveDribbling))} | کنترل ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectiveBallControl))} | سرعت ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectivePace))} | استقامت ${JalaliCalendar.toPersianDigits(String.format("%.1f", player.effectiveStamina))}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "انرژی: ${JalaliCalendar.toPersianDigits(player.energy.toString())}٪",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (player.energy < 55) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          )
          if (player.injuryMatchesRemaining > 0) {
            InjuryStatusBadge(matchesRemaining = player.injuryMatchesRemaining)
          } else {
            Text(
              text = "سالم",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "قرارداد: ${JalaliCalendar.toPersianDigits(player.contractYears.toString())} سال${if (expiringSoon) " ⚠" else ""}",
            style = MaterialTheme.typography.labelLarge,
            color = if (expiringSoon) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Button(
            onClick = { onOpenPlayerTraining(player) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_training_${player.id}_btn"),
          ) {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (ageLocked) "پروفایل و ویژگی" else "تمرین و ۱۲ ویژگی", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          FilledTonalButton(
            onClick = { onGiveEnergyDrink(player, economy.energyDrinkCost) },
            enabled = !feedback.isBusyFor("energy_${player.id}") && player.energy < 100,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("energy_btn_${player.id}"),
          ) {
            Text("انرژی (${JalaliCalendar.toPersianDigits(economy.energyDrinkCost.toString())})", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = {
              selectedYears = 2
              contractTarget = player
            },
            enabled = !feedback.isBusyFor("renew_${player.id}"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("renew_btn_${player.id}"),
          ) { Text("تمدید", maxLines = 1) }
          OutlinedButton(
            onClick = { sellTarget = player },
            enabled = !feedback.isBusyFor("sell_${player.id}"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sell_player_${player.id}_btn"),
          ) { Text(if (player.onTransferList) "ویرایش فروش" else "فروش", maxLines = 1, overflow = TextOverflow.Ellipsis) }
          OutlinedButton(
            onClick = { releaseTarget = player },
            enabled = !feedback.isBusyFor("release_${player.id}"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("release_btn_${player.id}"),
          ) {
            Icon(Icons.Rounded.PersonRemove, contentDescription = "آزادسازی", tint = Color(0xFFB3261E))
          }
        }
      }
    }
  }
}
