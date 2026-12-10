package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R

enum class ThemeMode(val key: String, val persianTitle: String) {
  SYSTEM("system", "خودکار"),
  LIGHT("light", "کلاسیک کرم"),
  DARK("dark", "تاریک");

  companion object {
    fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: LIGHT
  }
}

enum class ThemePalette(
  val key: String,
  val persianTitle: String,
  val previewPrimary: Color,
  val previewSecondary: Color,
) {
  TURF_EMERALD("turf_emerald", "کلاب لیگ (سبز و کرم)", TurfPrimary, ClubCream),
  CHAMPIONS_NAVY("champions_navy", "سرمه‌ای قهرمانان", ChampionsPrimary, ChampionsSecondary),
  FLOODLIGHT_GOLD("floodlight_gold", "طلایی ورزشگاه", GoldClubPrimary, GoldClubSecondary),
  DERBY_CRIMSON("derby_crimson", "قرمز دربی", DerbyPrimary, DerbySecondary),
  TACTICAL_TEAL("tactical_teal", "فیروزه‌ای تاکتیکی", TacticalTealPrimary, TacticalTealSecondary),
  OBSIDIAN_GRAPHITE("obsidian_graphite", "گرافیت مدرن", GraphitePrimary, GraphiteSecondary);

  companion object {
    fun fromKey(key: String?): ThemePalette =
      entries.firstOrNull { it.key == key } ?: TURF_EMERALD
  }
}

enum class BackgroundStyle(
  val key: String,
  val persianTitle: String,
  val subtitle: String,
) {
  STADIUM_TURF("stadium_turf", "چمن استادیوم کلاب لیگ", "بافت چمن سبز ورزشگاه کلاب لیگ");

  companion object {
    fun fromKey(key: String?): BackgroundStyle = STADIUM_TURF
  }
}

data class ThemePreferences(
  val mode: ThemeMode = ThemeMode.LIGHT,
  val palette: ThemePalette = ThemePalette.TURF_EMERALD,
  val background: BackgroundStyle = BackgroundStyle.STADIUM_TURF,
)

private fun lightSchemeFor(palette: ThemePalette): ColorScheme =
  when (palette) {
    ThemePalette.TURF_EMERALD ->
      lightColorScheme(
        primary = ClubDeepGreen,
        onPrimary = ClubCream,
        primaryContainer = ClubMintTint,
        onPrimaryContainer = ClubInk,
        secondary = ClubGoldAccent,
        onSecondary = ClubInk,
        secondaryContainer = Color(0xFFF3E8C8),
        onSecondaryContainer = Color(0xFF3E2D00),
        tertiary = ClubForestGreen,
        onTertiary = ClubCream,
        background = ClubDeepGreen,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = ClubCreamAlt,
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        surfaceContainerHigh = ClubCreamAlt,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
    ThemePalette.CHAMPIONS_NAVY ->
      lightColorScheme(
        primary = ChampionsPrimary,
        onPrimary = ClubCream,
        primaryContainer = ChampionsContainer,
        onPrimaryContainer = Color(0xFF0A1D3D),
        secondary = ChampionsSecondary,
        onSecondary = ClubInk,
        secondaryContainer = Color(0xFFFBF0CC),
        onSecondaryContainer = Color(0xFF3E2B00),
        tertiary = ClubDeepGreen,
        background = ChampionsBgLight,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = Color(0xFFEDEBD9),
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
    ThemePalette.FLOODLIGHT_GOLD ->
      lightColorScheme(
        primary = GoldClubPrimary,
        onPrimary = ClubCream,
        primaryContainer = GoldClubContainer,
        onPrimaryContainer = Color(0xFF332200),
        secondary = GoldClubSecondary,
        onSecondary = ClubCream,
        secondaryContainer = ClubMintTint,
        onSecondaryContainer = ClubInk,
        tertiary = ChampionsPrimary,
        background = GoldClubBgLight,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = Color(0xFFF0E9D4),
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
    ThemePalette.DERBY_CRIMSON ->
      lightColorScheme(
        primary = DerbyPrimary,
        onPrimary = ClubCream,
        primaryContainer = DerbyContainer,
        onPrimaryContainer = Color(0xFF3B0512),
        secondary = DerbySecondary,
        onSecondary = ClubInk,
        secondaryContainer = Color(0xFFFAECD0),
        onSecondaryContainer = Color(0xFF3E2905),
        tertiary = ClubDeepGreen,
        background = DerbyBgLight,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = Color(0xFFF2ECE0),
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
    ThemePalette.TACTICAL_TEAL ->
      lightColorScheme(
        primary = TacticalTealPrimary,
        onPrimary = ClubCream,
        primaryContainer = TacticalTealContainer,
        onPrimaryContainer = Color(0xFF002824),
        secondary = TacticalTealSecondary,
        onSecondary = ClubInk,
        secondaryContainer = Color(0xFFD7F5F1),
        onSecondaryContainer = Color(0xFF003832),
        tertiary = FloodlightGold,
        background = TacticalTealBgLight,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = ClubCreamAlt,
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
    ThemePalette.OBSIDIAN_GRAPHITE ->
      lightColorScheme(
        primary = GraphitePrimary,
        onPrimary = ClubCream,
        primaryContainer = GraphiteContainer,
        onPrimaryContainer = Color(0xFF151E26),
        secondary = GraphiteSecondary,
        onSecondary = ClubInk,
        secondaryContainer = Color(0xFFD5F5E7),
        onSecondaryContainer = Color(0xFF043822),
        tertiary = FloodlightGold,
        background = GraphiteBgLight,
        onBackground = ClubCream,
        surface = ClubCream,
        onSurface = ClubInk,
        surfaceVariant = ClubCreamAlt,
        onSurfaceVariant = ClubMutedInk,
        surfaceContainerLowest = ClubPureWhite,
        surfaceContainerLow = ClubCream,
        surfaceContainer = ClubCream,
        outline = ClubSubtleBorder,
        error = ErrorCrimson,
        onError = CrispWhite,
      )
  }

private fun darkSchemeFor(palette: ThemePalette): ColorScheme =
  when (palette) {
    ThemePalette.TURF_EMERALD ->
      darkColorScheme(
        primary = TurfDarkPrimary,
        onPrimary = Color(0xFF003821),
        primaryContainer = Color(0xFF214E3A),
        onPrimaryContainer = ClubCream,
        secondary = ClubGoldBright,
        onSecondary = Color(0xFF332300),
        secondaryContainer = Color(0xFF473409),
        onSecondaryContainer = Color(0xFFFAEDC7),
        background = TurfDarkBg,
        onBackground = ClubCream,
        surface = TurfDarkSurface,
        onSurface = ClubCream,
        surfaceVariant = Color(0xFF204535),
        onSurfaceVariant = Color(0xFFC8DCD1),
        outline = Color(0xFF335B49),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
    ThemePalette.CHAMPIONS_NAVY ->
      darkColorScheme(
        primary = ChampionsDarkPrimary,
        onPrimary = Color(0xFF002B5C),
        primaryContainer = Color(0xFF1B3F75),
        onPrimaryContainer = Color(0xFFD7E5FB),
        secondary = FloodlightGoldBright,
        onSecondary = Color(0xFF332300),
        secondaryContainer = Color(0xFF473409),
        onSecondaryContainer = Color(0xFFFBF0CC),
        background = ChampionsDarkBg,
        onBackground = Color(0xFFE7EFFA),
        surface = ChampionsDarkSurface,
        onSurface = Color(0xFFE7EFFA),
        surfaceVariant = Color(0xFF1C2D49),
        onSurfaceVariant = Color(0xFFAABBD4),
        outline = Color(0xFF31476A),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
    ThemePalette.FLOODLIGHT_GOLD ->
      darkColorScheme(
        primary = GoldClubDarkPrimary,
        onPrimary = Color(0xFF362400),
        primaryContainer = Color(0xFF543A00),
        onPrimaryContainer = Color(0xFFFBE9BA),
        secondary = PitchEmeraldBright,
        onSecondary = Color(0xFF003821),
        secondaryContainer = Color(0xFF0D4E35),
        onSecondaryContainer = Color(0xFFD5F2E6),
        background = GoldClubDarkBg,
        onBackground = Color(0xFFF4EFE3),
        surface = GoldClubDarkSurface,
        onSurface = Color(0xFFF4EFE3),
        surfaceVariant = Color(0xFF2E2716),
        onSurfaceVariant = Color(0xFFC9BE9E),
        outline = Color(0xFF4D4225),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
    ThemePalette.DERBY_CRIMSON ->
      darkColorScheme(
        primary = DerbyDarkPrimary,
        onPrimary = Color(0xFF4D0818),
        primaryContainer = Color(0xFF6B1629),
        onPrimaryContainer = Color(0xFFFCD9DF),
        secondary = FloodlightGoldBright,
        onSecondary = Color(0xFF332300),
        secondaryContainer = Color(0xFF4A340B),
        onSecondaryContainer = Color(0xFFFAECD0),
        background = DerbyDarkBg,
        onBackground = Color(0xFFF7E9EC),
        surface = DerbyDarkSurface,
        onSurface = Color(0xFFF7E9EC),
        surfaceVariant = Color(0xFF3A1E26),
        onSurfaceVariant = Color(0xFFCBB0B6),
        outline = Color(0xFF5D343F),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
    ThemePalette.TACTICAL_TEAL ->
      darkColorScheme(
        primary = TacticalTealDarkPrimary,
        onPrimary = Color(0xFF003731),
        primaryContainer = Color(0xFF0B514A),
        onPrimaryContainer = Color(0xFFC9EFEA),
        secondary = FloodlightGoldBright,
        onSecondary = Color(0xFF332300),
        secondaryContainer = Color(0xFF46330A),
        onSecondaryContainer = Color(0xFFFAEDC7),
        background = TacticalTealDarkBg,
        onBackground = Color(0xFFE5F3F1),
        surface = TacticalTealDarkSurface,
        onSurface = Color(0xFFE5F3F1),
        surfaceVariant = Color(0xFF193433),
        onSurfaceVariant = Color(0xFFA2C4C0),
        outline = Color(0xFF2B4F4D),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
    ThemePalette.OBSIDIAN_GRAPHITE ->
      darkColorScheme(
        primary = GraphiteDarkPrimary,
        onPrimary = Color(0xFF1A252E),
        primaryContainer = Color(0xFF2E3E4B),
        onPrimaryContainer = Color(0xFFDCE4EA),
        secondary = PitchEmeraldBright,
        onSecondary = Color(0xFF003821),
        secondaryContainer = Color(0xFF0C4D34),
        onSecondaryContainer = Color(0xFFD5F5E7),
        background = GraphiteDarkBg,
        onBackground = Color(0xFFE8EDF1),
        surface = GraphiteDarkSurface,
        onSurface = Color(0xFFE8EDF1),
        surfaceVariant = Color(0xFF242D35),
        onSurfaceVariant = Color(0xFFAAB7C2),
        outline = Color(0xFF3A4752),
        error = Color(0xFFEF7B70),
        onError = Color(0xFF3E0A05),
      )
  }

@Composable
fun StadiumBackgroundLayer(
  backgroundStyle: BackgroundStyle,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  Box(modifier = modifier.fillMaxSize()) {
    Image(
      painter = painterResource(id = R.drawable.bg_grass_pitch),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .drawWithCache {
          val scrimBrush = Brush.verticalGradient(
            colors = listOf(
              bg.copy(alpha = 0.72f),
              bg.copy(alpha = 0.56f),
              bg.copy(alpha = 0.78f),
            )
          )
          onDrawBehind {
            drawRect(brush = scrimBrush)
          }
        }
    )
    content()
  }
}

@Composable
fun FootballManagerTheme(
  themeMode: ThemeMode = ThemeMode.LIGHT,
  palette: ThemePalette = ThemePalette.TURF_EMERALD,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode) {
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
  val scheme = if (isDark) darkSchemeFor(palette) else lightSchemeFor(palette)

  val baseDensity = LocalDensity.current
  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Rtl,
    LocalDensity provides Density(density = baseDensity.density, fontScale = 1.0f),
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = FootballTypography,
      content = content,
    )
  }
}
