package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.ClubPureWhite
import com.example.util.JalaliCalendar

@Composable
fun TransferNewsCard(
  item: NewsItemDto,
  clubsById: Map<String, ClubDto>,
  leagueTitle: String?,
  isAdmin: Boolean = false,
  onLike: () -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  val isImportant = item.importance == "important"
  // Spec: Important transfers = Red, Normal transfers = Yellow — NEVER Blue
  val cardContainer = if (isImportant) Color(0xFFFDECEA) else Color(0xFFFFF8E1)
  val borderColor = if (isImportant) Color(0xFFC62828) else Color(0xFFD99B00)
  val accentColor = if (isImportant) Color(0xFFB71C1C) else Color(0xFF7A5200)
  val badgeBg = if (isImportant) Color(0xFFFFCDD2) else Color(0xFFFFECB3)

  val sellerClub = item.fromClubId?.let { clubsById[it] }
  val buyerClub = item.toClubId?.let { clubsById[it] }
  val buyerName = buyerClub?.nameFa ?: item.toClubName ?: "باشگاه مقصد"
  val sellerName = sellerClub?.nameFa ?: item.fromClubName ?: "باشگاه مبدا"
  val playerTitle = item.playerName?.takeIf { it.isNotBlank() } ?: item.titleFa
  val isDiamondFee = item.transferCurrency == "diamond"

  ElevatedCard(
    modifier = Modifier.fillMaxWidth().testTag("news_card_${item.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = cardContainer, contentColor = Color(0xFF1F1F1F)),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
  ) {
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(18.dp),
      border = BorderStroke(1.8.dp, borderColor),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg, border = BorderStroke(1.dp, borderColor.copy(alpha = 0.5f))) {
              Text(
                text = if (isImportant) "انتقال مهم و فوری" else "انتقال رسمی",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
            if (!leagueTitle.isNullOrBlank()) {
              Surface(shape = RoundedCornerShape(8.dp), color = ClubPureWhite.copy(alpha = 0.85f)) {
                Text(
                  text = leagueTitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF333333),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
          Text(item.publishedJalali, style = MaterialTheme.typography.labelSmall, color = accentColor)
        }

        // Strict LTR directional diagram: Left = Buyer (Destination), Center = Player + Green Left Arrow, Right = Seller (Origin)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Surface(
            color = ClubPureWhite.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("transfer_diagram_${item.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              // LEFT: Buyer Club (Destination)
              Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                ClubLogoBadge(
                  clubId = item.toClubId ?: "unknown",
                  clubNameFa = buyerName,
                  shortCode = buyerClub?.shortCode ?: "",
                  size = 42.dp,
                )
                Text(
                  text = buyerName,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF1F1F1F),
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text("مقصد", style = MaterialTheme.typography.labelSmall, color = Color(0xFF1B8E3E))
              }

              // CENTER: Player Name ABOVE Bright Green Left-Pointing Arrow
              Column(
                modifier = Modifier.weight(1.1f).padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = playerTitle,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = accentColor,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Icon(
                  imageVector = Icons.Rounded.West,
                  contentDescription = "انتقال از باشگاه مبدا به مقصد",
                  tint = Color(0xFF16A34A),
                  modifier = Modifier.size(30.dp),
                )
              }

              // RIGHT: Seller Club (Origin)
              Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                ClubLogoBadge(
                  clubId = item.fromClubId ?: "unknown",
                  clubNameFa = sellerName,
                  shortCode = sellerClub?.shortCode ?: "",
                  size = 42.dp,
                )
                Text(
                  text = sellerName,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF1F1F1F),
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text("مبدا", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
              }
            }
          }
        }

        val transferFee = item.transferAmount ?: 0L
        if (transferFee > 0L) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isDiamondFee) Color(0xFFE0F7FA) else Color(0xFFFFF3CD),
            border = BorderStroke(1.dp, if (isDiamondFee) Color(0xFF00ACC1) else Color(0xFFD4A017)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = if (isDiamondFee) Icons.Rounded.Diamond else Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = if (isDiamondFee) Color(0xFF00838F) else Color(0xFFC98A00),
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (isDiamondFee) {
                  "مبلغ انتقال: ${JalaliCalendar.toPersianDigits(transferFee.toString())} الماس"
                } else {
                  "مبلغ انتقال: ${JalaliCalendar.toPersianDigits(transferFee.toString())} FC Coin"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isDiamondFee) Color(0xFF005662) else Color(0xFF5D4000),
              )
            }
          }
        } else {
          Text(item.body, style = MaterialTheme.typography.bodySmall, color = Color(0xFF333333))
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onLike,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("like_news_${item.id}_btn"),
          ) {
            Icon(Icons.Rounded.ThumbUp, contentDescription = "پسندیدن", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("پسند (${JalaliCalendar.toPersianDigits(item.likesCount.toString())})")
          }
          if (isAdmin && onDelete != null) {
            IconButton(
              onClick = onDelete,
              modifier = Modifier.testTag("delete_news_${item.id}_btn"),
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف خبر", tint = Color(0xFFB71C1C))
            }
          }
        }
      }
    }
  }
}

@Composable
fun LeagueSeasonChampionCard(
  summary: LeagueSeasonSummary,
  coachesByUid: Map<String, CoachPublicDto>,
) {
  ClubCreamCard(modifier = Modifier.testTag("champion_summary_${summary.league.code}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      LeagueLogoBadge(leagueCode = summary.league.code, contentDescription = summary.league.nameFa, size = 44.dp)
      Column(modifier = Modifier.weight(1f)) {
        Text(summary.league.nameFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
          text = if (summary.isSeasonFinished) {
            "فصل تکمیل شد (${JalaliCalendar.toPersianDigits(summary.completedLeagueMatches.toString())} بازی)"
          } else if (summary.completedLeagueMatches > 0) {
            "در جریان: ${JalaliCalendar.toPersianDigits(summary.completedLeagueMatches.toString())} از ${JalaliCalendar.toPersianDigits(summary.totalLeagueMatches.toString())} بازی"
          } else {
            "هنوز مسابقه‌ای در این فصل ثبت نشده است"
          },
          style = MaterialTheme.typography.labelMedium,
          color = if (summary.isSeasonFinished) Color(0xFF1B8E3E) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (summary.completedLeagueMatches == 0) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          "جدول قهرمانان، آقای گل، آقای پاس گل و بهترین بازیکن پس از انجام مسابقات واقعی لیگ نمایش داده می‌شوند.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(10.dp),
        )
      }
    } else {
      val podium = listOfNotNull(
        summary.champion?.let { Triple(if (summary.isSeasonFinished) "قهرمان" else "صدرنشین فعلی", Color(0xFFC98A00), it) },
        summary.runnerUp?.let { Triple("رتبه دوم", Color(0xFF607D8B), it) },
        summary.thirdPlace?.let { Triple("رتبه سوم", Color(0xFF8D6E63), it) },
      )
      podium.forEach { (rankLabel, tint, club) ->
        val coachId = coachesByUid[club.ownerUid]?.publicId?.takeIf { it.isNotBlank() }
        val coachTitle = when {
          club.ownerName.isNotBlank() && coachId != null -> "${club.ownerName} ($coachId)"
          club.ownerName.isNotBlank() -> club.ownerName
          else -> "بدون مربی انسانی"
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = rankLabel, tint = tint, modifier = Modifier.size(22.dp))
            ClubLogoBadge(clubId = club.id, clubNameFa = club.nameFa, shortCode = club.shortCode, size = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text("$rankLabel: ${club.nameFa}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              Text("مربی: $coachTitle", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
              "${JalaliCalendar.toPersianDigits(club.pts.toString())} امتیاز",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        summary.topScorer?.let { ts ->
          Text(
            "آقای گل: ${JerseyNumberEngine.formatNameWithJersey(ts.player)} (${ts.clubNameFa}) • ${JalaliCalendar.toPersianDigits(ts.count.toString())} گل",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        summary.topAssist?.let { ta ->
          Text(
            "آقای پاس گل: ${JerseyNumberEngine.formatNameWithJersey(ta.player)} (${ta.clubNameFa}) • ${JalaliCalendar.toPersianDigits(ta.count.toString())} پاس گل",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        summary.bestPlayer?.let { bp ->
          Text(
            "برترین بازیکن فصل (محاسبه خودکار): ${JerseyNumberEngine.formatNameWithJersey(bp.player)} (${bp.club?.nameFa ?: ""}) • ${JalaliCalendar.toPersianDigits(bp.goals.toString())} گل، ${JalaliCalendar.toPersianDigits(bp.assists.toString())} پاس گل",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF9A6700),
          )
        }
      }
    }
  }
}

@Composable
fun LeagueRewardsHighlightCard(
  rewards: LeagueRewardsSpec,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  ClubCreamCard(modifier = modifier.testTag("league_rewards_${rewards.leagueCode}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Rounded.EmojiEvents, contentDescription = "جوایز لیگ", tint = Color(0xFFC98A00))
      Text(
        text = "جوایز رسمی ${rewards.leagueNameFa}",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    val rows = buildList<Triple<String, Color, Pair<Long, Int>>> {
      add(Triple("قهرمان (رتبه ۱)", Color(0xFFD4AF37), rewards.championCoins to rewards.championDiamonds))
      add(Triple("نایب‌قهرمان (رتبه ۲)", Color(0xFF90A4AE), rewards.runnerUpCoins to rewards.runnerUpDiamonds))
      add(Triple("مقام سوم (رتبه ۳)", Color(0xFFA1887F), rewards.thirdCoins to rewards.thirdDiamonds))
      if (!compact) {
        add(Triple("آقای گل لیگ", Color(0xFF1B8E3E), rewards.topScorerCoins to rewards.topScorerDiamonds))
        add(Triple("آقای پاس گل لیگ", Color(0xFF00838F), rewards.topAssistCoins to rewards.topAssistDiamonds))
      }
    }
    rows.forEach { (title, color, pair) ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
          Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            "${JalaliCalendar.toPersianDigits(pair.first.toString())} FC Coin",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF9A6700),
          )
          Text(
            "${JalaliCalendar.toPersianDigits(pair.second.toString())} الماس",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF00838F),
          )
        }
      }
    }
    if (!compact) {
      HorizontalDivider()
      Text(
        "پاداش هر بازی لیگ: برد ${JalaliCalendar.toPersianDigits(rewards.winCoins.toString())} FC Coin | مساوی ${JalaliCalendar.toPersianDigits(rewards.drawCoins.toString())} FC Coin",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
