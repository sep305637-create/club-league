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
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun CoachesScreen(
  myClub: ClubDto?,
  ownedCoaches: List<CoachDto>,
  feedback: ClubHubFeedback,
  onBuyCoach: (ClubDto, FixedCoachSpec, Boolean) -> Unit,
  onActivateCoach: (ClubDto, String) -> Unit,
  onDismissCoach: (ClubDto, String) -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  val ownedByCatalogId = remember(ownedCoaches, myClub?.ownedCoachIds) {
    val map = mutableMapOf<String, CoachDto>()
    ownedCoaches.forEach { if (it.catalogCoachId.isNotBlank()) map[it.catalogCoachId] = it }
    map
  }
  val activeCatalogId = myClub?.activeCoachId ?: ownedCoaches.firstOrNull { it.active }?.catalogCoachId
  val activeSpec = CoachesCatalog.findById(activeCatalogId)
  var dismissTarget by remember { mutableStateOf<FixedCoachSpec?>(null) }

  if (dismissTarget != null && myClub != null) {
    ConfirmActionDialog(
      title = "اخراج مربی",
      message = "آیا از اخراج ${dismissTarget!!.nameFa} از کادر فنی باشگاه مطمئن هستید؟",
      confirmLabel = "اخراج مربی",
      isDestructive = true,
      onDismiss = { dismissTarget = null },
      onConfirm = {
        onDismissCoach(myClub, dismissTarget!!.id)
        dismissTarget = null
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "مربیان تمرین (۱۲ مربی ثابت)",
        subtitle = "خرید با FC Coin یا الماس، مقایسه با مربی فعلی، جابه‌جایی بدون حذف مربیان قبلی و اخراج مربی",
      )
    }

    item {
      ClubCreamCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)) {
        Text(
          text = if (activeSpec != null)
            "مربی فعال باشگاه: ${activeSpec.nameFa} • OVR ${JalaliCalendar.toPersianDigits(activeSpec.ovr.toString())} • ${activeSpec.specialty.titleFa}"
          else
            "هنوز مربی تمرین فعالی انتخاب نشده است.",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
          "مربیان خریداری‌شده در باشگاه باقی می‌مانند و هر زمان می‌توانید بین آن‌ها جابه‌جا شوید.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }

    items(CoachesCatalog.FIXED_COACHES, key = { it.id }) { spec ->
      val isOwned = ownedByCatalogId.containsKey(spec.id) || (myClub?.ownedCoachIds?.contains(spec.id) == true)
      val isActive = activeCatalogId == spec.id
      val diffOvr = activeSpec?.let { spec.ovr - it.ovr } ?: 0

      ClubCreamCard(modifier = Modifier.testTag("coach_card_${spec.id}")) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          PlayerOvrBadge(ovr = spec.ovr)
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(spec.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              if (isActive) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                  Text("فعال", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
              } else if (isOwned) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                  Text("در کادر", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
              }
            }
            Text(
              "${spec.nationalityFa} • ${spec.specialty.titleFa} (${spec.specialty.descriptionFa})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (activeSpec != null && !isActive) {
              val cmpText = when {
                diffOvr > 0 -> "+${JalaliCalendar.toPersianDigits(diffOvr.toString())} OVR قوی‌تر از مربی فعلی"
                diffOvr < 0 -> "${JalaliCalendar.toPersianDigits((-diffOvr).toString())} OVR کمتر از مربی فعلی"
                else -> "هم‌سطح مربی فعلی"
              }
              Text(
                cmpText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (diffOvr > 0) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (myClub != null) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
              isActive -> {
                OutlinedButton(
                  onClick = { dismissTarget = spec },
                  enabled = !feedback.isBusyFor("dismiss_coach_${spec.id}"),
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dismiss_coach_${spec.id}_btn"),
                ) { Text("اخراج مربی", color = MaterialTheme.colorScheme.error) }
              }
              isOwned -> {
                Button(
                  onClick = { onActivateCoach(myClub, spec.id) },
                  enabled = !feedback.isBusyFor("activate_coach_${spec.id}"),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("activate_coach_${spec.id}_btn"),
                ) { Text("فعال‌سازی (جابه‌جایی)") }
                OutlinedButton(
                  onClick = { dismissTarget = spec },
                  enabled = !feedback.isBusyFor("dismiss_coach_${spec.id}"),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("dismiss_coach_${spec.id}_btn"),
                ) { Text("اخراج", color = MaterialTheme.colorScheme.error) }
              }
              else -> {
                Button(
                  onClick = { onBuyCoach(myClub, spec, true) },
                  enabled = !feedback.isBusyFor("buy_coach_${spec.id}"),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("buy_coach_${spec.id}_btn"),
                ) {
                  Icon(
                    if (spec.priceDiamond > 0) Icons.Rounded.Diamond else Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  val priceStr = if (spec.priceDiamond > 0)
                    "${JalaliCalendar.toPersianDigits(spec.priceDiamond.toString())} الماس"
                  else
                    "${JalaliCalendar.toPersianDigits(spec.priceCoin.toString())} FC Coin"
                  Text("خرید و فعال‌سازی ($priceStr)")
                }
              }
            }
          }
        }
      }
    }
  }
}
