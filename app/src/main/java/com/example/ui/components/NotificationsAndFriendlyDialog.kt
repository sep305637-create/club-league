package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningContainer
import com.example.util.JalaliCalendar

@Composable
fun NotificationsAndFriendlyDialog(
  uid: String,
  friendlyRequests: List<FriendlyRequestDto>,
  transferOffers: List<TransferOfferDto>,
  isBusy: Boolean,
  isBusyFor: (String) -> Boolean = { isBusy },
  onRespondFriendly: (FriendlyRequestDto, Boolean) -> Unit,
  onAckTransferOffer: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val incomingFriendly = friendlyRequests.filter { it.toOwnerUid == uid }
  val outgoingFriendly = friendlyRequests.filter { it.fromOwnerUid == uid }
  val offerUpdates = transferOffers.filter {
    it.buyerOwnerUid == uid && it.status in listOf("accepted", "rejected") && !it.buyerNotifiedAck
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = { Icon(Icons.Rounded.Notifications, contentDescription = "اعلان‌ها و درخواست‌ها", tint = MaterialTheme.colorScheme.primary) },
    title = { Text("اعلان‌ها و درخواست‌ها", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (incomingFriendly.isEmpty() && outgoingFriendly.isEmpty() && offerUpdates.isEmpty()) {
          EmptyStateCard(
            icon = Icons.Rounded.NotificationsNone,
            title = "اعلان جدیدی وجود ندارد",
            subtitle = "درخواست‌های بازی دوستانه و پاسخ پیشنهادهای انتقال در این بخش نمایش داده می‌شوند.",
          )
        }

        if (offerUpdates.isNotEmpty()) {
          Text("نتیجه پیشنهادهای انتقال", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
          offerUpdates.forEach { off ->
            val accepted = off.status == "accepted"
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (accepted) com.example.ui.theme.SuccessContainer else WarningContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = if (accepted) "پیشنهاد انتقال ${off.playerName} پذیرفته شد!" else "پیشنهاد شما برای ${off.playerName} توسط ${off.sellerClubName} رد شد.",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Bold,
                  color = if (accepted) SuccessGreen else MaterialTheme.colorScheme.error,
                )
                TextButton(
                  onClick = { onAckTransferOffer(off.id) },
                  modifier = Modifier.align(Alignment.End),
                ) { Text("متوجه شدم") }
              }
            }
          }
        }

        if (incomingFriendly.isNotEmpty()) {
          Text("درخواست‌های بازی دوستانه دریافتی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
          incomingFriendly.forEach { req ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${req.fromClubName} (${req.fromOwnerName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val reqKickoffIrst = GameDomainLogic.resolveFriendlyKickoffIrst(
                  homeClubId = req.fromClubId,
                  awayClubId = req.toClubId,
                  homeClubName = req.fromClubName,
                  awayClubName = req.toClubName,
                )
                Text(
                  "هزینه مسابقه: ${JalaliCalendar.toPersianDigits(req.offeredFee.toString())} FC • ساعت $reqKickoffIrst",
                  style = MaterialTheme.typography.labelMedium,
                )
                if (req.status == "pending") {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val friendlyBusy = isBusyFor("friendly_${req.id}")
                    Button(
                      onClick = { onRespondFriendly(req, true) },
                      enabled = !friendlyBusy,
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("accept_friendly_${req.id}_btn"),
                    ) { Text("قبول") }
                    OutlinedButton(
                      onClick = { onRespondFriendly(req, false) },
                      enabled = !friendlyBusy,
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reject_friendly_${req.id}_btn"),
                    ) { Text("رد") }
                  }
                } else {
                  Text(
                    text = if (req.status == "accepted") "وضعیت: پذیرفته و زمان‌بندی شد" else "وضعیت: رد شده",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (req.status == "accepted") SuccessGreen else MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }

        if (outgoingFriendly.isNotEmpty()) {
          Text("پیشنهادهای بازی دوستانه ارسالی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
          outgoingFriendly.forEach { req ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("مقصد: ${req.toClubName} (${req.toOwnerName})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  text = when (req.status) {
                    "accepted" -> "وضعیت: پذیرفته‌شده توسط حریف"
                    "rejected" -> "وضعیت: ردشده توسط حریف"
                    else -> "وضعیت: در انتظار پاسخ"
                  },
                  style = MaterialTheme.typography.labelMedium,
                  color = when (req.status) {
                    "accepted" -> SuccessGreen
                    "rejected" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                  },
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp).testTag("close_notifications_dialog_btn")) {
        Text("بستن")
      }
    },
  )
}
