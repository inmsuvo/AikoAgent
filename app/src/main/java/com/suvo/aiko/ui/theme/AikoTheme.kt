package com.suvo.aiko.ui.theme

import android.os.Build

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.core.AikoModels.ThemeMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.suvo.aiko.core.AikoModels.UiStyle

data class AikoPalette(
    val isDark: Boolean,
    val style: UiStyle,
    val canvas: Color,
    val surface: Color,
    val surfacePill: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentContainer: Color,
    val primaryCta: Color,
    val onPrimaryCta: Color,
    val danger: Color,
    val dangerContainer: Color,
    val success: Color,
)

private fun buildPalette(dark: Boolean, style: UiStyle): AikoPalette {
    val isGlass = style == UiStyle.LIQUID_GLASS
    val isFlat = style == UiStyle.FLAT_MINIMAL
    return if (dark) {
        AikoPalette(
            isDark = true,
            style = style,
            canvas = Color(0xFF09090B),
            surface = when {
                isGlass -> Color(0xCC16181F)
                isFlat -> Color(0xFF0E1015)
                else -> Color(0xFF14171F)
            },
            surfacePill = when {
                isGlass -> Color(0xB81E222D)
                isFlat -> Color(0xFF16181F)
                else -> Color(0xFF1D2230)
            },
            glassBorderTop = if (isGlass) Color(0x4DFFFFFF) else Color(0x18FFFFFF),
            glassBorderBottom = if (isGlass) Color(0x14FFFFFF) else Color(0x0AFFFFFF),
            hairline = Color(0xFF1F2430),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            accent = Color(0xFF60A5FA),
            accentContainer = Color(0xFF17253D),
            primaryCta = Color(0xFFFFFFFF),
            onPrimaryCta = Color(0xFF09090B),
            danger = Color(0xFFF87171),
            dangerContainer = Color(0xFF3A1A1D),
            success = Color(0xFF4ADE80),
        )
    } else {
        AikoPalette(
            isDark = false,
            style = style,
            canvas = Color(0xFFFFFFFF),
            surface = when {
                isGlass -> Color(0xD9FFFFFF)
                isFlat -> Color(0xFFFFFFFF)
                else -> Color(0xFFF3F5F9)
            },
            surfacePill = when {
                isGlass -> Color(0xCCEEF2F8)
                isFlat -> Color(0xFFF1F3F7)
                else -> Color(0xFFE8ECF4)
            },
            glassBorderTop = if (isGlass) Color(0xCCFFFFFF) else Color(0x14000000),
            glassBorderBottom = if (isGlass) Color(0x22000000) else Color(0x0A000000),
            hairline = Color(0xFFE5E8EF),
            textPrimary = Color(0xFF09090B),
            textSecondary = Color(0xFF64748B),
            accent = Color(0xFF2563EB),
            accentContainer = Color(0xFFE0ECFF),
            primaryCta = Color(0xFF09090B),
            onPrimaryCta = Color(0xFFFFFFFF),
            danger = Color(0xFFDC2626),
            dangerContainer = Color(0xFFFEE2E2),
            success = Color(0xFF16A34A),
        )
    }
}

val LocalAikoPalette = staticCompositionLocalOf { buildPalette(true, UiStyle.LIQUID_GLASS) }

@Composable
fun AikoTheme(
    mode: ThemeMode,
    style: UiStyle = UiStyle.LIQUID_GLASS,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = remember(dark, style) { buildPalette(dark, style) }
    val m3Colors = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    }
    CompositionLocalProvider(LocalAikoPalette provides palette) {
        MaterialTheme(colorScheme = m3Colors, content = content)
    }
}

fun Modifier.aikoGlassChrome(
    shape: RoundedCornerShape,
    c: AikoPalette,
    backdrop: Backdrop? = null,
): Modifier {
    if (c.style == UiStyle.LIQUID_GLASS && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return this
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(10f.dp.toPx())
                    lens(10f.dp.toPx(), 20f.dp.toPx())
                },
                onDrawSurface = {
                    drawRect(c.surface.copy(alpha = if (c.isDark) 0.56f else 0.62f))
                },
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                shape = shape,
            )
    }
    return if (c.style == UiStyle.LIQUID_GLASS) {
        this
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.surface.copy(alpha = if (c.isDark) 0.88f else 0.92f),
                        c.surfacePill.copy(alpha = if (c.isDark) 0.78f else 0.84f),
                    )
                )
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                shape = shape,
            )
    } else if (c.style == UiStyle.MATERIAL) {
        this.clip(shape).background(c.surface)
    } else {
        this.clip(shape).background(c.surface).border(0.75.dp, c.hairline, shape)
    }
}

fun Modifier.springSquish(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.93f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "springSquish",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun AikoOrbitalMark(size: Dp = 36.dp) {
    val c = LocalAikoPalette.current
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val aPath = Path().apply {
            moveTo(w * 0.28f, h * 0.78f)
            lineTo(w * 0.50f, h * 0.20f)
            lineTo(w * 0.72f, h * 0.78f)
        }
        drawPath(
            path = aPath,
            color = c.textPrimary,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val slash = Path().apply {
            moveTo(w * 0.22f, h * 0.62f)
            cubicTo(w * 0.40f, h * 0.46f, w * 0.64f, h * 0.42f, w * 0.82f, h * 0.39f)
        }
        drawPath(
            path = slash,
            color = c.accent,
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun AikoAppearanceControls(
    themeMode: ThemeMode,
    uiStyle: UiStyle,
    onThemeChange: (ThemeMode) -> Unit,
    onStyleChange: (UiStyle) -> Unit,
) {
    val c = LocalAikoPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Theme", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemeMode.entries.forEach { mode ->
                val sel = themeMode == mode
                AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { onThemeChange(mode) }) {
                    Text(
                        when (mode) {
                            ThemeMode.LIGHT -> "Day"
                            ThemeMode.DARK -> "Night"
                            ThemeMode.SYSTEM -> "Auto"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sel) c.onPrimaryCta else c.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        Text("Surface Style", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UiStyle.entries.forEach { st ->
                val sel = uiStyle == st
                AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { onStyleChange(st) }) {
                    Text(
                        when (st) {
                            UiStyle.LIQUID_GLASS -> "Liquid Glass"
                            UiStyle.MATERIAL -> "Material"
                            UiStyle.FLAT_MINIMAL -> "Flat Minimal"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sel) c.onPrimaryCta else c.textPrimary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AikoTopBar(
    left: (@Composable () -> Unit)? = null,
    center: @Composable () -> Unit,
    right: (@Composable () -> Unit)? = null,
) {
    val c = LocalAikoPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.canvas)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(modifier = Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.CenterStart) { left?.invoke() }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { center() }
        Box(modifier = Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.CenterEnd) { right?.invoke() }
    }
}

@Composable
fun AikoCircleIconBtn(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = LocalAikoPalette.current.textPrimary,
    bg: Color = LocalAikoPalette.current.surfacePill,
    size: Dp = 38.dp,
) {
    val c = LocalAikoPalette.current
    val inter = remember { MutableInteractionSource() }
    val shape = CircleShape
    val borderMod = if (c.style == UiStyle.LIQUID_GLASS) {
        Modifier.border(0.75.dp, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
    } else Modifier
    Box(
        modifier = Modifier
            .size(size)
            .springSquish(inter, 0.89f)
            .clip(shape)
            .background(bg)
            .then(borderMod)
            .clickable(interactionSource = inter, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun AikoPill(
    modifier: Modifier = Modifier,
    bg: Color = LocalAikoPalette.current.surfacePill,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val c = LocalAikoPalette.current
    val inter = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(999.dp)
    val clickMod = if (onClick != null) {
        Modifier.springSquish(inter, 0.94f).clickable(interactionSource = inter, indication = null, onClick = onClick)
    } else Modifier
    val borderMod = if (c.style == UiStyle.LIQUID_GLASS) {
        Modifier.border(0.75.dp, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
    } else Modifier
    Row(
        modifier = modifier.clip(shape).background(bg).then(borderMod).then(clickMod),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun AikoDivider() {
    HorizontalDivider(color = LocalAikoPalette.current.hairline, thickness = 0.75.dp)
}

data class DockItem(val label: String, val icon: ImageVector)

@Composable
fun AikoBottomDock(
    items: List<DockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop? = null,
) {
    val c = LocalAikoPalette.current
    val dockShape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aikoGlassChrome(dockShape, c, backdrop)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, item ->
                val selected = idx == selectedIndex
                val inter = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .springSquish(inter, 0.91f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) c.surfacePill else Color.Transparent)
                        .clickable(interactionSource = inter, indication = null) { onSelect(idx) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) c.textPrimary else c.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        if (selected) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
