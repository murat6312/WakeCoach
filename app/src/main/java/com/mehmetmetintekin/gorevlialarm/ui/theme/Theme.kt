package com.mehmetmetintekin.gorevlialarm.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mehmetmetintekin.gorevlialarm.R

/** The colours of the coach's world. Text on them keeps a contrast of at least 4.5 to 1. */
object Palette {
    val Night = Color(0xFF3A2A63)
    val Midnight = Color(0xFF1D1433)
    val Ink = Color(0xFF2A1E3F)
    val Cream = Color(0xFFFFF1DE)
    val Peach = Color(0xFFFFDFAE)
    val Sun = Color(0xFFFFC94A)
    val Coral = Color(0xFFFF6B4A)
    val CoralText = Color(0xFFC23A22)
    val CoralButton = Color(0xFFD5402A)
    /** Secondary text on [Night]. */
    val Lavender = Color(0xFFCFC3E6)
}

// Every role is set: whatever is left out would show up in Material's own purple.
private val LightColors = lightColorScheme(
    primary = Palette.CoralButton,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9CF),
    onPrimaryContainer = Color(0xFF5E1408),
    inversePrimary = Color(0xFFFF8F72),
    secondary = Palette.Night,
    onSecondary = Palette.Cream,
    secondaryContainer = Palette.Peach,
    onSecondaryContainer = Palette.Ink,
    tertiary = Color(0xFF1F6F95),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEBFA),
    onTertiaryContainer = Color(0xFF0C3346),
    background = Palette.Cream,
    onBackground = Palette.Ink,
    surface = Palette.Cream,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFFFE6C4),
    onSurfaceVariant = Color(0xFF655777),
    surfaceTint = Palette.Cream,
    inverseSurface = Palette.Ink,
    inverseOnSurface = Palette.Cream,
    error = Color(0xFFB0203C),
    onError = Color.White,
    errorContainer = Color(0xFFFFD6DC),
    onErrorContainer = Color(0xFF5C0A1C),
    outline = Color(0xFF8C7D9A),
    outlineVariant = Color(0xFFE8D2B2),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFF3E0C6),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFFFF9F0),
    surfaceContainerHighest = Color(0xFFFFE9CB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8F72),
    onPrimary = Palette.Ink,
    primaryContainer = Color(0xFF7A2A18),
    onPrimaryContainer = Color(0xFFFFD9CF),
    inversePrimary = Palette.CoralButton,
    secondary = Palette.Sun,
    onSecondary = Palette.Ink,
    secondaryContainer = Color(0xFF4A3A78),
    onSecondaryContainer = Palette.Cream,
    tertiary = Color(0xFF8FD3F4),
    onTertiary = Color(0xFF0C3346),
    tertiaryContainer = Color(0xFF1C4A63),
    onTertiaryContainer = Color(0xFFCDEBFA),
    background = Palette.Midnight,
    onBackground = Palette.Cream,
    surface = Palette.Midnight,
    onSurface = Palette.Cream,
    surfaceVariant = Color(0xFF382A5F),
    onSurfaceVariant = Color(0xFFC4B7DB),
    surfaceTint = Palette.Midnight,
    inverseSurface = Palette.Cream,
    inverseOnSurface = Palette.Ink,
    error = Color(0xFFFF9DAE),
    onError = Color(0xFF5C0A1C),
    errorContainer = Color(0xFF7A1E2C),
    onErrorContainer = Color(0xFFFFD6DC),
    outline = Color(0xFF8E7FAE),
    outlineVariant = Color(0xFF4B3C75),
    scrim = Color.Black,
    surfaceBright = Color(0xFF43346E),
    surfaceDim = Color(0xFF150E27),
    surfaceContainerLowest = Color(0xFF150E27),
    surfaceContainerLow = Color(0xFF2E2150),
    surfaceContainer = Color(0xFF2E2150),
    surfaceContainerHigh = Color(0xFF382A5F),
    surfaceContainerHighest = Color(0xFF43346E),
)

/** Baloo 2 under its other name (SIL Open Font License, see the licences in the settings). */
private val Bouncy = FontFamily(
    Font(R.font.bouncy_medium, FontWeight.Medium),
    Font(R.font.bouncy_bold, FontWeight.Bold),
    Font(R.font.bouncy_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Bouncy, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val Type = Typography(
    displayLarge = style(72, 72, FontWeight.ExtraBold),
    displayMedium = style(52, 54, FontWeight.ExtraBold),
    displaySmall = style(38, 42, FontWeight.ExtraBold),
    headlineLarge = style(32, 38, FontWeight.ExtraBold),
    headlineMedium = style(27, 33, FontWeight.ExtraBold),
    headlineSmall = style(23, 29, FontWeight.ExtraBold),
    titleLarge = style(21, 27, FontWeight.Bold),
    titleMedium = style(18, 24, FontWeight.Bold),
    titleSmall = style(16, 21, FontWeight.Bold),
    bodyLarge = style(17, 24, FontWeight.Medium),
    bodyMedium = style(15, 21, FontWeight.Medium),
    bodySmall = style(13, 18, FontWeight.Medium),
    labelLarge = style(17, 22, FontWeight.Bold),
    labelMedium = style(14, 18, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

private val Rounded = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Coral is the coach's own colour and too close to a warning; "all is well" is green. */
val ColorScheme.good: Color get() = if (background.luminance() < .5f) Color(0xFF7BD8A5) else Color(0xFF1F7A4D)

@Composable
fun WakeCoachTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = Rounded,
        typography = Type,
        content = content,
    )
}
