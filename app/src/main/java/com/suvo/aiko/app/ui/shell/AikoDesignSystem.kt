package com.suvo.aiko.app.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.app.ui.model.ThemeMode
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.infra.LiquidGlassStyle
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.motion.springSquish
import kotlinx.coroutines.launch

enum class AikoSurfaceStyle(val label: String, val themeStyle: ThemeStyle) {
    LiquidGlass("Liquid Glass", ThemeStyle.LiquidGlass),
    Material("Material", ThemeStyle.Material3Expressive),
    FlatMinimal("Flat Minimal", ThemeStyle.Material3);

    companion object {
        fun fromThemeStyle(style: ThemeStyle): AikoSurfaceStyle = when (style) {
            ThemeStyle.LiquidGlass -> LiquidGlass
            ThemeStyle.Material3Expressive -> Material
            ThemeStyle.Material3 -> FlatMinimal
        }
    }
}

/**
 * Fast, 60fps-safe Liquid Glass preset: real backdrop blur + subtle refraction
 * without heavy multi-pass chromatic aberration or depth shadow stalls.
 */
val AikoFastLiquidGlass = LiquidGlassStyle(
    blurRadius = { isDark -> if (isDark) 6.dp else 8.dp },
    refractionHeight = 3.dp,
    refractionAmount = { it.height * 0.25f },
    depthEffect = false,
    chromaticAberration = false,
    vibrancy = false,
    surfaceColor = { isDark, colorScheme ->
        colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.78f else 0.74f)
    },
    highlightAlpha = { isDark -> if (isDark) 0.28f else 0.16f },
    shadowRadius = 4.dp,
    shadowColor = { isDark -> Color.Black.copy(if (isDark) 0.08f else 0.10f) },
)

@Immutable
data class AikoColors(
    val isDark: Boolean,
    val style: AikoSurfaceStyle,
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val surfacePill: Color,
    val divider: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primaryCta: Color,
    val onPrimaryCta: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val userBubble: Color,
    val onUserBubble: Color,
    val danger: Color,
    val dangerContainer: Color,
    val activeDockPill: Color,
)

private fun buildAikoColors(isDark: Boolean, style: AikoSurfaceStyle): AikoColors {
    return if (isDark) {
        when (style) {
            AikoSurfaceStyle.LiquidGlass -> AikoColors(
                isDark = true,
                style = style,
                canvas = Color(0xFF070B10),
                surface = Color(0xFF0E141C),
                surfaceSubtle = Color(0xFF121A24),
                surfacePill = Color(0xFF17222E),
                divider = Color(0xFF1A2430),
                border = Color(0xFF253344),
                textPrimary = Color(0xFFF3F6FA),
                textSecondary = Color(0xFF8B9AB0),
                primaryCta = Color(0xFFFFFFFF),
                onPrimaryCta = Color(0xFF070B10),
                accent = Color(0xFF6CC4FF),
                accentContainer = Color(0xFF112638),
                onAccentContainer = Color(0xFFB8E2FF),
                userBubble = Color(0xFF162635),
                onUserBubble = Color(0xFFF3F6FA),
                danger = Color(0xFFFF6B6B),
                dangerContainer = Color(0xFF311418),
                activeDockPill = Color(0xFF1B2A3A),
            )
            AikoSurfaceStyle.Material -> AikoColors(
                isDark = true,
                style = style,
                canvas = Color(0xFF0E1117),
                surface = Color(0xFF141922),
                surfaceSubtle = Color(0xFF19202B),
                surfacePill = Color(0xFF202938),
                divider = Color(0xFF1F2735),
                border = Color(0xFF2B3547),
                textPrimary = Color(0xFFF4F6FA),
                textSecondary = Color(0xFF96A1B3),
                primaryCta = Color(0xFF8AB4F8),
                onPrimaryCta = Color(0xFF0B1526),
                accent = Color(0xFF8AB4F8),
                accentContainer = Color(0xFF1A2A42),
                onAccentContainer = Color(0xFFD2E3FC),
                userBubble = Color(0xFF1E293B),
                onUserBubble = Color(0xFFF4F6FA),
                danger = Color(0xFFFF6B6B),
                dangerContainer = Color(0xFF35151A),
                activeDockPill = Color(0xFF212D40),
            )
            AikoSurfaceStyle.FlatMinimal -> AikoColors(
                isDark = true,
                style = style,
                canvas = Color(0xFF09090B),
                surface = Color(0xFF101013),
                surfaceSubtle = Color(0xFF15151A),
                surfacePill = Color(0xFF1B1B21),
                divider = Color(0xFF1D1D24),
                border = Color(0xFF272730),
                textPrimary = Color(0xFFF7F7FA),
                textSecondary = Color(0xFF9595A3),
                primaryCta = Color(0xFFFFFFFF),
                onPrimaryCta = Color(0xFF09090B),
                accent = Color(0xFF60A5FA),
                accentContainer = Color(0xFF152033),
                onAccentContainer = Color(0xFFBFDBFE),
                userBubble = Color(0xFF1C1C23),
                onUserBubble = Color(0xFFF7F7FA),
                danger = Color(0xFFFF5252),
                dangerContainer = Color(0xFF301317),
                activeDockPill = Color(0xFF1F1F26),
            )
        }
    } else {
        when (style) {
            AikoSurfaceStyle.LiquidGlass -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFF8FAFC),
                surface = Color(0xFFFFFFFF),
                surfaceSubtle = Color(0xFFF1F5F9),
                surfacePill = Color(0xFFEDF2F7),
                divider = Color(0xFFE6ECF3),
                border = Color(0xFFD9E2EC),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF64748B),
                primaryCta = Color(0xFF0F172A),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF0284C7),
                accentContainer = Color(0xFFE0F2FE),
                onAccentContainer = Color(0xFF0369A1),
                userBubble = Color(0xFFE8F1FA),
                onUserBubble = Color(0xFF0F172A),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFE5EEF7),
            )
            AikoSurfaceStyle.Material -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFFAFBFD),
                surface = Color(0xFFFFFFFF),
                surfaceSubtle = Color(0xFFF1F4FA),
                surfacePill = Color(0xFFE8EEF8),
                divider = Color(0xFFE4E9F4),
                border = Color(0xFFD8E0F0),
                textPrimary = Color(0xFF111827),
                textSecondary = Color(0xFF5F6B7E),
                primaryCta = Color(0xFF1D4ED8),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF2563EB),
                accentContainer = Color(0xFFDBEAFE),
                onAccentContainer = Color(0xFF1E40AF),
                userBubble = Color(0xFFE6EEFF),
                onUserBubble = Color(0xFF111827),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFE1E9FA),
            )
            AikoSurfaceStyle.FlatMinimal -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFFFFFFF),
                surface = Color(0xFFFFFFFF),
                surfaceSubtle = Color(0xFFF5F5F7),
                surfacePill = Color(0xFFF1F1F4),
                divider = Color(0xFFECECF0),
                border = Color(0xFFE4E4E9),
                textPrimary = Color(0xFF111114),
                textSecondary = Color(0xFF686873),
                primaryCta = Color(0xFF111114),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF0284C7),
                accentContainer = Color(0xFFE0F4FE),
                onAccentContainer = Color(0xFF0369A1),
                userBubble = Color(0xFFF2F2F5),
                onUserBubble = Color(0xFF111114),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFEEEEF1),
            )
        }
    }
}

private fun buildMaterialColorScheme(c: AikoColors): ColorScheme {
    return if (c.isDark) {
        darkColorScheme(
            primary = c.primaryCta,
            onPrimary = c.onPrimaryCta,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onAccentContainer,
            secondary = c.accent,
            onSecondary = c.onPrimaryCta,
            secondaryContainer = c.surfacePill,
            onSecondaryContainer = c.textPrimary,
            background = c.canvas,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceSubtle,
            onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.canvas,
            surfaceContainerLow = c.surface,
            surfaceContainer = c.surfaceSubtle,
            surfaceContainerHigh = c.surfacePill,
            surfaceContainerHighest = c.activeDockPill,
            outline = c.border,
            outlineVariant = c.divider,
            error = c.danger,
            onError = Color.White,
            errorContainer = c.dangerContainer,
            onErrorContainer = c.danger,
        )
    } else {
        lightColorScheme(
            primary = c.primaryCta,
            onPrimary = c.onPrimaryCta,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onAccentContainer,
            secondary = c.accent,
            onSecondary = Color.White,
            secondaryContainer = c.surfacePill,
            onSecondaryContainer = c.textPrimary,
            background = c.canvas,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceSubtle,
            onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.surface,
            surfaceContainerLow = c.canvas,
            surfaceContainer = c.surfaceSubtle,
            surfaceContainerHigh = c.surfacePill,
            surfaceContainerHighest = c.activeDockPill,
            outline = c.border,
            outlineVariant = c.divider,
            error = c.danger,
            onError = Color.White,
            errorContainer = c.dangerContainer,
            onErrorContainer = c.danger,
        )
    }
}

val LocalAikoColors = staticCompositionLocalOf {
    buildAikoColors(isDark = true, style = AikoSurfaceStyle.LiquidGlass)
}

object AikoThemeTokens {
    val colors: AikoColors
        @Composable get() = LocalAikoColors.current
}

@Composable
fun AikoTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val prefs = ThemeController.prefs
    val isDark = prefs.resolveDarkTheme(systemDark)
    val style = AikoSurfaceStyle.fromThemeStyle(prefs.themeStyle)
    val aikoColors = remember(isDark, style) { buildAikoColors(isDark, style) }
    val materialScheme = remember(aikoColors) { buildMaterialColorScheme(aikoColors) }

    CompositionLocalProvider(LocalAikoColors provides aikoColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content,
        )
    }
}

@Composable
fun AikoOrbitalMark(
    size: Dp = 34.dp,
    tint: Color = AikoThemeTokens.colors.textPrimary,
    accent: Color = AikoThemeTokens.colors.accent,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeMain = w * 0.088f
        val strokeRing = w * 0.055f

        val aPath = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.22f, h * 0.84f)
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.84f)
        }
        drawPath(
            path = aPath,
            color = tint,
            style = Stroke(width = strokeMain, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val sweepPath = Path().apply {
            moveTo(w * 0.14f, h * 0.64f)
            quadraticTo(w * 0.50f, h * 0.44f, w * 0.86f, h * 0.54f)
        }
        drawPath(
            path = sweepPath,
            color = accent,
            style = Stroke(width = strokeRing, cap = StrokeCap.Round),
        )

        drawCircle(
            color = accent,
            radius = w * 0.065f,
            center = Offset(w * 0.83f, h * 0.30f),
        )
    }
}

@Composable
fun AikoChromeSurface(
    modifier: Modifier = Modifier,
    shape: Shape = G2CardShape(22.dp),
    backdrop: Backdrop? = null,
    glassStyle: LiquidGlassStyle = AikoFastLiquidGlass,
    onClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .springSquish(interactionSource = interactionSource, targetScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    if (colors.style == AikoSurfaceStyle.LiquidGlass && backdrop != null) {
        val surfaceTint = containerColor?.copy(alpha = if (colors.isDark) 0.62f else 0.74f)
            ?: glassStyle.surfaceColor(colors.isDark, colorScheme)
        Box(
            modifier = modifier
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = { glassStyle.applyEffects(this, colors.isDark) },
                    highlight = { glassStyle.highlight(colors.isDark) },
                    shadow = { glassStyle.shadow(colors.isDark) },
                    onDrawSurface = { drawRect(surfaceTint) },
                )
                .border(
                    width = 0.6.dp,
                    color = (borderColor ?: colors.border).copy(alpha = 0.55f),
                    shape = shape,
                )
                .clip(shape)
                .then(clickMod),
            content = content,
        )
    } else {
        val fill = containerColor ?: when (colors.style) {
            AikoSurfaceStyle.LiquidGlass -> colors.surfacePill.copy(alpha = 0.88f)
            AikoSurfaceStyle.Material -> colors.surfacePill
            AikoSurfaceStyle.FlatMinimal -> colors.surface
        }
        val strokeColor = borderColor ?: colors.border.copy(
            alpha = if (colors.style == AikoSurfaceStyle.Material) 0.35f else 0.80f,
        )
        Box(
            modifier = modifier
                .clip(shape)
                .background(fill)
                .border(width = 0.7.dp, color = strokeColor, shape = shape)
                .then(clickMod),
            content = content,
        )
    }
}

@Composable
fun AikoLightPill(
    modifier: Modifier = Modifier,
    shape: Shape = G2CapsuleShape(),
    onClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .springSquish(interactionSource = interactionSource, targetScale = 0.96f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    val fill = containerColor ?: colors.surfacePill
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .then(
                if (borderColor != null) Modifier.border(0.6.dp, borderColor, shape)
                else Modifier,
            )
            .then(clickMod),
        content = content,
    )
}

@Composable
fun AikoHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 0.6.dp,
        color = AikoThemeTokens.colors.divider,
    )
}

@Composable
fun AikoCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    size: Dp = 38.dp,
    iconTint: Color = AikoThemeTokens.colors.textPrimary,
    containerColor: Color? = null,
) {
    AikoChromeSurface(
        modifier = modifier.size(size),
        shape = CircleShape,
        backdrop = backdrop,
        glassStyle = AikoFastLiquidGlass,
        containerColor = containerColor,
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(18.dp)
                .align(Alignment.Center),
        )
    }
}

/**
 * Compact top bar designed to sit cleanly at the top of a Column (zero overlap with content!).
 */
@Composable
fun AikoFloatingTopBar(
    modifier: Modifier = Modifier,
    left: @Composable () -> Unit = {},
    center: @Composable () -> Unit = {},
    right: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            left()
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            center()
        }
        Box(contentAlignment = Alignment.CenterEnd) {
            right()
        }
    }
}

data class AikoDockItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * Compact 4-icon minimal bottom dock sitting cleanly below content in a Column (zero overlap!).
 */
@Composable
fun AikoBottomDock(
    items: List<AikoDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .navigationBarsPadding(),
    ) {
        AikoHairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val pillColor by animateColorAsState(
                    targetValue = if (selected) colors.activeDockPill else Color.Transparent,
                    animationSpec = tween(140),
                    label = "dockPill",
                )
                val iconColor by animateColorAsState(
                    targetValue = if (selected) colors.textPrimary else colors.textSecondary,
                    animationSpec = tween(140),
                    label = "dockIcon",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .padding(horizontal = 6.dp)
                        .springSquish(interactionSource = interactionSource, targetScale = 0.90f)
                        .clip(G2CapsuleShape())
                        .background(pillColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AikoAppearanceSwitcher(
    modifier: Modifier = Modifier,
) {
    val colors = AikoThemeTokens.colors
    val prefs = ThemeController.prefs
    val currentStyle = AikoSurfaceStyle.fromThemeStyle(prefs.themeStyle)
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Appearance",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2CapsuleShape())
                .background(colors.surfacePill)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf(
                ThemeMode.Light to "Day",
                ThemeMode.Dark to "Night",
                ThemeMode.System to "Auto",
            ).forEach { (mode, label) ->
                SegmentedChoiceChip(
                    label = label,
                    selected = prefs.mode == mode,
                    onClick = { scope.launch { ThemeController.setMode(mode) } },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2CapsuleShape())
                .background(colors.surfacePill)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AikoSurfaceStyle.entries.forEach { surfaceStyle ->
                SegmentedChoiceChip(
                    label = surfaceStyle.label,
                    selected = currentStyle == surfaceStyle,
                    onClick = {
                        scope.launch {
                            ThemeController.setUnifiedThemeStyle(surfaceStyle.themeStyle)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RowScope.SegmentedChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primaryCta else Color.Transparent,
        animationSpec = tween(140),
        label = "segBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryCta else colors.textSecondary,
        animationSpec = tween(140),
        label = "segFg",
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .height(32.dp)
            .springSquish(interactionSource = interactionSource, targetScale = 0.94f)
            .clip(G2CapsuleShape())
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AikoQuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = AikoThemeTokens.colors
    val fill = if (highlighted) colors.accentContainer else colors.surfacePill
    val contentTint = if (highlighted) colors.onAccentContainer else colors.textPrimary
    AikoLightPill(
        modifier = modifier,
        shape = G2CapsuleShape(),
        containerColor = fill,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) colors.accent else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Medium,
                color = contentTint,
            )
        }
    }
}
