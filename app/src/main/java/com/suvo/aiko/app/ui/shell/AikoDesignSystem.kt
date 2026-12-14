package com.suvo.aiko.app.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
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
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.app.ui.model.ThemeMode
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.infra.LiquidGlassPresets
import com.suvo.aiko.uikit.infra.LiquidGlassStyle
import com.suvo.aiko.uikit.infra.LocalScreenBackdrop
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

@Immutable
data class AikoColors(
    val isDark: Boolean,
    val style: AikoSurfaceStyle,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfacePill: Color,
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
                surface = Color(0xFF101720),
                surfaceElevated = Color(0xFF16202C),
                surfacePill = Color(0xFF1A2533),
                border = Color(0xFF283648),
                textPrimary = Color(0xFFF3F6FA),
                textSecondary = Color(0xFF8C9BB0),
                primaryCta = Color(0xFFFFFFFF),
                onPrimaryCta = Color(0xFF070B10),
                accent = Color(0xFF6CC4FF),
                accentContainer = Color(0xFF12283B),
                onAccentContainer = Color(0xFFB8E2FF),
                userBubble = Color(0xFF172736),
                onUserBubble = Color(0xFFF3F6FA),
                danger = Color(0xFFFF6B6B),
                dangerContainer = Color(0xFF341519),
                activeDockPill = Color(0xFF1C2B3B),
            )
            AikoSurfaceStyle.Material -> AikoColors(
                isDark = true,
                style = style,
                canvas = Color(0xFF0E1117),
                surface = Color(0xFF161B24),
                surfaceElevated = Color(0xFF1E2531),
                surfacePill = Color(0xFF242D3B),
                border = Color(0xFF2C3647),
                textPrimary = Color(0xFFF4F6FA),
                textSecondary = Color(0xFF98A2B3),
                primaryCta = Color(0xFF8AB4F8),
                onPrimaryCta = Color(0xFF0B1526),
                accent = Color(0xFF8AB4F8),
                accentContainer = Color(0xFF1A2A42),
                onAccentContainer = Color(0xFFD2E3FC),
                userBubble = Color(0xFF1F2A3C),
                onUserBubble = Color(0xFFF4F6FA),
                danger = Color(0xFFFF6B6B),
                dangerContainer = Color(0xFF37161B),
                activeDockPill = Color(0xFF222E40),
            )
            AikoSurfaceStyle.FlatMinimal -> AikoColors(
                isDark = true,
                style = style,
                canvas = Color(0xFF09090B),
                surface = Color(0xFF111114),
                surfaceElevated = Color(0xFF18181D),
                surfacePill = Color(0xFF1C1C22),
                border = Color(0xFF272730),
                textPrimary = Color(0xFFF7F7FA),
                textSecondary = Color(0xFF9898A6),
                primaryCta = Color(0xFFFFFFFF),
                onPrimaryCta = Color(0xFF09090B),
                accent = Color(0xFF60A5FA),
                accentContainer = Color(0xFF152033),
                onAccentContainer = Color(0xFFBFDBFE),
                userBubble = Color(0xFF1D1D24),
                onUserBubble = Color(0xFFF7F7FA),
                danger = Color(0xFFFF5252),
                dangerContainer = Color(0xFF331418),
                activeDockPill = Color(0xFF1F1F26),
            )
        }
    } else {
        when (style) {
            AikoSurfaceStyle.LiquidGlass -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFF4F6FA),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFF7F9FC),
                surfacePill = Color(0xFFEAF0F7),
                border = Color(0xFFD8E1EC),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF64748B),
                primaryCta = Color(0xFF0F172A),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF0284C7),
                accentContainer = Color(0xFFE0F2FE),
                onAccentContainer = Color(0xFF0369A1),
                userBubble = Color(0xFFE6F0FA),
                onUserBubble = Color(0xFF0F172A),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFE3ECF6),
            )
            AikoSurfaceStyle.Material -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFF6F7FB),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFEEF1F8),
                surfacePill = Color(0xFFE6EAF5),
                border = Color(0xFFD9DFEE),
                textPrimary = Color(0xFF111827),
                textSecondary = Color(0xFF5F6B7E),
                primaryCta = Color(0xFF1D4ED8),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF2563EB),
                accentContainer = Color(0xFFDBEAFE),
                onAccentContainer = Color(0xFF1E40AF),
                userBubble = Color(0xFFE4ECFF),
                onUserBubble = Color(0xFF111827),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFDFE7FA),
            )
            AikoSurfaceStyle.FlatMinimal -> AikoColors(
                isDark = false,
                style = style,
                canvas = Color(0xFFFAFAFA),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFF3F3F5),
                surfacePill = Color(0xFFF0F0F2),
                border = Color(0xFFE5E5EA),
                textPrimary = Color(0xFF111114),
                textSecondary = Color(0xFF686873),
                primaryCta = Color(0xFF111114),
                onPrimaryCta = Color(0xFFFFFFFF),
                accent = Color(0xFF0284C7),
                accentContainer = Color(0xFFE0F4FE),
                onAccentContainer = Color(0xFF0369A1),
                userBubble = Color(0xFFF0F0F3),
                onUserBubble = Color(0xFF111114),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                activeDockPill = Color(0xFFECECEF),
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
            surfaceVariant = c.surfaceElevated,
            onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.canvas,
            surfaceContainerLow = c.surface,
            surfaceContainer = c.surfaceElevated,
            surfaceContainerHigh = c.surfacePill,
            surfaceContainerHighest = c.activeDockPill,
            outline = c.border,
            outlineVariant = c.border,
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
            surfaceVariant = c.surfaceElevated,
            onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.surface,
            surfaceContainerLow = c.canvas,
            surfaceContainer = c.surfaceElevated,
            surfaceContainerHigh = c.surfacePill,
            surfaceContainerHighest = c.activeDockPill,
            outline = c.border,
            outlineVariant = c.border,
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
    size: Dp = 36.dp,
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
fun AikoAdaptiveSurface(
    modifier: Modifier = Modifier,
    shape: Shape = G2CardShape(24.dp),
    glassStyle: LiquidGlassStyle = LiquidGlassPresets.Button,
    onClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val colorScheme = MaterialTheme.colorScheme
    val backdrop: Backdrop = LocalScreenBackdrop.current ?: remember { emptyBackdrop() }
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

    when (colors.style) {
        AikoSurfaceStyle.LiquidGlass -> {
            val surfaceTint = containerColor?.copy(alpha = if (colors.isDark) 0.58f else 0.72f)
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
                        width = 0.75.dp,
                        color = (borderColor ?: colors.border).copy(alpha = if (colors.isDark) 0.55f else 0.65f),
                        shape = shape,
                    )
                    .clip(shape)
                    .then(clickMod),
                content = content,
            )
        }

        AikoSurfaceStyle.Material -> {
            val fill = containerColor ?: colors.surfaceElevated
            val shadowElev = if (colors.isDark) 2.dp else 4.dp
            Box(
                modifier = modifier
                    .shadow(elevation = shadowElev, shape = shape, clip = false)
                    .clip(shape)
                    .background(fill)
                    .border(
                        width = 0.5.dp,
                        color = (borderColor ?: colors.border).copy(alpha = 0.45f),
                        shape = shape,
                    )
                    .then(clickMod),
                content = content,
            )
        }

        AikoSurfaceStyle.FlatMinimal -> {
            val fill = containerColor ?: colors.surface
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(fill)
                    .border(
                        width = 0.8.dp,
                        color = borderColor ?: colors.border,
                        shape = shape,
                    )
                    .then(clickMod),
                content = content,
            )
        }
    }
}

@Composable
fun AikoCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconTint: Color = AikoThemeTokens.colors.textPrimary,
    containerColor: Color? = null,
) {
    AikoAdaptiveSurface(
        modifier = modifier.size(size),
        shape = CircleShape,
        glassStyle = LiquidGlassPresets.Button,
        containerColor = containerColor,
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(20.dp)
                .align(Alignment.Center),
        )
    }
}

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
            .padding(horizontal = 16.dp, vertical = 10.dp),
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

@Composable
fun AikoBottomDock(
    items: List<AikoDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AikoThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        AikoAdaptiveSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = G2CapsuleShape(),
            glassStyle = LiquidGlassPresets.ComposerBar,
            containerColor = if (colors.style == AikoSurfaceStyle.FlatMinimal) colors.surface else null,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) colors.activeDockPill else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dockPill",
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dockIcon",
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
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
                            modifier = Modifier.size(22.dp),
                        )
                    }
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

    AikoAdaptiveSurface(
        modifier = modifier.fillMaxWidth(),
        shape = G2CardShape(22.dp),
        glassStyle = LiquidGlassPresets.ComposerBar,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Appearance & Surface Engine",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )

            // Day / Night / System segmented pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2CapsuleShape())
                    .background(colors.surfacePill.copy(alpha = 0.65f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val modes = listOf(
                    ThemeMode.Light to "Day",
                    ThemeMode.Dark to "Night",
                    ThemeMode.System to "Auto",
                )
                modes.forEach { (mode, label) ->
                    val selected = prefs.mode == mode
                    SegmentedChoiceChip(
                        label = label,
                        selected = selected,
                        onClick = { scope.launch { ThemeController.setMode(mode) } },
                    )
                }
            }

            // Liquid Glass | Material | Flat Minimal segmented pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2CapsuleShape())
                    .background(colors.surfacePill.copy(alpha = 0.65f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AikoSurfaceStyle.entries.forEach { surfaceStyle ->
                    val selected = currentStyle == surfaceStyle
                    SegmentedChoiceChip(
                        label = surfaceStyle.label,
                        selected = selected,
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
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "segBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryCta else colors.textSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "segFg",
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .height(36.dp)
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
            style = MaterialTheme.typography.labelMedium,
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
    val fill = if (highlighted) colors.accentContainer else null
    val contentTint = if (highlighted) colors.onAccentContainer else colors.textPrimary
    AikoAdaptiveSurface(
        modifier = modifier,
        shape = G2CapsuleShape(),
        glassStyle = LiquidGlassPresets.Button,
        containerColor = fill,
        borderColor = if (highlighted) colors.accent.copy(alpha = 0.35f) else null,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) colors.accent else colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = contentTint,
            )
        }
    }
}
