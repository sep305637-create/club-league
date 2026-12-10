package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.util.JalaliCalendar

@Composable
fun TeamAndManagerProfileDialog(
  club: ClubDto,
  myClub: ClubDto?,
  currentUid: String,
  league: LeagueDto?,
  allClubs: List<ClubDto> = emptyList(),
  clubPlayers: List<PlayerDto>,
  clubMatches: List<MatchDto>,
  coachesPublic: List<CoachPublicDto>,
  economy: EconomyConfigDto,
  isAdmin: Boolean = false,
  isBusy: Boolean = false,
  allUsersForAdmin: List<UserProfileDto> = emptyList(),
  onGiftCurrency: (List<String>, Long, Long, String, () -> Unit) -> Unit = { _, _, _, _, done -> done() },
  onSetBanStatus: (String, Boolean, String?, () -> Unit) -> Unit = { _, _, _, done -> done() },
  onOpenOtherClubProfile: (ClubDto) -> Unit = {},
  onSendFriendlyRequest: (fromClub: ClubDto, toClub: ClubDto, fee: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var showManagerDialog by remember { mutableStateOf(false) }
  var showFriendlyConfirm by remember { mutableStateOf(false) }
  var showAdminGiftDialog by remember { mutableStateOf(false) }
  var showAdminBanDialog by remember { mutableStateOf(false) }
  var friendlyFee by remember(economy) { mutableLongStateOf(economy.friendlyCostMin.coerceAtLeast(100L)) }

  val managerPublic = remember(coachesPublic, club.ownerUid) {
    if (club.ownerUid.isBlank()) null else coachesPublic.find { it.uid == club.ownerUid }
  }
  val ownerAdminUser = remember(allUsersForAdmin, club.ownerUid) {
    if (club.ownerUid.isBlank()) null else allUsersForAdmin.find { it.uid == club.ownerUid }
  }
  val isOwnerBanned = ownerAdminUser?.banned == true

  val sortedPlayers = remember(clubPlayers, club.id) {
    clubPlayers.filter { it.clubId == club.id && !it.retired }.sortedByDescending { it.ovr }
  }
  val wldStats = remember(club.id, clubMatches, club, managerPublic) {
    computeClubAllMatchesWld(
      clubId = club.id,
      allMatches = clubMatches,
      fallbackClub = club,
      fallbackManager = managerPublic,
    )
  }
  val playedCount = maxOf(club.played, wldStats.total)
  val isMyClub = myClub?.id == club.id || club.ownerUid == currentUid

  if (showAdminGiftDialog && isAdmin && club.ownerUid.isNotBlank()) {
    AdminGiftCurrencyDialog(
      users = allUsersForAdmin.ifEmpty {
        listOf(
          UserProfileDto(
            uid = club.ownerUid,
            displayName = managerPublic?.displayName ?: club.ownerName.ifBlank { "مربی" },
            publicId = managerPublic?.publicId.orEmpty(),
            clubId = club.id,
            clubNameFa = club.nameFa,
          )
        )
      },
      clubsById = allClubs.associateBy { it.id },
      preselectedUid = club.ownerUid,
      isBusy = isBusy,
      onSubmit = { recipientUids, coinDelta, diamondDelta, noteFa ->
        onGiftCurrency(recipientUids, coinDelta, diamondDelta, noteFa) {
          showAdminGiftDialog = false
        }
      },
      onDismiss = { showAdminGiftDialog = false },
    )
  }

  if (showAdminBanDialog && isAdmin && club.ownerUid.isNotBlank()) {
    AdminBanConfirmDialog(
      targetName = club.ownerName.ifBlank { managerPublic?.displayName ?: club.nameFa },
      currentlyBanned = isOwnerBanned,
      isBusy = isBusy,
      onConfirm = { reasonFa ->
        onSetBanStatus(club.ownerUid, !isOwnerBanned, reasonFa) {
          showAdminBanDialog = false
        }
      },
      onDismiss = { showAdminBanDialog = false },
    )
  }

  if (showManagerDialog && club.ownerUid.isNotBlank()) {
    ManagerPublicProfileDialog(
      club = club,
      manager = managerPublic,
      leagueName = league?.nameFa,
      isMe = club.ownerUid == currentUid,
      wldStats = wldStats,
      allClubs = allClubs,
      clubMatches = clubMatches,
      isAdmin = isAdmin,
      isOwnerBanned = isOwnerBanned,
      onOpenAdminGift = { showAdminGiftDialog = true },
      onOpenAdminBan = { showAdminBanDialog = true },
      onOpenOtherClubProfile = onOpenOtherClubProfile,
      onDismiss = { showManagerDialog = false },
    )
  }

  if (showFriendlyConfirm && myClub != null && !isMyClub) {
    val kickoffIrst = GameDomainLogic.resolveFriendlyKickoffIrst(
      homeClubId = myClub.id,
      awayClubId = club.id,
      homeClubName = myClub.nameFa,
      awayClubName = club.nameFa,
    )
    AlertDialog(
      onDismissRequest = { showFriendlyConfirm = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("پیشنهاد بازی دوستانه با ${club.nameFa}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "درخواست رسمی بازی دوستانه (ساعت $kickoffIrst ایران) برای مربی ${club.ownerName} ارسال می‌شود. پس از قبول حریف، بازی در تقویم شما ثبت خواهد شد.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            "هزینه پیشنهادی: ${JalaliCalendar.toPersianDigits(friendlyFee.toString())} FC Coin",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Slider(
            value = friendlyFee.toFloat(),
            onValueChange = { friendlyFee = it.toLong() },
            valueRange = economy.friendlyCostMin.toFloat()..economy.friendlyCostMax.coerceAtLeast(economy.friendlyCostMin + 100L).toFloat(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSendFriendlyRequest(myClub, club, friendlyFee)
            showFriendlyConfirm = false
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_club_friendly_request_btn"),
        ) { Text("ارسال درخواست") }
      },
      dismissButton = { TextButton(onClick = { showFriendlyConfirm = false }) { Text("انصراف") } },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ClubLogoBadge(
          clubId = club.id,
          clubNameFa = club.nameFa,
          shortCode = club.shortCode,
          size = 46.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(club.nameFa, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            "${club.nameOriginal} • ${league?.nameFa ?: club.leagueCode}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 480.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = { if (club.ownerUid.isNotBlank()) showManagerDialog = true },
          enabled = club.ownerUid.isNotBlank(),
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("club_profile_manager_btn"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            UserAvatarImage(
              avatarUrl = managerPublic?.avatarUrl,
              contentDescription = club.ownerName.ifBlank { "مربی باشگاه" },
              size = 40.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text("سرمربی باشگاه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
              Text(
                text = if (club.ownerName.isNotBlank()) "${club.ownerName} (مشاهده پروفایل مربی)" else "فاقد مربی انسانی (تیم آزاد)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              if (managerPublic?.publicId?.isNotBlank() == true) {
                Text(
                  text = managerPublic.publicId,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (club.ownerUid.isNotBlank()) {
              Icon(Icons.Rounded.ChevronLeft, contentDescription = "باز کردن پروفایل مربی", tint = MaterialTheme.colorScheme.primary)
            }
          }
        }

        ProfileWldSummaryRow(stats = wldStats)

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("مشخصات، افتخارات و آمار باشگاه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              "تعداد جام‌های کسب‌شده: ${JalaliCalendar.toPersianDigits(club.trophiesCount.toString())} جام • کل بازی‌ها: ${JalaliCalendar.toPersianDigits(playedCount.toString())}",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              "جدول فصل لیگ: ${JalaliCalendar.toPersianDigits(club.pts.toString())} امتیاز (${JalaliCalendar.toPersianDigits(club.wins.toString())} برد، ${JalaliCalendar.toPersianDigits(club.draws.toString())} مساوی، ${JalaliCalendar.toPersianDigits(club.losses.toString())} باخت • تفاضل ${JalaliCalendar.toPersianDigits(club.goalDifference.toString())})",
              style = MaterialTheme.typography.labelMedium,
            )
            Text(
              "ورزشگاه ${club.stadiumName} (سطح ${JalaliCalendar.toPersianDigits(club.stadiumLevel.toString())}) • هواداران: ${JalaliCalendar.toPersianDigits(club.fansCount.toString())} نفر",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!club.honorsSummary.isNullOrBlank()) {
              Text("افتخارات: ${club.honorsSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
          }
        }

        if (!isMyClub && club.ownerUid.isNotBlank() && myClub != null) {
          Button(
            onClick = { showFriendlyConfirm = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("club_profile_friendly_btn"),
          ) {
            Icon(Icons.Rounded.SportsSoccer, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("پیشنهاد بازی دوستانه")
          }
        }

        if (isAdmin && !isMyClub && club.ownerUid.isNotBlank()) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
              onClick = { showAdminGiftDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("club_profile_admin_gift_btn"),
            ) {
              Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("سکه / الماس", maxLines = 1)
            }
            OutlinedButton(
              onClick = { showAdminBanDialog = true },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("club_profile_admin_ban_btn"),
            ) {
              Icon(
                if (isOwnerBanned) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (isOwnerBanned) "رفع مسدودیت" else "مسدودسازی", color = MaterialTheme.colorScheme.error, maxLines = 1)
            }
          }
        }

        ExpandableCompletedMatchesCard(
          clubId = club.id,
          matches = clubMatches,
          allClubs = allClubs,
          onOpenClubProfile = onOpenOtherClubProfile,
          maxItems = 5,
        )

        Text(
          "فهرست بازیکنان و قدرت (OVR) • ${JalaliCalendar.toPersianDigits(sortedPlayers.size.toString())} بازیکن",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        if (sortedPlayers.isEmpty()) {
          Text("بازیکنی ثبت نشده است.", style = MaterialTheme.typography.bodySmall)
        } else {
          sortedPlayers.forEach { p ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PlayerOvrBadge(ovr = p.ovr)
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerJerseyBadge(shirtNumber = p.effectiveShirtNumber, compact = true)
                    Text(p.nameFa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                  }
                  Text(
                    "${p.positionTitleFa} • پای ${p.preferredFootFa} • سن ${JalaliCalendar.toPersianDigits(p.age.toString())} • ${p.fameTierTitleFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (p.injuryMatchesRemaining > 0) {
                  InjuryStatusBadge(matchesRemaining = p.injuryMatchesRemaining, compact = true)
                }
                if (p.onTransferList) {
                  Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                      "فروشی",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("close_team_profile_dialog_btn"),
      ) { Text("بستن") }
    },
  )
}

@Composable
private fun ManagerPublicProfileDialog(
  club: ClubDto,
  manager: CoachPublicDto?,
  leagueName: String?,
  isMe: Boolean,
  wldStats: ProfileWldStats,
  allClubs: List<ClubDto>,
  clubMatches: List<MatchDto>,
  isAdmin: Boolean,
  isOwnerBanned: Boolean,
  onOpenAdminGift: () -> Unit,
  onOpenAdminBan: () -> Unit,
  onOpenOtherClubProfile: (ClubDto) -> Unit,
  onDismiss: () -> Unit,
) {
  val name = manager?.displayName ?: club.ownerName.ifBlank { "مربی" }
  val titles = manager?.careerTitles ?: club.trophiesCount
  val rankScore = manager?.globalRankScore ?: 0
  val showStats = isMe || (manager?.privacyShowClubStats != false)

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        UserAvatarImage(avatarUrl = manager?.avatarUrl, contentDescription = name, size = 50.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(name, fontWeight = FontWeight.Bold)
          if (manager?.publicId?.isNotBlank() == true) {
            Text(manager.publicId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 440.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("باشگاه فعلی: ${club.nameFa} (${leagueName ?: club.leagueCode})", fontWeight = FontWeight.SemiBold)
        if (showStats) {
          ProfileWldSummaryRow(stats = wldStats)
          Text(
            "کل مسابقات (لیگ، سوپرکاپ و دوستانه): ${JalaliCalendar.toPersianDigits(wldStats.total.toString())} بازی",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            "جام‌های دوران مربیگری: ${JalaliCalendar.toPersianDigits(titles.toString())} • امتیاز رده‌بندی جهانی: ${JalaliCalendar.toPersianDigits(rankScore.toString())}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          ExpandableCompletedMatchesCard(
            clubId = club.id,
            matches = clubMatches,
            allClubs = allClubs,
            onOpenClubProfile = onOpenOtherClubProfile,
            maxItems = 5,
          )
        } else {
          Text(
            "نمایش آمار فنی مربی توسط این کاربر محدود شده است.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isAdmin && !isMe && club.ownerUid.isNotBlank()) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
              onClick = onOpenAdminGift,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Text("سکه / الماس")
            }
            OutlinedButton(
              onClick = onOpenAdminBan,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Text(if (isOwnerBanned) "رفع مسدودیت" else "مسدودسازی", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("بستن") }
    },
  )
}
