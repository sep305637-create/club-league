package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun TrainingClubScreen(
  myClub: ClubDto?,
  squad: List<PlayerDto>,
  activeCoach: FixedCoachSpec?,
  logs: List<TrainingLogDto>,
  feedback: ClubHubFeedback,
  onUpgradeTrainingClub: (ClubDto) -> Unit,
  onOpenPlayerTraining: () -> Unit,
  onOpenCoaches: () -> Unit,
  onAdvanceEndOfSeasonAging: (ClubDto, List<PlayerDto>) -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }
  val currentLevel = myClub?.trainingClubLevel?.coerceIn(1, 5) ?: 1
  val currentSpec = CoachesCatalog.levelSpec(currentLevel)
  val nextSpec = if (currentLevel < 5) CoachesCatalog.levelSpec(currentLevel + 1) else null
  var showSeasonConfirm by remember { mutableStateOf(false) }

  if (showSeasonConfirm && myClub != null) {
    ConfirmActionDialog(
      title = "پیشرفت و تغییر سن پایان فصل",
      message = "سن تمام بازیکنان باشگاه یک سال افزایش می‌یابد؛ جوانان مستعد رشد می‌کنند و بازیکنان مسن کاهش تدریجی و غیرخطی خواهند داشت. ادامه می‌دهید؟",
      confirmLabel = "اعمال تغییر فصلی",
      onDismiss = { showSeasonConfirm = false },
      onConfirm = {
        showSeasonConfirm = false
        onAdvanceEndOfSeasonAging(myClub, squad)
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
        title = "باشگاه تمرینی (۵ سطح) و مربیان",
        subtitle = "${currentSpec.titleFa} • ظرفیت ${JalaliCalendar.toPersianDigits(currentSpec.maxPlayersPerSession.toString())} بازیکن و ${JalaliCalendar.toPersianDigits(currentSpec.maxAttributesPerPlayer.toString())} ویژگی در هر جلسه",
      )
    }

    item {
      ClubCreamCard {
        Image(
          painter = painterResource(id = R.drawable.img_training_ground),
          contentDescription = "کمپ تمرینی باشگاه",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(14.dp)),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onOpenPlayerTraining,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_player_training_btn"),
          ) {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("تمرین بازیکنان", maxLines = 1)
          }
          OutlinedButton(
            onClick = onOpenCoaches,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_coaches_screen_btn"),
          ) {
            Icon(Icons.Rounded.Sports, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("مربیان تمرین (۱۲)", maxLines = 1)
          }
        }
      }
    }

    item {
      ClubCreamCard {
        Text(
          "مربی تمرین فعال: ${activeCoach?.let { "${it.nameFa} (OVR ${JalaliCalendar.toPersianDigits(it.ovr.toString())} • ${it.specialty.titleFa})" } ?: "انتخاب نشده (از بخش مربیان تمرین انتخاب کنید)"}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          "تعداد بازیکنان قابل تمرین زیر ۳۵ سال: ${JalaliCalendar.toPersianDigits(squad.count { !it.retired && it.age < 35 }.toString())} • بازیکنان ۳۵+ قفل رشد: ${JalaliCalendar.toPersianDigits(squad.count { it.age >= 35 }.toString())}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (myClub != null && nextSpec != null) {
      item {
        ClubCreamCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
          Text("ارتقا به ${nextSpec.titleFa}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(nextSpec.facilitiesNoteFa, style = MaterialTheme.typography.bodySmall)
          val costText = buildString {
            append("${JalaliCalendar.toPersianDigits(nextSpec.upgradeCostCoin.toString())} FC Coin")
            if (nextSpec.upgradeCostDiamond > 0) {
              append(" + ${JalaliCalendar.toPersianDigits(nextSpec.upgradeCostDiamond.toString())} الماس")
            }
          }
          Button(
            onClick = { onUpgradeTrainingClub(myClub) },
            enabled = !feedback.isBusyFor("upgrade_training_club"),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("upgrade_training_club_btn"),
          ) {
            Text("ارتقا به سطح ${JalaliCalendar.toPersianDigits(nextSpec.level.toString())} ($costText)")
          }
        }
      }
    }

    item { SectionHeader("جدول سطوح ۵گانه باشگاه تمرینی") }
    items(CoachesCatalog.TRAINING_CLUB_LEVELS, key = { it.level }) { spec ->
      val reached = spec.level <= currentLevel
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (spec.level == currentLevel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("training_level_card_${spec.level}"),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.titleFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              "بازده ${JalaliCalendar.toPersianDigits((spec.efficiencyMultiplier * 100).toInt().toString())}٪",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Text(
            "ظرفیت: ${JalaliCalendar.toPersianDigits(spec.maxPlayersPerSession.toString())} بازیکن، ${JalaliCalendar.toPersianDigits(spec.maxAttributesPerPlayer.toString())} ویژگی • هزینه پایه هر ویژگی: ${JalaliCalendar.toPersianDigits(spec.baseCostPerAttribute.toString())} FC Coin",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (myClub != null) {
      item {
        ClubCreamCard {
          Text("چرخه پایان فصل و تغییر سن", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("اعمال رشد طبیعی بازیکنان جوان و افت تدریجی بازیکنان مسن در پایان فصل.", style = MaterialTheme.typography.labelSmall)
          OutlinedButton(
            onClick = { showSeasonConfirm = true },
            enabled = !feedback.isBusyFor("season_aging"),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("advance_season_aging_btn"),
          ) { Text("اعمال پیشرفت/افت فصلی بازیکنان") }
        }
      }
    }

    if (logs.isNotEmpty()) {
      item { SectionHeader("گزارش تمرین‌های اخیر") }
      items(logs.take(12), key = { it.id }) { log ->
        ClubCreamCard {
          Text(
            text = "${log.jalaliDate}: ${log.playerName} • +${JalaliCalendar.toPersianDigits(String.format("%.2f", log.delta))} ${log.attributeTrained} (${JalaliCalendar.toPersianDigits(log.costTokens.toString())} FC Coin)",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }
  }
}
