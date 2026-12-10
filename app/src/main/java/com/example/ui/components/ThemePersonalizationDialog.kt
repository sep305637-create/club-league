package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalette
import com.example.ui.theme.ThemePreferences

@Composable
fun ThemeQuickControls(
  themePrefs: ThemePreferences,
  onSelectPalette: (ThemePalette) -> Unit,
  onSelectMode: (ThemeMode) -> Unit,
  onSelectBackground: (BackgroundStyle) -> Unit = {},
  iconTint: Color = LocalContentColor.current,
  compact: Boolean = true,
) {
  var showSheet by remember { mutableStateOf(false) }

  if (showSheet) {
    AppearancePersonalizationDialog(
      themePrefs = themePrefs,
      onSelectPalette = onSelectPalette,
      onSelectMode = onSelectMode,
      onSelectBackground = onSelectBackground,
      onDismiss = { showSheet = false },
    )
  }

  if (compact) {
    FilledTonalButton(
      onClick = { showSheet = true },
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
      shape = RoundedCornerShape(12.dp),
      colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
      ),
      modifier = Modifier.heightIn(min = 48.dp).testTag("appearance_personalization_btn"),
    ) {
      Icon(
        Icons.Rounded.Palette,
        contentDescription = "شخصی‌سازی ظاهر",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(5.dp))
      Text("ظاهر", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
  } else {
    OutlinedButton(
      onClick = { showSheet = true },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("appearance_personalization_btn"),
    ) {
      Icon(Icons.Rounded.Palette, contentDescription = "شخصی‌سازی ظاهر")
      Spacer(Modifier.width(8.dp))
      Text("شخصی‌سازی ظاهر (پالت و حالت نمایش)")
    }
  }
}

@Composable
fun AppearancePersonalizationDialog(
  themePrefs: ThemePreferences,
  onSelectPalette: (ThemePalette) -> Unit,
  onSelectMode: (ThemeMode) -> Unit,
  onSelectBackground: (BackgroundStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Icon(
        Icons.Rounded.Palette,
        contentDescription = "شخصی‌سازی ظاهر",
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("شخصی‌سازی ظاهر", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          "پالت رنگی باشگاه",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        ThemePalette.entries.chunked(2).forEach { pair ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { palette ->
              val selected = themePrefs.palette == palette
              Surface(
                onClick = { onSelectPalette(palette) },
                shape = RoundedCornerShape(12.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border =
                  if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                  else null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("theme_palette_${palette.key}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(20.dp)
                        .clip(CircleShape)
                        .background(palette.previewPrimary),
                  )
                  Text(
                    palette.persianTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }

        HorizontalDivider()

        Text(
          "حالت نمایش",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ThemeMode.entries.forEach { mode ->
            val selected = themePrefs.mode == mode
            val modeIcon =
              when (mode) {
                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                ThemeMode.DARK -> Icons.Rounded.DarkMode
                ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
              }
            FilterChip(
              selected = selected,
              onClick = { onSelectMode(mode) },
              leadingIcon = { Icon(modeIcon, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(mode.persianTitle, maxLines = 1, softWrap = false) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("theme_mode_${mode.key}"),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.testTag("close_appearance_dialog_btn")) {
        Text("تایید و بستن")
      }
    },
  )
}
