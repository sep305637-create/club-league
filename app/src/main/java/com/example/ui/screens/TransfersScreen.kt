package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.data.repository.CustomFreeAgentSpec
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun TransfersScreen(
  uid: String,
  myClub: ClubDto?,
  leagues: List<LeagueDto> = emptyList(),
  allClubs: List<ClubDto>,
  allPlayers: List<PlayerDto>,
  offers: List<TransferOfferDto>,
  loans: List<LoanDto>,
  history: List<TransferHistoryDto>,
  seasons: List<SeasonDto>,
  feedback: ClubHubFeedback,
  isAdmin: Boolean = false,
  onCreateCustomFreeAgent: (CustomFreeAgentSpec, () -> Unit) -> Unit = { _, done -> done() },
  onDeleteFreeAgent: (PlayerDto) -> Unit = {},
  onBuyPlayerDirect: (ClubDto, PlayerDto, Boolean, List<ClubDto>) -> Unit = { _, _, _, _ -> },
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
  onRespondOffer: (TransferOfferDto, Boolean, List<ClubDto>) -> Unit,
  onAckOffer: (String) -> Unit = {},
  onSelectClubProfile: (ClubDto) -> Unit = {},
  onSignFreeAgent: (PlayerDto, ClubDto) -> Unit,
  onRecallLoan: (LoanDto) -> Unit,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var tab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  var posFilter by remember { mutableStateOf("ALL") }
  var ovrMinText by remember { mutableStateOf("") }
  var ovrMaxText by remember { mutableStateOf("") }
  var ageMinText by remember { mutableStateOf("") }
  var ageMaxText by remember { mutableStateOf("") }
  var priceMinText by remember { mutableStateOf("") }
  var priceMaxText by remember { mutableStateOf("") }

  var proposalLeagueCode by remember(leagues.size) { mutableStateOf(leagues.firstOrNull()?.code ?: "epl") }
  val proposalClubs = remember(allClubs, proposalLeagueCode, myClub?.id) {
    allClubs.filter { it.leagueCode == proposalLeagueCode && it.id != myClub?.id }
  }
  var proposalClubId by remember(proposalLeagueCode, proposalClubs.size) {
    mutableStateOf(proposalClubs.firstOrNull()?.id)
  }
  val selectedProposalClub = proposalClubs.find { it.id == proposalClubId } ?: proposalClubs.firstOrNull()

  var offerTargetPlayer by remember { mutableStateOf<PlayerDto?>(null) }
  var offerCurrency by remember { mutableStateOf("coin") }
  var offerCoinValue by remember { mutableLongStateOf(3000L) }
  var offerDiamondValue by remember { mutableIntStateOf(50) }
  var showCreateFreeAgent by remember { mutableStateOf(false) }

  val seasonWindow = seasons.firstOrNull()?.transferWindow ?: "opening"
  val clubsById = remember(allClubs) { allClubs.associateBy { it.id } }

  if (showCreateFreeAgent && isAdmin) {
    AdminCreateFreeAgentDialog(
      isBusy = feedback.isBusyFor("admin_create_fa"),
      onSubmit = { spec ->
        onCreateCustomFreeAgent(spec) { showCreateFreeAgent = false }
      },
      onDismiss = { showCreateFreeAgent = false },
    )
  }

  if (offerTargetPlayer != null && myClub != null) {
    val player = offerTargetPlayer!!
    TransferOfferSendDialog(
      myClub = myClub,
      player = player,
      sellerClub = allClubs.find { it.id == player.clubId },
      initialOfferCurrency = offerCurrency,
      initialCoinValue = offerCoinValue,
      initialDiamondValue = offerDiamondValue,
      onDismiss = { offerTargetPlayer = null },
      onSendOffer = onSendOffer,
    )
  }

  val marketPlayers = remember(
    allPlayers, myClub?.id, posFilter, searchQuery,
    ovrMinText, ovrMaxText, ageMinText, ageMaxText, priceMinText, priceMaxText,
  ) {
    val q = searchQuery.trim().lowercase()
    val minOvr = ovrMinText.toIntOrNull() ?: 0
    val maxOvr = ovrMaxText.toIntOrNull() ?: 99
    val minAge = ageMinText.toIntOrNull() ?: 15
    val maxAge = ageMaxText.toIntOrNull() ?: 45
    val minPrice = priceMinText.toLongOrNull() ?: 0L
    val maxPrice = priceMaxText.toLongOrNull() ?: Long.MAX_VALUE

    allPlayers
      .asSequence()
      .filter { (it.onTransferList || it.freeAgent) && !it.retired && it.clubId != myClub?.id }
      .filter { posFilter == "ALL" || it.primaryPosition == posFilter }
      .filter { it.ovr in minOvr..maxOvr }
      .filter { it.age in minAge..maxAge }
      .filter { p ->
        val effectivePrice = if (p.freeAgent) p.marketValueMin else (p.listedPrice ?: p.marketValueMin)
        effectivePrice in minPrice..maxPrice
      }
      .filter {
        q.isEmpty() ||
          it.nameFa.lowercase().contains(q) ||
          it.nameOriginal.lowercase().contains(q) ||
          it.nationalityFa.lowercase().contains(q) ||
          (it.clubNameFa?.lowercase()?.contains(q) == true)
      }
      .sortedByDescending { it.ovr }
      .take(120)
      .toList()
  }

  val freeAgents = remember(allPlayers) {
    allPlayers.filter { it.freeAgent && !it.retired }.sortedByDescending { it.ovr }
  }
  val proposalSquad = remember(allPlayers, selectedProposalClub?.id) {
    val cid = selectedProposalClub?.id
    if (cid.isNullOrBlank()) emptyList()
    else allPlayers.filter { it.clubId == cid && !it.retired }.sortedByDescending { it.ovr }
  }
  val sortedOffers = remember(offers, uid) {
    offers.sortedWith(
      compareByDescending<TransferOfferDto> {
        (it.sellerOwnerUid == uid && it.status == "pending") ||
          (it.buyerOwnerUid == uid && it.status in listOf("accepted", "rejected") && !it.buyerNotifiedAck)
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("transfers_scroll"),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "بازار نقل‌وانتقالات (سکه و الماس)",
        subtitle = "وضعیت پنجره: ${if (seasonWindow.startsWith("closed")) "بسته" else "باز"} • ستاره‌های بالای ۸۵ با الماس یا FC Coin بالا قابل خریدند",
      )
    }

    item {
      ClubCreamCard {
        val pendingCount = offers.count {
          (it.sellerOwnerUid == uid && it.status == "pending") ||
            (it.buyerOwnerUid == uid && it.status in listOf("accepted", "rejected") && !it.buyerNotifiedAck)
        }
        val offersTabLabel =
          if (pendingCount > 0) "پیشنهادها (${JalaliCalendar.toPersianDigits(pendingCount.toString())})"
          else "پیشنهادها"
        val titles = listOf("بازار", "پیشنهاد", offersTabLabel, "آزاد/قرضی", "تاریخچه")
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp, containerColor = MaterialTheme.colorScheme.surface) {
          titles.forEachIndexed { idx, title ->
            Tab(
              selected = tab == idx,
              onClick = { tab = idx },
              text = { Text(title, maxLines = 1) },
              modifier = Modifier.testTag("transfer_tab_$idx"),
            )
          }
        }
      }
    }

    when (tab) {
      0 -> {
        item {
          TransfersMarketFiltersCard(
            searchQuery = searchQuery, onSearchQueryChange = { searchQuery = it },
            posFilter = posFilter, onPosFilterChange = { posFilter = it },
            ovrMinText = ovrMinText, onOvrMinChange = { ovrMinText = it },
            ovrMaxText = ovrMaxText, onOvrMaxChange = { ovrMaxText = it },
            ageMinText = ageMinText, onAgeMinChange = { ageMinText = it },
            ageMaxText = ageMaxText, onAgeMaxChange = { ageMaxText = it },
            priceMinText = priceMinText, onPriceMinChange = { priceMinText = it },
            priceMaxText = priceMaxText, onPriceMaxChange = { priceMaxText = it },
            onResetFilters = {
              searchQuery = ""; posFilter = "ALL"; ovrMinText = ""; ovrMaxText = ""
              ageMinText = ""; ageMaxText = ""; priceMinText = ""; priceMaxText = ""
            },
          )
        }
        if (marketPlayers.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.SwapHoriz,
              title = "بازیکنی در لیست فروش بازار نیست",
              subtitle = "در تب «بازار» بازیکنان لیست فروش و بازیکنان آزاد نمایش داده می‌شوند. از تب «پیشنهاد» می‌توانید از باشگاه‌های دیگر خرید کنید.",
            )
          }
        }
        items(marketPlayers, key = { it.id }) { p ->
          val club = clubsById[p.clubId]
          val effectivePrice = if (p.freeAgent) p.marketValueMin.coerceAtLeast(500L) else (p.listedPrice ?: p.marketValueMin)
          val canDirectBuyout = p.freeAgent || club?.ownerUid.isNullOrBlank()
          ClubCreamCard(modifier = Modifier.testTag("market_player_${p.id}")) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              if (p.freeAgent) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                  modifier = Modifier.size(34.dp).testTag("free_agent_market_logo_${p.id}"),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_free_agent_club),
                    contentDescription = "بازیکن آزاد",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                  )
                }
              } else if (club != null) {
                Surface(
                  onClick = { onSelectClubProfile(club) },
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ) {
                  ClubLogoBadge(clubId = p.clubId, clubNameFa = p.clubNameFa ?: "", shortCode = club.shortCode, size = 34.dp)
                }
              }
              PlayerOvrBadge(ovr = p.ovr)
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (!p.freeAgent) {
                    PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
                  }
                  Text(p.nameFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                  "${if (p.freeAgent) "بازیکن آزاد" else (p.clubNameFa ?: "")} • ${p.effectiveDetailedPosition} • سن ${JalaliCalendar.toPersianDigits(p.age.toString())} • پای ${p.preferredFootFa}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val diamondTxt = if (p.diamondPrice > 0) " یا ${JalaliCalendar.toPersianDigits(p.diamondPrice.toString())} الماس" else ""
                Text(
                  text = "${JalaliCalendar.toPersianDigits(effectivePrice.toString())} FC Coin$diamondTxt",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (myClub != null) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (canDirectBuyout) {
                  val buyKey = if (p.freeAgent) "sign_fa_${p.id}" else "buy_coin_${p.id}"
                  Button(
                    onClick = {
                      if (p.freeAgent) onSignFreeAgent(p, myClub)
                      else onBuyPlayerDirect(myClub, p, false, allClubs)
                    },
                    enabled = !feedback.isBusyFor(buyKey),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.25f).heightIn(min = 48.dp).testTag("buy_coin_${p.id}_btn"),
                  ) { Text("خرید (${JalaliCalendar.toPersianDigits(effectivePrice.toString())} Coin)", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                  if (p.diamondPrice > 0) {
                    val listedDia = p.listedDiamondPrice ?: 0
                    val dCost = if (p.listedCurrencyType == "diamond" && listedDia > 0) listedDia else p.diamondPrice
                    OutlinedButton(
                      onClick = { onBuyPlayerDirect(myClub, p, true, allClubs) },
                      enabled = !feedback.isBusyFor("buy_diamond_${p.id}"),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(0.85f).heightIn(min = 48.dp).testTag("buy_diamond_${p.id}_btn"),
                    ) { Text("${JalaliCalendar.toPersianDigits(dCost.toString())} الماس", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                  }
                } else {
                  Button(
                    onClick = {
                      val cr = TrainingAndValuationEngine.computeSellCoinRange(p)
                      val dr = TrainingAndValuationEngine.computeSellDiamondRange(p)
                      offerCurrency = if (p.listedCurrencyType == "diamond" && dr.first > 0) "diamond" else "coin"
                      offerCoinValue = effectivePrice.coerceIn(cr.start, cr.endInclusive)
                      if (dr.first > 0) {
                        val listedDia = p.listedDiamondPrice ?: 0
                        val dBase = if (listedDia > 0) listedDia else p.diamondPrice
                        offerDiamondValue = dBase.coerceIn(dr.first, dr.last)
                      }
                      offerTargetPlayer = p
                    },
                    enabled = !feedback.isBusyFor("propose_${p.id}"),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text("ارسال پیشنهاد محرمانه") }
                }
              }
            }
          }
        }
      }

      1 -> {
        item {
          TransfersProposalSelectorCard(
            leagues = leagues, selectedLeagueCode = proposalLeagueCode,
            onSelectLeague = { proposalLeagueCode = it },
            leagueClubs = proposalClubs, selectedClub = selectedProposalClub,
            onSelectClub = { proposalClubId = it.id }, onOpenClubProfile = onSelectClubProfile,
          )
        }
        items(proposalSquad, key = { it.id }) { p ->
          val valuation = GameDomainLogic.computePlayerValuation(p)
          val defaultOffer = p.listedPrice ?: valuation.baseValue
          val isAiClub = selectedProposalClub?.ownerUid.isNullOrBlank()
          ClubCreamCard(modifier = Modifier.testTag("proposal_player_${p.id}")) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              PlayerOvrBadge(ovr = p.ovr)
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
                  Text(p.nameFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                  "${p.effectiveDetailedPosition} • سن ${JalaliCalendar.toPersianDigits(p.age.toString())} • ${p.fameTierTitleFa}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val diamondTxt = if (p.diamondPrice > 0) " | ${JalaliCalendar.toPersianDigits(p.diamondPrice.toString())} الماس" else ""
                Text(
                  "ارزش: ${JalaliCalendar.toPersianDigits(defaultOffer.toString())} FC Coin$diamondTxt",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (myClub != null) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isAiClub) {
                  Button(
                    onClick = { onBuyPlayerDirect(myClub, p, false, allClubs) },
                    enabled = !feedback.isBusyFor("buy_coin_${p.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.25f).heightIn(min = 48.dp).testTag("direct_buy_coin_${p.id}_btn"),
                  ) { Text("خرید (${JalaliCalendar.toPersianDigits(defaultOffer.toString())} Coin)", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                  if (p.diamondPrice > 0) {
                    OutlinedButton(
                      onClick = { onBuyPlayerDirect(myClub, p, true, allClubs) },
                      enabled = !feedback.isBusyFor("buy_diamond_${p.id}"),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(0.85f).heightIn(min = 48.dp).testTag("direct_buy_diamond_${p.id}_btn"),
                    ) { Text("${JalaliCalendar.toPersianDigits(p.diamondPrice.toString())} الماس", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                  }
                } else {
                  Button(
                    onClick = {
                      val cr = TrainingAndValuationEngine.computeSellCoinRange(p)
                      val dr = TrainingAndValuationEngine.computeSellDiamondRange(p)
                      offerCurrency = if (p.listedCurrencyType == "diamond" && dr.first > 0) "diamond" else "coin"
                      offerCoinValue = defaultOffer.coerceIn(cr.start, cr.endInclusive)
                      if (dr.first > 0) {
                        val listedDia = p.listedDiamondPrice ?: 0
                        val dBase = if (listedDia > 0) listedDia else p.diamondPrice
                        offerDiamondValue = dBase.coerceIn(dr.first, dr.last)
                      }
                      offerTargetPlayer = p
                    },
                    enabled = !feedback.isBusyFor("propose_${p.id}"),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("propose_buy_${p.id}_btn"),
                  ) { Text("پیشنهاد خرید محرمانه") }
                }
              }
            }
          }
        }
      }

      2 -> {
        if (sortedOffers.isEmpty()) {
          item { EmptyStateCard(Icons.Rounded.Lock, "پیشنهاد محرمانه‌ای ثبت نشده است", "تمام پیشنهادهای ارسال‌شده و دریافتی شما فقط بین دو باشگاه دیده می‌شوند.") }
        }
        items(sortedOffers, key = { it.id }) { off ->
          TransferOfferCard(
            off = off, isSeller = off.sellerOwnerUid == uid, isBuyer = off.buyerOwnerUid == uid,
            buyerClub = clubsById[off.buyerClubId], sellerClub = clubsById[off.sellerClubId],
            isBusy = feedback.isBusy, isBusyFor = feedback::isBusyFor, onOpenClubProfile = onSelectClubProfile,
            onRespondOffer = { o, accept -> onRespondOffer(o, accept, allClubs) },
            onAckOffer = onAckOffer,
          )
        }
      }

      3 -> {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SectionHeader("بازیکنان آزاد (${JalaliCalendar.toPersianDigits(freeAgents.size.toString())} بازیکن)")
            if (isAdmin) {
              Button(
                onClick = { showCreateFreeAgent = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_add_free_agent_btn"),
              ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("افزودن بازیکن آزاد")
              }
            }
          }
        }
        if (freeAgents.isEmpty()) {
          item { EmptyStateCard(Icons.Rounded.PersonOff, "بازیکن آزادی موجود نیست", "بازیکنان آزادشده یا بدون تیم در این بخش قرار می‌گیرند.") }
        }
        items(freeAgents, key = { it.id }) { fa ->
          val faPrice = fa.marketValueMin.coerceAtLeast(500L)
          val diamondStr = if (fa.diamondPrice > 0) " | ${JalaliCalendar.toPersianDigits(fa.diamondPrice.toString())} الماس" else ""
          ClubCreamCard(modifier = Modifier.testTag("free_agent_${fa.id}")) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Image(
                painter = painterResource(id = R.drawable.img_free_agent_club),
                contentDescription = "لوگوی بازیکنان آزاد",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(CircleShape).testTag("free_agent_tab_logo_${fa.id}"),
              )
              PlayerOvrBadge(ovr = fa.ovr)
              Column(modifier = Modifier.weight(1f)) {
                Text(fa.nameFa, fontWeight = FontWeight.Bold)
                Text(
                  "${fa.effectiveDetailedPosition} • سن ${JalaliCalendar.toPersianDigits(fa.age.toString())} • پای ${fa.preferredFootFa} • ${JalaliCalendar.toPersianDigits(faPrice.toString())} FC Coin$diamondStr",
                  style = MaterialTheme.typography.labelSmall,
                )
              }
              if (isAdmin) {
                IconButton(
                  onClick = { onDeleteFreeAgent(fa) },
                  enabled = !feedback.isBusyFor("admin_delete_fa_${fa.id}"),
                  modifier = Modifier.testTag("admin_delete_fa_${fa.id}_btn"),
                ) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف بازیکن آزاد", tint = MaterialTheme.colorScheme.error)
                }
              }
              if (myClub != null) {
                Button(onClick = { onSignFreeAgent(fa, myClub) }, enabled = !feedback.isBusyFor("sign_fa_${fa.id}"), modifier = Modifier.heightIn(min = 48.dp)) { Text("جذب") }
              }
            }
          }
        }
        item { SectionHeader("قراردادهای قرضی") }
        items(loans, key = { it.id }) { loan ->
          ClubCreamCard {
            Text("${loan.playerName}: ${loan.ownerClubName} ➡ ${loan.borrowerClubName}", fontWeight = FontWeight.Bold)
            Text("جریمه فراخوانی زودهنگام: ${JalaliCalendar.toPersianDigits(loan.earlyRecallFeePct.toString())}٪", style = MaterialTheme.typography.labelSmall)
            if (loan.ownerUid == uid && loan.status == "active") {
              OutlinedButton(onClick = { onRecallLoan(loan) }, enabled = !feedback.isBusyFor("recall_${loan.id}"), modifier = Modifier.heightIn(min = 48.dp)) { Text("فراخوانی زودهنگام") }
            }
          }
        }
      }

      else -> {
        if (history.isEmpty()) {
          item { EmptyStateCard(Icons.Rounded.History, "تاریخچه انتقالی ثبت نشده است", "سابقه جابه‌جایی باشگاه بازیکنان اینجا نمایش داده می‌شود.") }
        }
        items(history, key = { it.id }) { h ->
          ClubCreamCard {
            Text("${h.jalaliDate}: ${h.playerName} (${h.fromClubName} ➡ ${h.toClubName} • ${h.transferType})", style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    }
  }
}
