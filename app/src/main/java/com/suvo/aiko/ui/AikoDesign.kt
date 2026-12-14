package com.suvo.aiko.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AikoDesign {
    val BgCanvas = Color(0xFF0A0C0F)
    val BgSurface = Color(0xFF12151B)
    val BgElevated = Color(0xFF1A1F28)
    val BorderSubtle = Color(0xFF252B36)

    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFF9AA4B2)
    val TextMuted = Color(0xFF687385)

    val AccentPrimary = Color(0xFF5B9BFF)
    val AccentOk = Color(0xFF34D399)
    val AccentWarn = Color(0xFFFBBF24)
    val AccentDanger = Color(0xFFF87171)

    val SpaceXs = 6.dp
    val SpaceSm = 10.dp
    val SpaceMd = 16.dp
    val SpaceLg = 22.dp

    val RadiusSm = 10.dp
    val RadiusMd = 16.dp
    val RadiusLg = 22.dp
    val RadiusPill = 999.dp

    val TopBarHeight = 58.dp
    val ButtonHeight = 44.dp

    val ColorScheme = darkColorScheme(
        primary = AccentPrimary,
        onPrimary = Color(0xFF07111F),
        background = BgCanvas,
        onBackground = TextPrimary,
        surface = BgSurface,
        onSurface = TextPrimary,
        surfaceVariant = BgElevated,
        onSurfaceVariant = TextSecondary,
        outline = BorderSubtle,
        error = AccentDanger
    )

    val TypographySpec = Typography(
        headlineSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            letterSpacing = (-0.3).sp,
            color = TextPrimary
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = TextPrimary
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            color = TextPrimary
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = TextSecondary
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = TextMuted
        )
    )
}

@Composable
fun AikoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AikoDesign.ColorScheme,
        typography = AikoDesign.TypographySpec,
        content = content
    )
}
