package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.util.JalaliCalendar

@Composable
fun TransferOfferSendDialog(
  myClub: ClubDto,
  player: PlayerDto,
  sellerClub: ClubDto?,
  initialOfferCurrency: String,
  initialCoinValue: Long,
  initialDiamondValue: Int,
  onDismiss: () -> Unit,
  onSendOffer: (
    buyerClub: ClubDto,
    sellerClub: ClubDto,
    player: PlayerDto,
    offerType: String,
    amount: Long,
    currencyType: String,
    diamondAmount: Int,
    loanDays: Int?,
    loanBuyout: Long?,
  ) -> Unit,
) {
  var offerType by remember(player.id) { mutableStateOf("buy") }
  var offerCurrency by remember(player.id) { mutableStateOf(initialOfferCurrency) }
  var offerCoinValue by remember(player.id) { mutableLongStateOf(initialCoinValue) }
  var offerDiamondValue by remember(player.id) { mutableIntStateOf(initialDiamondValue) }

  val coinRange = remember(player.id) { TrainingAndValuationEngine.computeSellCoinRange(player) }
  val diamondRange = remember(player.id) { TrainingAndValuationEngine.computeSellDiamondRange(player) }
  val canDiamond = diamondRange.first > 0 && diamondRange.last > diamondRange.first
  val safeCurrency = if (offerCurrency == "diamond" && canDiamond) "diamond" else "coin"
  val clampedCoin = offerCoinValue.coerceIn(coinRange.start, coinRange.endInclusive)
  val clampedDiamond = if (canDiamond) offerDiamondValue.coerceIn(diamondRange.first, diamondRange.last) else 0
  val fee = if (safeCurrency == "diamond") 0L else GameDomainLogic.computeCommission5Pct(clampedCoin)

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("پیشنهاد محرمانه برای ${player.nameFa}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("نوع انتقال:")
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf("buy" to "خرید", "swap" to "معاوضه", "free_transfer" to "آزاد", "loan" to "قرضی").forEach { (k, lbl) ->
            FilterChip(
              selected = offerType == k,
              onClick = { offerType = k },
              label = { Text(lbl, maxLines = 1, softWrap = false) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        if (canDiamond) {
          Text("ارز پرداختی:")
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = safeCurrency == "coin",
              onClick = { offerCurrency = "coin" },
              label = { Text("FC Coin") },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
            FilterChip(
              selected = safeCurrency == "diamond",
              onClick = { offerCurrency = "diamond" },
              label = { Text("الماس") },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
          }
        }
        if (safeCurrency == "diamond" && canDiamond) {
          Text(
            "تعداد الماس پیشنهادی: ${JalaliCalendar.toPersianDigits(clampedDiamond.toString())} الماس",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF00838F),
          )
          Slider(
            value = clampedDiamond.toFloat(),
            onValueChange = { offerDiamondValue = it.toInt().coerceIn(diamondRange.first, diamondRange.last) },
            valueRange = diamondRange.first.toFloat()..diamondRange.last.toFloat(),
            modifier = Modifier.fillMaxWidth().testTag("offer_diamond_slider"),
          )
          Text(
            "بازه مجاز: ${JalaliCalendar.toPersianDigits(diamondRange.first.toString())} تا ${JalaliCalendar.toPersianDigits(diamondRange.last.toString())} الماس",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Text(
            "مبلغ پیشنهادی: ${JalaliCalendar.toPersianDigits(clampedCoin.toString())} FC Coin",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Slider(
            value = clampedCoin.toFloat(),
            onValueChange = { raw ->
              val snapped = ((raw.toLong() / 50L) * 50L).coerceIn(coinRange.start, coinRange.endInclusive)
              offerCoinValue = snapped.coerceAtLeast(500L)
            },
            valueRange = coinRange.start.toFloat()..coinRange.endInclusive.toFloat(),
            modifier = Modifier.fillMaxWidth().testTag("offer_coin_slider"),
          )
          Text(
            "بازه مجاز: ${JalaliCalendar.toPersianDigits(coinRange.start.toString())}..${JalaliCalendar.toPersianDigits(coinRange.endInclusive.toString())} | کارمزد ۵٪: ${JalaliCalendar.toPersianDigits(fee.toString())} سکه",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    },
    confirmButton = {
      val valid = sellerClub != null && sellerClub.ownerUid.isNotBlank() &&
        (if (safeCurrency == "diamond") clampedDiamond > 0 else clampedCoin >= 500L)
      Button(
        onClick = {
          if (sellerClub != null && sellerClub.ownerUid.isNotBlank()) {
            onSendOffer(
              myClub, sellerClub, player, offerType,
              if (safeCurrency == "diamond") 0L else clampedCoin,
              safeCurrency,
              if (safeCurrency == "diamond") clampedDiamond else 0,
              if (offerType == "loan") 14 else null,
              if (offerType == "loan") clampedCoin * 2 else null,
            )
          }
          onDismiss()
        },
        enabled = valid,
        modifier = Modifier.testTag("confirm_send_offer_btn"),
      ) { Text("ارسال پیشنهاد محرمانه") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}
