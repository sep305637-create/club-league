package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun FinancialDashboardScreen(
  profile: UserProfileDto,
  ledgerEntries: List<LedgerEntryDto>,
  feedback: ClubHubFeedback,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }
  var currencyFilter by remember { mutableStateOf("all") } // all, coin, diamond

  val coinEntries = remember(ledgerEntries) { ledgerEntries.filter { it.currencyType != "diamond" } }
  val diamondEntries = remember(ledgerEntries) { ledgerEntries.filter { it.currencyType == "diamond" } }

  val totalCoinIncome = remember(coinEntries) { coinEntries.filter { it.delta > 0L }.sumOf { it.delta } }
  val totalCoinExpense = remember(coinEntries) { coinEntries.filter { it.delta < 0L }.sumOf { -it.delta } }
  val netCoin = totalCoinIncome - totalCoinExpense

  val totalDiamondIncome = remember(diamondEntries) { diamondEntries.filter { it.delta > 0L }.sumOf { it.delta } }
  val totalDiamondExpense = remember(diamondEntries) { diamondEntries.filter { it.delta < 0L }.sumOf { -it.delta } }
  val netDiamond = totalDiamondIncome - totalDiamondExpense

  val filteredEntries = remember(ledgerEntries, currencyFilter) {
    when (currencyFilter) {
      "coin" -> coinEntries
      "diamond" -> diamondEntries
      else -> ledgerEntries
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("financial_scroll"),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "داشبورد مالی باشگاه",
        subtitle = "گزارش جامع درآمدها، هزینه‌ها و سود/زیان خالص FC Coin و الماس",
      )
    }

    item {
      ClubCreamCard(modifier = Modifier.testTag("financial_balances_card")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          FcTokenBadge(balance = profile.fcTokenBalance)
          DiamondBadge(balance = profile.diamondBalance)
        }
        HorizontalDivider()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FinancialSummaryTile(
            title = "درآمد FC Coin",
            value = "+${JalaliCalendar.toPersianDigits(totalCoinIncome.toString())}",
            color = SuccessGreen,
            modifier = Modifier.weight(1f),
          )
          FinancialSummaryTile(
            title = "هزینه FC Coin",
            value = "-${JalaliCalendar.toPersianDigits(totalCoinExpense.toString())}",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
          FinancialSummaryTile(
            title = "خالص سکه",
            value = "${if (netCoin >= 0) "+" else ""}${JalaliCalendar.toPersianDigits(netCoin.toString())}",
            color = if (netCoin >= 0) SuccessGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FinancialSummaryTile(
            title = "درآمد الماس",
            value = "+${JalaliCalendar.toPersianDigits(totalDiamondIncome.toString())}",
            color = Color(0xFF00838F),
            modifier = Modifier.weight(1f),
          )
          FinancialSummaryTile(
            title = "هزینه الماس",
            value = "-${JalaliCalendar.toPersianDigits(totalDiamondExpense.toString())}",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
          FinancialSummaryTile(
            title = "خالص الماس",
            value = "${if (netDiamond >= 0) "+" else ""}${JalaliCalendar.toPersianDigits(netDiamond.toString())}",
            color = if (netDiamond >= 0) Color(0xFF00838F) else MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    item {
      @OptIn(ExperimentalLayoutApi::class)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf("all" to "همه تراکنش‌ها", "coin" to "FC Coin", "diamond" to "الماس").forEach { (k, lbl) ->
          FilterChip(
            selected = currencyFilter == k,
            onClick = { currencyFilter = k },
            label = { Text(lbl, maxLines = 1, softWrap = false) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("ledger_filter_$k"),
          )
        }
      }
    }

    if (filteredEntries.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.ReceiptLong,
          title = "تراکنش مالی ثبت نشده است",
          subtitle = "درآمدها و هزینه‌های تمرین، خرید/فروش بازیکن، حقوق، ارتقای ورزشگاه و پاداش مسابقات در اینجا ثبت می‌شوند.",
        )
      }
    } else {
      items(filteredEntries.take(80), key = { it.id }) { entry ->
        val isPositive = entry.delta >= 0L
        val isDiamond = entry.currencyType == "diamond"
        val unitLabel = if (isDiamond) "الماس" else "FC Coin"
        val sign = if (isPositive) "+" else ""
        val badgeColor = when {
          isPositive && isDiamond -> Color(0xFF00838F)
          isPositive -> SuccessGreen
          else -> MaterialTheme.colorScheme.error
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(entry.descriptionFa.ifBlank { entry.category }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(
                "${entry.jalaliDate} • مانده: ${JalaliCalendar.toPersianDigits(entry.balanceAfter.toString())} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = "$sign${JalaliCalendar.toPersianDigits(entry.delta.toString())} $unitLabel",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = badgeColor,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FinancialSummaryTile(
  title: String,
  value: String,
  color: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
      Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
  }
}
