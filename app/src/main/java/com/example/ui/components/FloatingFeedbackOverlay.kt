package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.ClubHubFeedback
import kotlinx.coroutines.delay

const val FLOATING_FEEDBACK_AUTO_DISMISS_MS: Long = 40_000L

data class ActiveFeedbackNotice(
  val message: String,
  val isError: Boolean,
  val key: String,
)

fun selectLatestFeedbackNotice(vararg feedbacks: ClubHubFeedback): ActiveFeedbackNotice? {
  val candidates = feedbacks.mapNotNull { fb ->
    val err = fb.error?.takeIf { it.isNotBlank() }
    val ok = fb.success?.takeIf { it.isNotBlank() }
    when {
      err != null -> Triple(fb.updatedAtMs, true, err)
      ok != null -> Triple(fb.updatedAtMs, false, ok)
      else -> null
    }
  }
  val latest = candidates.maxByOrNull { it.first } ?: return null
  return ActiveFeedbackNotice(
    message = latest.third,
    isError = latest.second,
    key = "${latest.first}_${latest.second}_${latest.third}",
  )
}

@Composable
fun FloatingFeedbackOverlay(
  errorMessage: String?,
  successMessage: String?,
  messageKey: String = "${errorMessage.orEmpty()}_${successMessage.orEmpty()}",
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasError = !errorMessage.isNullOrBlank()
  val hasSuccess = !successMessage.isNullOrBlank()
  val visible = hasError || hasSuccess
  val displayText = errorMessage?.takeIf { it.isNotBlank() } ?: successMessage.orEmpty()

  LaunchedEffect(visible, messageKey) {
    if (visible) {
      delay(FLOATING_FEEDBACK_AUTO_DISMISS_MS)
      onDismiss()
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
    modifier = modifier,
  ) {
    val bgColor = if (hasError) MaterialTheme.colorScheme.errorContainer else SuccessContainer
    val fgColor = if (hasError) MaterialTheme.colorScheme.onErrorContainer else SuccessGreen
    val borderColor = if (hasError) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else SuccessGreen.copy(alpha = 0.45f)

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = bgColor,
      border = BorderStroke(1.dp, borderColor),
      shadowElevation = 6.dp,
      modifier = Modifier
        .widthIn(min = 210.dp, max = 340.dp)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .testTag("floating_feedback_box"),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 40.dp, top = 12.dp, bottom = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (hasError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
            contentDescription = if (hasError) "خطا" else "موفق",
            tint = fgColor,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = displayText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = fgColor,
            modifier = Modifier.weight(1f),
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .size(48.dp)
            .testTag("floating_feedback_close_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "بستن پیام",
            tint = fgColor,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}
