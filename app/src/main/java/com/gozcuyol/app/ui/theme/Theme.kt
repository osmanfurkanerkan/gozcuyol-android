package com.gozcuyol.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val CockpitSurface = Color(0xFF0C0F14)
val CockpitCard = Color(0xFF131820)
val CockpitCardElevated = Color(0xFF1B222E)
val GlassBorder = Color(0x28FFFFFF)
val SafeGreen = Color(0xFF22C55E)
val SafeCyan = Color(0xFF06B6D4)
val WarningAmber = Color(0xFFF59E0B)
val CriticalRed = Color(0xFFEF4444)
val NightRedGlow = Color(0xFF991B1B)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val GozcuYolDarkColorScheme = darkColorScheme(
    primary = SafeGreen,
    onPrimary = AmoledBlack,
    secondary = WarningAmber,
    onSecondary = AmoledBlack,
    tertiary = SafeCyan,
    error = CriticalRed,
    onError = TextPrimary,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = CockpitSurface,
    onSurface = TextPrimary,
    surfaceVariant = CockpitCard,
    onSurfaceVariant = TextSecondary
)

@Composable
fun GozcuYolTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GozcuYolDarkColorScheme,
        content = content
    )
}
