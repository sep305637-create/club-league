package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.*
import com.example.util.AvatarCodec
import com.example.util.JalaliCalendar

@DrawableRes
fun leaguePosterRes(leagueCode: String): Int? =
  when (leagueCode) {
    "epl" -> R.drawable.poster_league_epl
    "laliga" -> R.drawable.poster_league_laliga
    "bundesliga" -> R.drawable.poster_league_bundesliga
    "seriea" -> R.drawable.poster_league_seriea
    "ligue1" -> R.drawable.poster_league_ligue1
    "pgpl" -> R.drawable.poster_league_pgpl
    "spl" -> R.drawable.poster_league_spl
    else -> null
  }

@Composable
fun ClubCreamCard(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  content: @Composable ColumnScope.() -> Unit,
) {
  ElevatedCard(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.elevatedCardColors(
      containerColor = containerColor,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
  ) {
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(18.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
      )
    }
  }
}

@Composable
fun ScreenTitleHeader(
  title: String,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  ClubCreamCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (trailing != null) {
        Spacer(Modifier.width(8.dp))
        trailing()
      }
    }
  }
}

@Composable
fun ErrorBanner(
  message: String,
  isOffline: Boolean = false,
  onRetry: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
        contentDescription = "خطا",
        tint = MaterialTheme.colorScheme.onErrorContainer,
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      if (onRetry != null) {
        TextButton(onClick = onRetry) { Text("تلاش مجدد") }
      }
      if (onDismiss != null) {
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = MaterialTheme.colorScheme.onErrorContainer)
        }
      }
    }
  }
}

@Composable
fun SuccessBanner(message: String, onDismiss: () -> Unit) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SuccessContainer),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Rounded.CheckCircle, contentDescription = "موفق", tint = SuccessGreen)
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = SuccessGreen,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onDismiss) {
        Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = SuccessGreen)
      }
    }
  }
}

@Composable
fun YellowWarningBanner(
  text: String,
  modifier: Modifier = Modifier,
  testTag: String = "yellow_warning_banner",
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = WarningContainer),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.5.dp, WarningAmber.copy(alpha = 0.75f)),
    modifier = modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.WarningAmber,
        contentDescription = "هشدار",
        tint = WarningAmber,
        modifier = Modifier.size(22.dp).padding(top = 2.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF5D3A00),
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
fun FcTokenBadge(
  balance: Long,
  isInfinite: Boolean = balance >= com.example.data.model.AdminAccessPolicy.ADMIN_INFINITE_COINS,
  modifier: Modifier = Modifier,
) {
  val valueText = if (isInfinite) "∞" else JalaliCalendar.toPersianDigits(balance.toString())
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = MaterialTheme.colorScheme.secondaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
    modifier = modifier.testTag("fc_token_badge"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        Icons.Rounded.MonetizationOn,
        contentDescription = "سکه باشگاه",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = "$valueText FC Coin",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun DiamondBadge(
  balance: Long,
  isInfinite: Boolean = balance >= com.example.data.model.AdminAccessPolicy.ADMIN_INFINITE_DIAMONDS,
  modifier: Modifier = Modifier,
) {
  val valueText = if (isInfinite) "∞" else JalaliCalendar.toPersianDigits(balance.toString())
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = Color(0xFFE0F7FA),
    border = BorderStroke(1.dp, Color(0xFF00ACC1).copy(alpha = 0.65f)),
    modifier = modifier.testTag("diamond_badge"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        Icons.Rounded.Diamond,
        contentDescription = "الماس",
        tint = Color(0xFF00838F),
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = "$valueText الماس",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF005662),
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun VerificationBadge(
  verified: Boolean,
  modifier: Modifier = Modifier,
) {
  val bgColor = if (verified) SuccessContainer else WarningContainer
  val fgColor = if (verified) SuccessGreen else WarningAmber
  val label = if (verified) "تأییدشده" else "تأییدنشده"
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = bgColor,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        if (verified) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
        contentDescription = label,
        tint = fgColor,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = fgColor,
      )
    }
  }
}

@Composable
fun PlayerOvrBadge(
  ovr: Int,
  modifier: Modifier = Modifier,
) {
  val bg =
    when {
      ovr >= 85 -> MaterialTheme.colorScheme.secondaryContainer
      ovr >= 75 -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceVariant
    }
  val fg =
    when {
      ovr >= 85 -> MaterialTheme.colorScheme.onSecondaryContainer
      ovr >= 75 -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
    modifier = modifier.sizeIn(minWidth = 42.dp, minHeight = 36.dp),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
      Text(
        text = JalaliCalendar.toPersianDigits(ovr.toString()),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

@Composable
fun PlayerJerseyBadge(
  shirtNumber: Int?,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val validNumber = shirtNumber?.takeIf {
    it in com.example.data.model.JerseyNumberEngine.MIN_JERSEY_NUMBER..com.example.data.model.JerseyNumberEngine.MAX_JERSEY_NUMBER
  } ?: return
  Surface(
    shape = RoundedCornerShape(if (compact) 7.dp else 9.dp),
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
    modifier = modifier.testTag("jersey_badge_$validNumber"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 1.dp else 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Checkroom,
        contentDescription = "شماره پیراهن",
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(if (compact) 11.dp else 14.dp),
      )
      Text(
        text = JalaliCalendar.toPersianDigits(validNumber.toString()),
        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun CountdownRevealChip(
  remainingSeconds: Long,
  modifier: Modifier = Modifier,
) {
  val mins = (remainingSeconds.coerceAtLeast(0L) / 60L)
  val secs = (remainingSeconds.coerceAtLeast(0L) % 60L)
  val formatted = JalaliCalendar.toPersianDigits(String.format("%02d:%02d", mins, secs))
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = WarningContainer,
    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(Icons.Rounded.Timer, contentDescription = "در حال اجرا", tint = WarningAmber, modifier = Modifier.size(16.dp))
      Text(
        text = "در حال اجرا • نمایش نتیجه تا $formatted",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = WarningAmber,
      )
    }
  }
}

@Composable
fun UserAvatarImage(
  avatarUrl: String?,
  contentDescription: String?,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(avatarUrl) { AvatarCodec.decodeDataUriToBitmap(avatarUrl) }
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    modifier = modifier.size(size),
  ) {
    if (bitmap != null) {
      Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    } else {
      Image(
        painter = painterResource(id = R.drawable.default_user_avatar),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    }
  }
}
