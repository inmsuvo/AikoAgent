package com.suvo.aiko.app.ui.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AikoGrokPalette {
    val Canvas = Color(0xFF09090B)
    val Surface = Color(0xFF111114)
    val SurfaceElevated = Color(0xFF18181D)
    val SurfaceHigh = Color(0xFF202027)
    val Border = Color(0xFF272730)
    val TextPrimary = Color(0xFFF7F7FA)
    val TextSecondary = Color(0xFF9A9AA8)
    val PrimaryPill = Color(0xFFFFFFFF)
    val PrimaryPillText = Color(0xFF09090B)
    val Danger = Color(0xFFFF5252)
    val DangerContainer = Color(0xFF331418)
}

private val GrokDarkColorScheme = darkColorScheme(
    primary = AikoGrokPalette.PrimaryPill,
    onPrimary = AikoGrokPalette.PrimaryPillText,
    primaryContainer = Color(0xFF23232C),
    onPrimaryContainer = AikoGrokPalette.TextPrimary,
    secondary = Color(0xFFC4C4D0),
    onSecondary = Color(0xFF0E0E12),
    secondaryContainer = Color(0xFF1B1B22),
    onSecondaryContainer = AikoGrokPalette.TextPrimary,
    background = AikoGrokPalette.Canvas,
    onBackground = AikoGrokPalette.TextPrimary,
    surface = AikoGrokPalette.Surface,
    onSurface = AikoGrokPalette.TextPrimary,
    surfaceVariant = AikoGrokPalette.SurfaceElevated,
    onSurfaceVariant = AikoGrokPalette.TextSecondary,
    surfaceContainerLowest = AikoGrokPalette.Canvas,
    surfaceContainerLow = AikoGrokPalette.Surface,
    surfaceContainer = AikoGrokPalette.SurfaceElevated,
    surfaceContainerHigh = AikoGrokPalette.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF282832),
    outline = AikoGrokPalette.Border,
    outlineVariant = AikoGrokPalette.Border,
    error = AikoGrokPalette.Danger,
    onError = Color(0xFF1A0507),
    errorContainer = AikoGrokPalette.DangerContainer,
    onErrorContainer = Color(0xFFFFB4AB),
)

@Composable
internal fun AikoGrokTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GrokDarkColorScheme,
        content = content,
    )
}
