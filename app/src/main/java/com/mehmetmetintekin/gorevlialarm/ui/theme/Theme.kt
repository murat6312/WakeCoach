package com.mehmetmetintekin.gorevlialarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CoachOrange = Color(0xFFFF7A3D)
private val CoachOrangeDim = Color(0xFFB35528)
private val NightNavy = Color(0xFF12131F)
private val NightSurface = Color(0xFF1E2030)
private val DayBackground = Color(0xFFFDF8F4)

private val DarkColors = darkColorScheme(
    primary = CoachOrange,
    onPrimary = Color.Black,
    secondary = Color(0xFF8AB4FF),
    background = NightNavy,
    surface = NightSurface,
    surfaceVariant = Color(0xFF2A2D42),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = CoachOrangeDim,
    onPrimary = Color.White,
    secondary = Color(0xFF3D6BB3),
    background = DayBackground,
    surface = Color.White,
)

@Composable
fun WakeCoachTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
