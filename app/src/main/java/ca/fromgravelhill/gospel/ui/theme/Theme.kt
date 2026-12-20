package ca.fromgravelhill.gospel.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ca.fromgravelhill.gospel.data.ThemeMode

// Colours taken from the website: sea green links, the deep blue of the header,
// and the warm evening sky of the header photo.
val SeaGreen = Color(0xFF2E8B57)
val DeepSea = Color(0xFF14384F)
val Dusk = Color(0xFF7D5578)
val Sunset = Color(0xFFE59A78)
val Sun = Color(0xFFF6C78A)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F7A4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4F1C9),
    onPrimaryContainer = Color(0xFF002111),
    secondary = Color(0xFF2E5A75),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCAE6FF),
    onSecondaryContainer = Color(0xFF001E30),
    tertiary = Color(0xFF8A4F3A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBCF),
    onTertiaryContainer = Color(0xFF380D00),
    background = Color(0xFFF7F4EF),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFF7F4EF),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFE4E3DC),
    onSurfaceVariant = Color(0xFF45483F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EFE9),
    surfaceContainer = Color(0xFFEDEAE3),
    surfaceContainerHigh = Color(0xFFE7E4DD),
    surfaceContainerHighest = Color(0xFFE1DED8),
    outline = Color(0xFF75786E),
    outlineVariant = Color(0xFFC5C7BC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DD9A0),
    onPrimary = Color(0xFF003920),
    primaryContainer = Color(0xFF005231),
    onPrimaryContainer = Color(0xFFB4F1C9),
    secondary = Color(0xFF9BCBEF),
    onSecondary = Color(0xFF00344E),
    secondaryContainer = Color(0xFF0E4B6A),
    onSecondaryContainer = Color(0xFFCAE6FF),
    tertiary = Color(0xFFFFB59B),
    onTertiary = Color(0xFF552010),
    tertiaryContainer = Color(0xFF6E3524),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF0F1417),
    onBackground = Color(0xFFE2E3DE),
    surface = Color(0xFF0F1417),
    onSurface = Color(0xFFE2E3DE),
    surfaceVariant = Color(0xFF41484D),
    onSurfaceVariant = Color(0xFFC1C7CE),
    surfaceContainerLowest = Color(0xFF0A0F12),
    surfaceContainerLow = Color(0xFF171D21),
    surfaceContainer = Color(0xFF1B2125),
    surfaceContainerHigh = Color(0xFF252B30),
    surfaceContainerHighest = Color(0xFF30363B),
    outline = Color(0xFF8B9198),
    outlineVariant = Color(0xFF41484D),
)

private val base = Typography()

/** Serif headings for a classic, reverent feel; plain sans-serif for reading lists. */
val AppTypography = Typography(
    displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = 26.sp),
)

val VerseStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 26.sp)

@Composable
fun GospelTheme(mode: ThemeMode, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}
