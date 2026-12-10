package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EnergyDrinkEngine
import com.example.data.model.PlayerDto
import com.example.util.JalaliCalendar

@Composable
fun EnergyDrinkDialog(
  player: PlayerDto,
  fcTokenBalance: Long,
  diamondBalance: Long,
  isBusy: Boolean,
  onApplyTier: (tier: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val options = remember(player.energy) { EnergyDrinkEngine.buildOptionsForEnergy(player.energy) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Bolt,
        contentDescription = "نوشیدنی انرژی‌زا",
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "انرژی‌زا • ${player.nameFa}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .testTag("energy_drink_dialog"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FcTokenBadge(balance = fcTokenBalance)
          DiamondBadge(balance = diamondBalance)
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "انرژی فعلی بازیکن:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "${JalaliCalendar.toPersianDigits(player.energy.toString())}٪",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (player.energy < 55) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
            }
            LinearProgressIndicator(
              progress = { (player.energy.coerceIn(0, 100) / 100f) },
              modifier = Modifier.fillMaxWidth().height(7.dp),
            )
          }
        }

        if (options.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "انرژی این بازیکن در حال حاضر ۱۰۰٪ و کامل است.",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        } else {
          options.forEach { spec ->
            val canAfford = if (spec.isDiamondCurrency) {
              diamondBalance >= spec.diamondCost
            } else {
              fcTokenBalance >= spec.coinCost
            }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (spec.isDiamondCurrency) Color(0xFFE0F7FA) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                1.dp,
                if (spec.isDiamondCurrency) Color(0xFF00ACC1) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              ),
              modifier = Modifier.fillMaxWidth().testTag("energy_tier_${spec.tier}_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = spec.titleFa,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (spec.isDiamondCurrency) Color(0xFF004D57) else MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = spec.priceLabelFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (spec.isDiamondCurrency) Color(0xFF006064) else MaterialTheme.colorScheme.primary,
                  )
                }

                Text(
                  text = "${spec.gainLabelFa} • انرژی پس از مصرف: ${JalaliCalendar.toPersianDigits(spec.expectedEnergyAfter.toString())}٪",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (spec.isDiamondCurrency) Color(0xFF006978) else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!canAfford) {
                  Text(
                    text = if (spec.isDiamondCurrency) "موجودی الماس کافی نیست." else "موجودی FC Coin کافی نیست.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                  )
                }

                Button(
                  onClick = {
                    onApplyTier(spec.tier)
                    onDismiss()
                  },
                  enabled = canAfford && !isBusy,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("apply_energy_tier_${spec.tier}_btn"),
                ) {
                  Text("استفاده (${spec.priceLabelFa})", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("close_energy_drink_dialog_btn"),
      ) { Text("بستن") }
    },
  )
}
