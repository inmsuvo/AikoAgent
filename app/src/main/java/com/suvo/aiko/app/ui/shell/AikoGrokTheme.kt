package com.suvo.aiko.app.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AikoGrokPalette {
    val Canvas: Color @Composable get() = AikoThemeTokens.colors.canvas
    val Surface: Color @Composable get() = AikoThemeTokens.colors.surface
    val SurfaceElevated: Color @Composable get() = AikoThemeTokens.colors.surfaceElevated
    val SurfaceHigh: Color @Composable get() = AikoThemeTokens.colors.surfacePill
    val Border: Color @Composable get() = AikoThemeTokens.colors.border
    val TextPrimary: Color @Composable get() = AikoThemeTokens.colors.textPrimary
    val TextSecondary: Color @Composable get() = AikoThemeTokens.colors.textSecondary
    val PrimaryPill: Color @Composable get() = AikoThemeTokens.colors.primaryCta
    val PrimaryPillText: Color @Composable get() = AikoThemeTokens.colors.onPrimaryCta
    val Danger: Color @Composable get() = AikoThemeTokens.colors.danger
    val DangerContainer: Color @Composable get() = AikoThemeTokens.colors.dangerContainer
}

@Composable
internal fun AikoGrokTheme(content: @Composable () -> Unit) {
    AikoTheme(content = content)
}
