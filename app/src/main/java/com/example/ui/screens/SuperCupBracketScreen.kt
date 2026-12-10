package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.util.BracketPdfExporter
import com.example.util.JalaliCalendar

@Composable
fun SuperCupBracketScreen(
  leagues: List<LeagueDto>,
  clubs: List<ClubDto>,
  allPlayers: List<PlayerDto>,
  matches: List<MatchDto>,
  seasonNumber: Int = 1,
  onOpenClubProfile: (ClubDto) -> Unit,
  onStatusMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val bracket = remember(leagues, clubs, allPlayers, matches, seasonNumber) {
    SuperCupEngine.buildBracketState(leagues, clubs, allPlayers, matches, seasonNumber)
  }

  var zoomFactor by remember { mutableFloatStateOf(1.0f) }
  var selectedLeagueFilter by remember { mutableStateOf("ALL") }
  var searchQuery by remember { mutableStateOf("") }
  var selectedSwissRound by remember { mutableIntStateOf(1) }

  val clubsById = remember(clubs) { clubs.associateBy { it.id } }
  val swissMatches = remember(matches, seasonNumber) {
    matches.filter {
      SuperCupEngine.isSuperCupMatch(it) &&
        it.seasonNumber == seasonNumber &&
        (it.cupStage == "swiss" || it.roundNumber in 1..SuperCupEngine.SWISS_ROUNDS)
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("supercup_bracket_screen"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ClubCreamCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = "سوپرکاپ", tint = Color(0xFFC98A00), modifier = Modifier.size(34.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(SuperCupEngine.SUPER_CUP_NAME_FA, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(SuperCupEngine.quotaSummaryFa(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
          Text(
            text = bracket.currentStageTitleFa,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
          )
        }
      }

      if (bracket.allLeaguesFinished) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedIconButton(
            onClick = { zoomFactor = (zoomFactor - 0.15f).coerceAtLeast(0.75f) },
            modifier = Modifier.size(48.dp).testTag("bracket_zoom_out_btn"),
          ) { Icon(Icons.Rounded.ZoomOut, contentDescription = "کوچک‌نمایی") }
          Text("${JalaliCalendar.toPersianDigits((zoomFactor * 100).toInt().toString())}٪", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          OutlinedIconButton(
            onClick = { zoomFactor = (zoomFactor + 0.15f).coerceAtMost(1.6f) },
            modifier = Modifier.size(48.dp).testTag("bracket_zoom_in_btn"),
          ) { Icon(Icons.Rounded.ZoomIn, contentDescription = "بزرگ‌نمایی") }
          Button(
            onClick = {
              BracketPdfExporter.exportSuperCupBracketPdf(context, bracket).fold(
                onSuccess = { res ->
                  BracketPdfExporter.shareOrOpenPdfIntent(context, res.cacheFile)
                  onStatusMessage("فایل PDF براکت سوپرکاپ با موفقیت ذخیره و آماده شد.")
                },
                onFailure = { err ->
                  onStatusMessage(err.message ?: "خطا در تولید PDF براکت")
                },
              )
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_supercup_pdf_btn"),
          ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("خروجی PDF براکت", maxLines = 1)
          }
        }
      }
    }

    if (!bracket.allLeaguesFinished) {
      ClubCreamCard(modifier = Modifier.testTag("supercup_gate_locked_card")) {
        Text("وضعیت آماده‌سازی ۷ لیگ برای آغاز سوپرکاپ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(
          "سوپرکاپ کلاب لیگ به‌صورت خودکار پس از پایان هفته سیزدهم تمام ۷ لیگ آغاز می‌شود.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        bracket.leagueStatuses.forEach { st ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (st.isFinished) SuccessContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              LeagueLogoBadge(leagueCode = st.leagueCode, contentDescription = st.leagueNameFa, size = 26.dp)
              Text(st.leagueNameFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
              Text(
                text = "${JalaliCalendar.toPersianDigits(st.completedMatches.toString())}/${JalaliCalendar.toPersianDigits(st.totalMatches.toString())}",
                style = MaterialTheme.typography.labelMedium,
                color = if (st.isFinished) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    } else {
      ClubCreamCard {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("جست‌وجوی تیم در براکت حذفی") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("supercup_search_input"),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item {
            FilterChip(selected = selectedLeagueFilter == "ALL", onClick = { selectedLeagueFilter = "ALL" }, label = { Text("همه لیگ‌ها") })
          }
          items(LeaguesCatalog.LEAGUES, key = { it.code }) { lg ->
            FilterChip(
              selected = selectedLeagueFilter == lg.code,
              onClick = { selectedLeagueFilter = lg.code },
              label = { Text(lg.nameFa, maxLines = 1) },
            )
          }
        }
      }

      SuperCupInteractiveBracketCard(
        bracket = bracket,
        zoomFactor = zoomFactor,
        selectedLeagueFilter = selectedLeagueFilter,
        searchQuery = searchQuery,
        onOpenClubProfile = onOpenClubProfile,
      )

      ClubCreamCard(modifier = Modifier.testTag("supercup_swiss_standings_card")) {
        Text("جدول مرحله سوئیسی (۲۰ تیم • ۸ تیم برتر صعود می‌کنند)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        bracket.swissStandings.forEach { row ->
          val rowBg = if (row.isQualifiedTop8) SuccessContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
          Surface(
            onClick = { onOpenClubProfile(row.club) },
            shape = RoundedCornerShape(10.dp),
            color = rowBg,
            modifier = Modifier.fillMaxWidth().testTag("swiss_row_${row.club.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(JalaliCalendar.toPersianDigits(row.rank.toString()), fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
              ClubLogoBadge(clubId = row.club.id, clubNameFa = row.club.nameFa, shortCode = row.club.shortCode, size = 28.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(row.club.nameFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(row.leagueNameFa, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text("بازی ${JalaliCalendar.toPersianDigits(row.played.toString())}", style = MaterialTheme.typography.labelSmall)
              Text("تف ${JalaliCalendar.toPersianDigits(row.gd.toString())}", style = MaterialTheme.typography.labelSmall)
              Text("${JalaliCalendar.toPersianDigits(row.pts.toString())} ام", fontWeight = FontWeight.ExtraBold, color = if (row.isQualifiedTop8) SuccessGreen else MaterialTheme.colorScheme.primary)
            }
          }
        }
      }

      ClubCreamCard(modifier = Modifier.testTag("supercup_swiss_rounds_card")) {
        Text("برنامه ۷ دور مرحله سوئیسی (ساعت ۲۲:۰۰ ایران)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items((1..SuperCupEngine.SWISS_ROUNDS).toList(), key = { it }) { r ->
            FilterChip(
              selected = selectedSwissRound == r,
              onClick = { selectedSwissRound = r },
              label = { Text("دور ${JalaliCalendar.toPersianDigits(r.toString())}") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("swiss_round_tab_$r"),
            )
          }
        }
        val roundMatches = swissMatches.filter { it.roundNumber == selectedSwissRound }
        if (roundMatches.isEmpty()) {
          Text("قرعه‌کشی این دور پس از اتمام دور قبلی به‌صورت خودکار انجام می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          roundMatches.forEach { m ->
            val hc = clubsById[m.homeClubId]
            val ac = clubsById[m.awayClubId]
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClubLogoBadge(clubId = m.homeClubId, clubNameFa = m.homeClubName, shortCode = hc?.shortCode ?: "", size = 24.dp)
                Text(m.homeClubName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                  text = if (m.status == "completed" && m.homeScore != null && m.awayScore != null) {
                    "${JalaliCalendar.toPersianDigits(m.homeScore.toString())} - ${JalaliCalendar.toPersianDigits(m.awayScore.toString())}"
                  } else "VS",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.ExtraBold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(m.awayClubName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                ClubLogoBadge(clubId = m.awayClubId, clubNameFa = m.awayClubName, shortCode = ac?.shortCode ?: "", size = 24.dp)
              }
            }
          }
        }
      }
    }

    ClubCreamCard(modifier = Modifier.testTag("supercup_prizes_card")) {
      Text("جوایز رسمی سوپرکاپ کلاب لیگ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
      Text("قهرمان: ۲۰۰٬۰۰۰ FC Coin + ۵۰ الماس", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
      Text("نایب‌قهرمان: ۸۰٬۰۰۰ FC Coin + ۳۰ الماس", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
      Text("تیم سوم در سوپرکاپ جایزه ندارد.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("آقای گل سوپرکاپ: ۲۰٬۰۰۰ FC Coin + ۶ الماس • آقای پاس گل: ۱۰٬۰۰۰ FC Coin + ۳ الماس", style = MaterialTheme.typography.bodySmall)
      Text("پاداش هر بازی سوپرکاپ: برد ۱۰٬۰۰۰ FC Coin | مساوی ۵٬۰۰۰ FC Coin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
  }
}
