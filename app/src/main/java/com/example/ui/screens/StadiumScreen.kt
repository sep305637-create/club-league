package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClubDto
import com.example.data.model.EconomyConfigDto
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun StadiumScreen(
  myClub: ClubDto?,
  economy: EconomyConfigDto,
  feedback: ClubHubFeedback,
  onRenameOrUpgrade: (ClubDto, String?, String?, Long) -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var stadiumNameInput by remember(myClub?.stadiumName) { mutableStateOf(myClub?.stadiumName ?: "") }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "ورزشگاه، امکانات و هواداران",
        subtitle = "ارتقای سکوها، تجهیزات پزشکی و آکادمی جوانان برای رشد پایدار باشگاه",
        trailing = if (myClub != null) {
          { ClubLogoBadge(clubId = myClub.id, clubNameFa = myClub.nameFa, shortCode = myClub.shortCode, size = 44.dp) }
        } else null,
      )
    }

    if (myClub == null) {
      item { EmptyStateCard(Icons.Rounded.Stadium, "باشگاهی انتخاب نشده است", "ابتدا باشگاه خود را انتخاب کنید.") }
    } else {
      item {
        StadiumTierCard(
          stadiumName = myClub.stadiumName,
          level = myClub.stadiumLevel,
          capacity = myClub.stadiumCapacity,
          fansCount = myClub.fansCount,
          fansMood = myClub.fansMood,
        )
      }

      item {
        ClubCreamCard {
          OutlinedTextField(
            value = stadiumNameInput,
            onValueChange = { stadiumNameInput = it },
            label = { Text("نام اختصاصی ورزشگاه") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("stadium_name_input"),
          )
          Button(
            onClick = { onRenameOrUpgrade(myClub, stadiumNameInput, null, 0L) },
            enabled = !feedback.isBusyFor("stadium_rename"),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("rename_stadium_btn"),
          ) { Text("ذخیره نام جدید ورزشگاه") }
        }
      }

      item {
        val stadiumCost = economy.stadiumUpgradeBase * myClub.stadiumLevel
        val facilityCost = economy.facilityUpgradeBase * myClub.facilityLevel
        val academyCost = economy.academyUpgradeBase * myClub.academyLevel

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          UpgradeRowCard(
            title = "ارتقای سکوها و ظرفیت ورزشگاه",
            level = myClub.stadiumLevel,
            cost = stadiumCost,
            busy = feedback.isBusyFor("stadium_stadium"),
            testTag = "upgrade_stadium_btn",
            onUpgrade = { onRenameOrUpgrade(myClub, null, "stadium", stadiumCost) },
          )
          UpgradeRowCard(
            title = "تجهیزات پزشکی و امکانات تمرین",
            level = myClub.facilityLevel,
            cost = facilityCost,
            busy = feedback.isBusyFor("stadium_facility"),
            testTag = "upgrade_facility_btn",
            onUpgrade = { onRenameOrUpgrade(myClub, null, "facility", facilityCost) },
          )
          UpgradeRowCard(
            title = "آکادمی جوانان و استعدادیابی",
            level = myClub.academyLevel,
            cost = academyCost,
            busy = feedback.isBusyFor("stadium_academy"),
            testTag = "upgrade_academy_btn",
            onUpgrade = { onRenameOrUpgrade(myClub, null, "academy", academyCost) },
          )
        }
      }
    }
  }
}

@Composable
private fun UpgradeRowCard(
  title: String,
  level: Int,
  cost: Long,
  busy: Boolean,
  testTag: String,
  onUpgrade: () -> Unit,
) {
  ClubCreamCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "سطح فعلی: ${JalaliCalendar.toPersianDigits(level.toString())} / ۱۰",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Button(
        onClick = onUpgrade,
        enabled = !busy && level < 10,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag(testTag),
      ) {
        Text(if (level >= 10) "حداکثر" else "${JalaliCalendar.toPersianDigits(cost.toString())} FC Coin")
      }
    }
  }
}
