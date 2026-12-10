package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningContainer
import com.example.util.JalaliCalendar

@Composable
internal fun TransfersMarketFiltersCard(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  posFilter: String,
  onPosFilterChange: (String) -> Unit,
  ovrMinText: String,
  onOvrMinChange: (String) -> Unit,
  ovrMaxText: String,
  onOvrMaxChange: (String) -> Unit,
  ageMinText: String,
  onAgeMinChange: (String) -> Unit,
  ageMaxText: String,
  onAgeMaxChange: (String) -> Unit,
  priceMinText: String,
  onPriceMinChange: (String) -> Unit,
  priceMaxText: String,
  onPriceMaxChange: (String) -> Unit,
  onResetFilters: () -> Unit,
) {
  var showAdvanced by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

  ClubCreamCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        label = { Text("جست‌وجوی بازیکن، ملیت یا باشگاه") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "جست‌وجو") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).testTag("transfer_search_input"),
      )
      OutlinedButton(
        onClick = { showAdvanced = !showAdvanced },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_advanced_filters_btn"),
      ) {
        Icon(if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.Tune, contentDescription = "فیلتر پیشرفته")
      }
    }
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf("ALL" to "همه", "GK" to "دروازه‌بان", "DF" to "دفاع", "MF" to "هافبک", "FW" to "مهاجم").forEach { (k, lbl) ->
        FilterChip(
          selected = posFilter == k,
          onClick = { onPosFilterChange(k) },
          label = { Text(lbl, maxLines = 1, softWrap = false) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("transfer_pos_filter_$k"),
        )
      }
    }
    if (showAdvanced) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = ovrMinText,
          onValueChange = { onOvrMinChange(it.filter { c -> c.isDigit() }.take(2)) },
          label = { Text("حداقل OVR") },
          placeholder = { Text("۵۵") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_ovr_min_input"),
        )
        OutlinedTextField(
          value = ovrMaxText,
          onValueChange = { onOvrMaxChange(it.filter { c -> c.isDigit() }.take(2)) },
          label = { Text("حداکثر OVR") },
          placeholder = { Text("۹۹") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_ovr_max_input"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = ageMinText,
          onValueChange = { onAgeMinChange(it.filter { c -> c.isDigit() }.take(2)) },
          label = { Text("حداقل سن") },
          placeholder = { Text("۱۷") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_age_min_input"),
        )
        OutlinedTextField(
          value = ageMaxText,
          onValueChange = { onAgeMaxChange(it.filter { c -> c.isDigit() }.take(2)) },
          label = { Text("حداکثر سن") },
          placeholder = { Text("۴۱") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_age_max_input"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = priceMinText,
          onValueChange = { onPriceMinChange(it.filter { c -> c.isDigit() }.take(6)) },
          label = { Text("حداقل قیمت (FC Coin)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_price_min_input"),
        )
        OutlinedTextField(
          value = priceMaxText,
          onValueChange = { onPriceMaxChange(it.filter { c -> c.isDigit() }.take(6)) },
          label = { Text("حداکثر قیمت (FC Coin)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("transfer_price_max_input"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onResetFilters, modifier = Modifier.testTag("transfer_reset_filters_btn")) {
          Icon(Icons.Rounded.FilterAltOff, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("پاک‌کردن فیلترها")
        }
      }
    }
  }
}

@Composable
internal fun TransfersProposalSelectorCard(
  leagues: List<LeagueDto>,
  selectedLeagueCode: String,
  onSelectLeague: (String) -> Unit,
  leagueClubs: List<ClubDto>,
  selectedClub: ClubDto?,
  onSelectClub: (ClubDto) -> Unit,
  onOpenClubProfile: (ClubDto) -> Unit,
) {
  ClubCreamCard {
    Text("۱. انتخاب لیگ مقصد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      items(leagues, key = { it.code }) { lg ->
        FilterChip(
          selected = lg.code == selectedLeagueCode,
          onClick = { onSelectLeague(lg.code) },
          label = { Text(lg.nameFa, maxLines = 1) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("proposal_league_${lg.code}"),
        )
      }
    }
    HorizontalDivider()
    Text("۲. انتخاب باشگاه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    if (leagueClubs.isEmpty()) {
      Text("باشگاهی در این لیگ یافت نشد.", style = MaterialTheme.typography.bodySmall)
    } else {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(leagueClubs, key = { it.id }) { club ->
          val picked = selectedClub?.id == club.id
          Surface(
            onClick = { onSelectClub(club) },
            shape = RoundedCornerShape(12.dp),
            color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(
              width = if (picked) 1.5.dp else 1.dp,
              color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            ),
            modifier = Modifier.heightIn(min = 52.dp).testTag("proposal_club_${club.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ClubLogoBadge(clubId = club.id, clubNameFa = club.nameFa, shortCode = club.shortCode, size = 28.dp)
              Column {
                Text(club.nameFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                  text = if (club.ownerUid.isNotBlank()) "مربی: ${club.ownerName}" else "بدون مربی انسانی",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
      if (selectedClub != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "۳. فهرست بازیکنان ${selectedClub.nameFa}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          TextButton(onClick = { onOpenClubProfile(selectedClub) }) {
            Text("مشاهده پروفایل باشگاه")
          }
        }
        if (selectedClub.ownerUid.isBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = WarningContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              "این باشگاه هنوز مربی انسانی ندارد؛ پس از ثبت‌نام مربی می‌توانید پیشنهاد خرید رسمی ارسال کنید.",
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun TransferOfferCard(
  off: TransferOfferDto,
  isSeller: Boolean,
  isBuyer: Boolean,
  buyerClub: ClubDto?,
  sellerClub: ClubDto?,
  isBusy: Boolean,
  isBusyFor: (String) -> Boolean = { isBusy },
  onOpenClubProfile: (ClubDto) -> Unit,
  onRespondOffer: (TransferOfferDto, Boolean) -> Unit,
  onAckOffer: (String) -> Unit,
) {
  val statusFa =
    when (off.status) {
      "pending" -> "در انتظار پاسخ فروشنده"
      "accepted" -> "پذیرفته و نهایی شد"
      "rejected" -> "رد شد"
      else -> off.status
    }
  val isRejectedNotice = isBuyer && off.status == "rejected" && !off.buyerNotifiedAck
  val isAcceptedNotice = isBuyer && off.status == "accepted" && !off.buyerNotifiedAck

  ClubCreamCard(
    containerColor =
      when {
        isRejectedNotice -> WarningContainer
        isAcceptedNotice -> SuccessContainer
        else -> MaterialTheme.colorScheme.surface
      },
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Surface(
        onClick = { buyerClub?.let(onOpenClubProfile) },
        enabled = buyerClub != null,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
      ) {
        ClubLogoBadge(clubId = off.buyerClubId, clubNameFa = off.buyerClubName, size = 30.dp)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(off.playerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("${off.buyerClubName} ⬅ ${off.sellerClubName}", style = MaterialTheme.typography.labelMedium)
      }
      Surface(
        onClick = { sellerClub?.let(onOpenClubProfile) },
        enabled = sellerClub != null,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
      ) {
        ClubLogoBadge(clubId = off.sellerClubId, clubNameFa = off.sellerClubName, size = 30.dp)
      }
    }
    val offerAmountLabel =
      if (off.currencyType == "diamond" && off.diamondAmount > 0) "${JalaliCalendar.toPersianDigits(off.diamondAmount.toString())} الماس"
      else "${JalaliCalendar.toPersianDigits(off.offeredAmount.toString())} FC Coin"
    Text(
      "مبلغ پیشنهاد: $offerAmountLabel • وضعیت: $statusFa",
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color =
        when (off.status) {
          "accepted" -> SuccessGreen
          "rejected" -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.primary
        },
    )
    if (isRejectedNotice) {
      Text(
        "پیشنهاد شما برای ${off.playerName} توسط باشگاه ${off.sellerClubName} رد شد.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
      OutlinedButton(
        onClick = { onAckOffer(off.id) },
        modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag("ack_offer_${off.id}_btn"),
      ) { Text("متوجه شدم") }
    } else if (isAcceptedNotice) {
      OutlinedButton(
        onClick = { onAckOffer(off.id) },
        modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag("ack_offer_${off.id}_btn"),
      ) { Text("متوجه شدم") }
    }

    if (isSeller && off.status == "pending") {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val offerBusy = isBusyFor("offer_${off.id}")
        Button(
          onClick = { onRespondOffer(off, true) },
          enabled = !offerBusy,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("accept_offer_${off.id}_btn"),
        ) { Text("قبول") }
        OutlinedButton(
          onClick = { onRespondOffer(off, false) },
          enabled = !offerBusy,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reject_offer_${off.id}_btn"),
        ) { Text("رد") }
      }
    }
  }
}
