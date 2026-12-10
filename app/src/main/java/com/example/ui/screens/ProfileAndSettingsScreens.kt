package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.viewmodel.ClubHubFeedback
import com.example.util.JalaliCalendar

@Composable
fun ProfileResumeScreen(
  uid: String,
  profile: UserProfileDto,
  myClub: ClubDto?,
  leagues: List<LeagueDto>,
  allClubs: List<ClubDto>,
  allMatches: List<MatchDto> = emptyList(),
  coachesPublic: List<CoachPublicDto>,
  feedback: ClubHubFeedback,
  isAdmin: Boolean = false,
  allUsersForAdmin: List<UserProfileDto> = emptyList(),
  onSendCoachingOffer: (ClubDto, String) -> Unit,
  onGiftCurrency: (List<String>, Long, Long, String, () -> Unit) -> Unit = { _, _, _, _, done -> done() },
  onSetBanStatus: (String, Boolean, String?, () -> Unit) -> Unit = { _, _, _, done -> done() },
  onReportUser: (CoachPublicDto, String) -> Unit,
  onOpenClubProfile: (ClubDto) -> Unit = {},
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var compareClubA by remember(myClub?.id, allClubs.size) { mutableStateOf(myClub?.id ?: allClubs.firstOrNull()?.id) }
  var compareClubB by remember(allClubs.size) { mutableStateOf(allClubs.firstOrNull { it.id != compareClubA }?.id) }
  var selectedCoachForProfile by remember { mutableStateOf<CoachPublicDto?>(null) }
  var reportTarget by remember { mutableStateOf<CoachPublicDto?>(null) }
  var reportReason by remember { mutableStateOf("") }

  val clubsById = remember(allClubs) { allClubs.associateBy { it.id } }
  val leaguesByCode = remember(leagues) { leagues.associateBy { it.code } }
  val clubA = allClubs.find { it.id == compareClubA }
  val clubB = allClubs.find { it.id == compareClubB }

  val myWldStats = remember(myClub, allMatches, profile) {
    if (myClub != null) {
      computeClubAllMatchesWld(myClub.id, allMatches, fallbackClub = myClub)
    } else {
      ProfileWldStats(
        wins = profile.careerWins,
        draws = profile.careerDraws,
        losses = profile.careerLosses,
      )
    }
  }

  selectedCoachForProfile?.let { target ->
    PublicUserProfileDialog(
      target = target,
      currentUid = uid,
      clubsById = clubsById,
      leaguesByCode = leaguesByCode,
      allMatches = allMatches,
      isBusy = feedback.isBusy,
      isBusyFor = feedback::isBusyFor,
      isAdmin = isAdmin,
      allUsersForAdmin = allUsersForAdmin,
      onGiftCurrency = onGiftCurrency,
      onSetBanStatus = onSetBanStatus,
      onOpenClubProfile = onOpenClubProfile,
      onReportUser = {
        selectedCoachForProfile = null
        reportTarget = it
      },
      onDismiss = { selectedCoachForProfile = null },
    )
  }

  reportTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { reportTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("گزارش تخلف ${target.displayName}") },
      text = {
        OutlinedTextField(
          value = reportReason,
          onValueChange = { reportReason = it },
          label = { Text("علت گزارش (حداقل ۴ کاراکتر)") },
          modifier = Modifier.fillMaxWidth().testTag("resume_report_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onReportUser(target, reportReason)
            reportReason = ""
            reportTarget = null
          },
          enabled = reportReason.trim().length >= 4,
        ) { Text("ارسال گزارش") }
      },
      dismissButton = { TextButton(onClick = { reportTarget = null }) { Text("انصراف") } },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScreenTitleHeader(
        title = "رزومه مربی، رده‌بندی و مقایسه",
        subtitle = "سوابق مربیگری، برد/باخت/مساوی (با احتساب دوستانه)، افتخارات و مقایسه تیم‌ها",
      )
    }

    item {
      GraphicFootballManagerCard(
        profile = profile,
        myClub = myClub,
        leagueName = leaguesByCode[myClub?.leagueCode]?.nameFa,
      )
    }

    item {
      ClubCreamCard {
        Text("آمار کلی برد، باخت و مساوی (با احتساب دوستانه)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        ProfileWldSummaryRow(stats = myWldStats)
        if (myClub != null) {
          ExpandableCompletedMatchesCard(
            clubId = myClub.id,
            matches = allMatches,
            allClubs = allClubs,
            onOpenClubProfile = onOpenClubProfile,
            maxItems = 5,
          )
        }
      }
    }

    item {
      RealHonorsAndCareerCard(profile = profile, myClub = myClub)
    }

    if (myClub != null) {
      item {
        ClubCreamCard(modifier = Modifier.testTag("club_resume_card")) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ClubLogoBadge(
              clubId = myClub.id,
              clubNameFa = myClub.nameFa,
              shortCode = myClub.shortCode,
              size = 44.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text("رزومه باشگاه: ${myClub.nameFa}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                "ورزشگاه ${myClub.stadiumName} (سطح ${JalaliCalendar.toPersianDigits(myClub.stadiumLevel.toString())}) • هواداران ${JalaliCalendar.toPersianDigits(myClub.fansCount.toString())} نفر",
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
          Text(
            "عملکرد فصل: ${JalaliCalendar.toPersianDigits(myClub.pts.toString())} امتیاز از ${JalaliCalendar.toPersianDigits(myClub.played.toString())} بازی",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }

    if (allClubs.size >= 2) {
      item { SectionHeader("مقایسه دو باشگاه") }
      item {
        ClubCreamCard {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                val idx = allClubs.indexOfFirst { it.id == compareClubA }
                compareClubA = allClubs.getOrNull((idx + 1) % allClubs.size)?.id
              },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              if (clubA != null) {
                ClubLogoBadge(clubId = clubA.id, clubNameFa = clubA.nameFa, shortCode = clubA.shortCode, size = 24.dp)
                Spacer(Modifier.width(6.dp))
              }
              Text(clubA?.nameFa ?: "باشگاه اول", maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                val idx = allClubs.indexOfFirst { it.id == compareClubB }
                compareClubB = allClubs.getOrNull((idx + 1) % allClubs.size)?.id
              },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              if (clubB != null) {
                ClubLogoBadge(clubId = clubB.id, clubNameFa = clubB.nameFa, shortCode = clubB.shortCode, size = 24.dp)
                Spacer(Modifier.width(6.dp))
              }
              Text(clubB?.nameFa ?: "باشگاه دوم", maxLines = 1)
            }
          }
          if (clubA != null && clubB != null) {
            Text("لیگ: ${leaguesByCode[clubA.leagueCode]?.nameFa ?: clubA.leagueCode} در برابر ${leaguesByCode[clubB.leagueCode]?.nameFa ?: clubB.leagueCode}", style = MaterialTheme.typography.bodyMedium)
            Text(
              "سطح ورزشگاه: ${JalaliCalendar.toPersianDigits(clubA.stadiumLevel.toString())} در برابر ${JalaliCalendar.toPersianDigits(clubB.stadiumLevel.toString())}",
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(
              "هواداران: ${JalaliCalendar.toPersianDigits(clubA.fansCount.toString())} در برابر ${JalaliCalendar.toPersianDigits(clubB.fansCount.toString())}",
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(
              "امتیاز فصل: ${JalaliCalendar.toPersianDigits(clubA.pts.toString())} در برابر ${JalaliCalendar.toPersianDigits(clubB.pts.toString())}",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
    }

    item { SectionHeader("رده‌بندی جهانی مربیان") }
    items(coachesPublic.take(30), key = { it.uid }) { coach ->
      ClubCreamCard(modifier = Modifier.clickable { selectedCoachForProfile = coach }) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          UserAvatarImage(
            avatarUrl = coach.avatarUrl,
            contentDescription = coach.displayName,
            size = 42.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(coach.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              text = buildString {
                if (coach.publicId.isNotBlank()) append("${coach.publicId} • ")
                append(coach.clubNameFa ?: "مربی آزاد")
                append(" • امتیاز جهانی: ")
                append(JalaliCalendar.toPersianDigits(coach.globalRankScore.toString()))
              },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (myClub != null && coach.uid != uid && coach.clubId.isNullOrBlank()) {
            Button(
              onClick = { onSendCoachingOffer(myClub, coach.uid) },
              enabled = !feedback.isBusyFor("coaching_offer_${coach.uid}"),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.heightIn(min = 48.dp).testTag("coaching_offer_${coach.uid}_btn"),
            ) { Text("پیشنهاد مربیگری") }
          }
        }
      }
    }
  }
}
