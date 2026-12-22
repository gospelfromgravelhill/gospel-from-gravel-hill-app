package ca.fromgravelhill.gospel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ca.fromgravelhill.gospel.LocalApp
import ca.fromgravelhill.gospel.data.ThemeMode
import ca.fromgravelhill.gospel.resources.Res
import ca.fromgravelhill.gospel.resources.barlow_semibold
import ca.fromgravelhill.gospel.resources.literata_italic
import ca.fromgravelhill.gospel.resources.literata_regular
import ca.fromgravelhill.gospel.resources.literata_semibold
import org.jetbrains.compose.resources.Font

// From Gravel Hill brand colours (see the brand guide), with Gospel Green as this app's accent.
val LanternNavy = Color(0xFF0B1020)
val Night = Color(0xFF121933)
val NavyDusk = Color(0xFF1B2140)
val LampGlass = Color(0xFF7DD3FC)
val FlameGold = Color(0xFFD89A2B)
val Mist = Color(0xFFE5E7EB)
val Fog = Color(0xFFAEB6C7)
val GospelGreen = Color(0xFF1F7A43)

// Colours from the website's header photo, used for cover and audio placeholders.
val SeaGreen = Color(0xFF2E8B57)
val DeepSea = Color(0xFF14384F)
val Dusk = Color(0xFF7D5578)
val Sunset = Color(0xFFE59A78)
val Sun = Color(0xFFF6C78A)

private val LightColors = lightColorScheme(
    primary = GospelGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFD9),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF12699F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6EAF8),
    onSecondaryContainer = Color(0xFF001E30),
    tertiary = Color(0xFFA16207),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7C3),
    onTertiaryContainer = Color(0xFF2E1B00),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF102033),
    surface = Color(0xFFF5F7FB),
    onSurface = Color(0xFF102033),
    surfaceVariant = Color(0xFFE5E7EB),
    onSurfaceVariant = Color(0xFF4B5A71),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF2F8),
    surfaceContainer = Color(0xFFE9EDF5),
    surfaceContainerHigh = Color(0xFFE3E8F1),
    surfaceContainerHighest = Color(0xFFDDE3EE),
    outline = Color(0xFF75819A),
    outlineVariant = Color(0xFFCDD3DF),
    inverseSurface = LanternNavy,
    inverseOnSurface = Mist,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD8A4),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF0F5530),
    onPrimaryContainer = Color(0xFFCDEFD9),
    secondary = LampGlass,
    onSecondary = Color(0xFF00344E),
    secondaryContainer = Color(0xFF1D3A5C),
    onSecondaryContainer = Color(0xFFD6EAF8),
    tertiary = FlameGold,
    onTertiary = Color(0xFF2E1B00),
    tertiaryContainer = Color(0xFF5A3A08),
    onTertiaryContainer = Color(0xFFFCE7C3),
    background = LanternNavy,
    onBackground = Mist,
    surface = LanternNavy,
    onSurface = Mist,
    surfaceVariant = NavyDusk,
    onSurfaceVariant = Fog,
    surfaceContainerLowest = Color(0xFF080C18),
    surfaceContainerLow = Color(0xFF10162B),
    surfaceContainer = Night,
    surfaceContainerHigh = NavyDusk,
    surfaceContainerHighest = Color(0xFF242B4D),
    outline = Color(0xFF6E7891),
    outlineVariant = Color(0xFF2A3253),
)

/** Literata: headings and scripture. */
val Literata: FontFamily
    @Composable get() = FontFamily(
        Font(Res.font.literata_regular, FontWeight.Normal),
        Font(Res.font.literata_semibold, FontWeight.SemiBold),
        Font(Res.font.literata_italic, FontWeight.Normal, FontStyle.Italic),
    )

/** Barlow Semi Condensed: labels, buttons and small capitals. */
val Barlow: FontFamily
    @Composable get() = FontFamily(Font(Res.font.barlow_semibold, FontWeight.SemiBold))

/** Literata headings, plain system text for reading, Barlow for buttons and labels. */
@Composable
fun appTypography(): Typography {
    val base = Typography()
    val literata = Literata
    val barlow = Barlow
    return Typography(
        displaySmall = base.displaySmall.copy(fontFamily = literata, fontWeight = FontWeight.SemiBold),
        headlineLarge = base.headlineLarge.copy(fontFamily = literata, fontWeight = FontWeight.SemiBold),
        headlineMedium = base.headlineMedium.copy(fontFamily = literata, fontWeight = FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.copy(fontFamily = literata, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = literata, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(lineHeight = 26.sp),
        labelLarge = base.labelLarge.copy(fontFamily = barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.3.sp),
        labelMedium = base.labelMedium.copy(fontFamily = barlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        labelSmall = base.labelSmall.copy(fontFamily = barlow, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    )
}

val VerseStyle: TextStyle
    @Composable get() = TextStyle(fontFamily = Literata, fontStyle = FontStyle.Italic, fontSize = 17.sp, lineHeight = 26.sp)

/** Small capitals with wide spacing, as in the brand guide ("FREE GOSPEL RESOURCES"). */
val CapsLabel: TextStyle
    @Composable get() = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.9.sp)

@Composable
fun GospelTheme(mode: ThemeMode, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val platformColors = if (dynamicColor) LocalApp.current.platform.dynamicColorScheme(dark) else null
    val colors = when {
        platformColors != null -> platformColors
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, typography = appTypography(), content = content)
}
