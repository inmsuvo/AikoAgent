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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.suvo.aiko.core.AikoModels.ThemeMode
import com.suvo.aiko.core.AikoModels.UiStyle

data class AikoPalette(
    val isDark: Boolean,
    val style: UiStyle,
    val canvas: Color,
    val ambientTop: Color,
    val ambientMid: Color,
    val ambientBottom: Color,
    val surface: Color,
    val surfaceElevated: Color,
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
    val cardRadius: Dp,
    val pillRadius: Dp,
)

private fun buildPalette(dark: Boolean, style: UiStyle): AikoPalette {
    return when (style) {
        UiStyle.LIQUID_GLASS -> if (dark) {
            AikoPalette(
                isDark = true,
                style = style,
                canvas = Color(0xFF070A12),
                ambientTop = Color(0xFF0E172E),
                ambientMid = Color(0xFF090C18),
                ambientBottom = Color(0xFF111024),
                surface = Color(0xB3161C2E),
                surfaceElevated = Color(0xEC161C2E),
                surfacePill = Color(0xB3222B45),
                glassBorderTop = Color(0x66FFFFFF),
                glassBorderBottom = Color(0x1CFFFFFF),
                hairline = Color(0x28FFFFFF),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFF9FB0CC),
                accent = Color(0xFF60A5FA),
                accentContainer = Color(0xFF1B2E52),
                primaryCta = Color(0xFFFFFFFF),
                onPrimaryCta = Color(0xFF070A12),
                danger = Color(0xFFF87171),
                dangerContainer = Color(0xFF3A1A1D),
                success = Color(0xFF4ADE80),
                cardRadius = 22.dp,
                pillRadius = 999.dp,
            )
        } else {
            AikoPalette(
                isDark = false,
                style = style,
                canvas = Color(0xFFECF2FB),
                ambientTop = Color(0xFFDFEAFD),
                ambientMid = Color(0xFFF1ECF9),
                ambientBottom = Color(0xFFE3F2FD),
                surface = Color(0xB8FFFFFF),
                surfaceElevated = Color(0xF5F7FAFF),
                surfacePill = Color(0xB8E3EBF8),
                glassBorderTop = Color(0xF5FFFFFF),
                glassBorderBottom = Color(0x2B0F172A),
                hairline = Color(0x220F172A),
                textPrimary = Color(0xFF0B1220),
                textSecondary = Color(0xFF52627B),
                accent = Color(0xFF2563EB),
                accentContainer = Color(0xFFD6E6FF),
                primaryCta = Color(0xFF0B1220),
                onPrimaryCta = Color(0xFFFFFFFF),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                success = Color(0xFF16A34A),
                cardRadius = 22.dp,
                pillRadius = 999.dp,
            )
        }

        UiStyle.MATERIAL -> if (dark) {
            AikoPalette(
                isDark = true,
                style = style,
                canvas = Color(0xFF11131A),
                ambientTop = Color(0xFF11131A),
                ambientMid = Color(0xFF11131A),
                ambientBottom = Color(0xFF11131A),
                surface = Color(0xFF1B202C),
                surfaceElevated = Color(0xFF232938),
                surfacePill = Color(0xFF283044),
                glassBorderTop = Color(0x14FFFFFF),
                glassBorderBottom = Color(0x0AFFFFFF),
                hairline = Color(0xFF2C3448),
                textPrimary = Color(0xFFF1F5F9),
                textSecondary = Color(0xFF94A3B8),
                accent = Color(0xFF8AB4F8),
                accentContainer = Color(0xFF223354),
                primaryCta = Color(0xFF8AB4F8),
                onPrimaryCta = Color(0xFF0C1930),
                danger = Color(0xFFF28B82),
                dangerContainer = Color(0xFF421C1E),
                success = Color(0xFF81C995),
                cardRadius = 24.dp,
                pillRadius = 18.dp,
            )
        } else {
            AikoPalette(
                isDark = false,
                style = style,
                canvas = Color(0xFFF2F4F9),
                ambientTop = Color(0xFFF2F4F9),
                ambientMid = Color(0xFFF2F4F9),
                ambientBottom = Color(0xFFF2F4F9),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFFFFFFF),
                surfacePill = Color(0xFFE4E9F4),
                glassBorderTop = Color(0x14000000),
                glassBorderBottom = Color(0x0A000000),
                hairline = Color(0xFFDDE3EE),
                textPrimary = Color(0xFF121826),
                textSecondary = Color(0xFF5A657C),
                accent = Color(0xFF3B5BDB),
                accentContainer = Color(0xFFDCE4FF),
                primaryCta = Color(0xFF3B5BDB),
                onPrimaryCta = Color(0xFFFFFFFF),
                danger = Color(0xFFD93025),
                dangerContainer = Color(0xFFFCE8E6),
                success = Color(0xFF188038),
                cardRadius = 24.dp,
                pillRadius = 18.dp,
            )
        }

        UiStyle.FLAT_MINIMAL -> if (dark) {
            AikoPalette(
                isDark = true,
                style = style,
                canvas = Color(0xFF000000),
                ambientTop = Color(0xFF000000),
                ambientMid = Color(0xFF000000),
                ambientBottom = Color(0xFF000000),
                surface = Color(0xFF0A0A0C),
                surfaceElevated = Color(0xFF111114),
                surfacePill = Color(0xFF16161B),
                glassBorderTop = Color(0xFF27272A),
                glassBorderBottom = Color(0xFF27272A),
                hairline = Color(0xFF27272A),
                textPrimary = Color(0xFFFAFAFA),
                textSecondary = Color(0xFFA1A1AA),
                accent = Color(0xFFFAFAFA),
                accentContainer = Color(0xFF27272A),
                primaryCta = Color(0xFFFAFAFA),
                onPrimaryCta = Color(0xFF09090B),
                danger = Color(0xFFEF4444),
                dangerContainer = Color(0xFF2D1214),
                success = Color(0xFF22C55E),
                cardRadius = 10.dp,
                pillRadius = 8.dp,
            )
        } else {
            AikoPalette(
                isDark = false,
                style = style,
                canvas = Color(0xFFFFFFFF),
                ambientTop = Color(0xFFFFFFFF),
                ambientMid = Color(0xFFFFFFFF),
                ambientBottom = Color(0xFFFFFFFF),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFFFFFFF),
                surfacePill = Color(0xFFF4F4F5),
                glassBorderTop = Color(0xFFD4D4D8),
                glassBorderBottom = Color(0xFFD4D4D8),
                hairline = Color(0xFFD4D4D8),
                textPrimary = Color(0xFF09090B),
                textSecondary = Color(0xFF71717A),
                accent = Color(0xFF18181B),
                accentContainer = Color(0xFFE4E4E7),
                primaryCta = Color(0xFF09090B),
                onPrimaryCta = Color(0xFFFFFFFF),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEE2E2),
                success = Color(0xFF16A34A),
                cardRadius = 10.dp,
                pillRadius = 8.dp,
            )
        }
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
    val p = remember(dark, style) { buildPalette(dark, style) }
    val m3Colors = if (dark) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = p.onPrimaryCta,
            primaryContainer = p.accentContainer,
            onPrimaryContainer = p.textPrimary,
            secondary = p.accent,
            onSecondary = p.onPrimaryCta,
            secondaryContainer = p.surfacePill,
            onSecondaryContainer = p.textPrimary,
            background = p.canvas,
            onBackground = p.textPrimary,
            surface = p.surfaceElevated,
            onSurface = p.textPrimary,
            surfaceVariant = p.surfacePill,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.canvas,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surfaceElevated,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfacePill,
            outline = p.hairline,
            outlineVariant = p.hairline,
            error = p.danger,
            errorContainer = p.dangerContainer,
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = p.onPrimaryCta,
            primaryContainer = p.accentContainer,
            onPrimaryContainer = p.textPrimary,
            secondary = p.accent,
            onSecondary = p.onPrimaryCta,
            secondaryContainer = p.surfacePill,
            onSecondaryContainer = p.textPrimary,
            background = p.canvas,
            onBackground = p.textPrimary,
            surface = p.surfaceElevated,
            onSurface = p.textPrimary,
            surfaceVariant = p.surfacePill,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.canvas,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surfaceElevated,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfacePill,
            outline = p.hairline,
            outlineVariant = p.hairline,
            error = p.danger,
            errorContainer = p.dangerContainer,
        )
    }
    CompositionLocalProvider(LocalAikoPalette provides p) {
        MaterialTheme(colorScheme = m3Colors, content = content)
    }
}

fun Modifier.aikoCanvas(c: AikoPalette): Modifier {
    return if (c.style == UiStyle.LIQUID_GLASS) {
        this.background(
            Brush.verticalGradient(listOf(c.ambientTop, c.ambientMid, c.ambientBottom))
        )
    } else {
        this.background(c.canvas)
    }
}

fun Modifier.aikoCard(
    c: AikoPalette,
    radius: Dp = c.cardRadius,
): Modifier {
    val shape = RoundedCornerShape(radius)
    return when (c.style) {
        UiStyle.LIQUID_GLASS -> this
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.surface.copy(alpha = if (c.isDark) 0.78f else 0.84f),
                        c.surfacePill.copy(alpha = if (c.isDark) 0.56f else 0.62f),
                    )
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                shape = shape,
            )

        UiStyle.MATERIAL -> this
            .shadow(elevation = if (c.isDark) 0.dp else 1.5.dp, shape = shape, clip = false)
            .clip(shape)
            .background(c.surface)
            .border(0.5.dp, c.hairline, shape)

        UiStyle.FLAT_MINIMAL -> this
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.hairline, shape)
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
                    blur(14f.dp.toPx())
                    lens(14f.dp.toPx(), 26f.dp.toPx())
                },
                onDrawSurface = {
                    drawRect(c.surface.copy(alpha = if (c.isDark) 0.50f else 0.56f))
                },
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                shape = shape,
            )
    }
    return when (c.style) {
        UiStyle.LIQUID_GLASS -> this
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.surface.copy(alpha = if (c.isDark) 0.88f else 0.90f),
                        c.surfacePill.copy(alpha = if (c.isDark) 0.74f else 0.78f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                shape = shape,
            )

        UiStyle.MATERIAL -> this
            .shadow(elevation = if (c.isDark) 2.dp else 4.dp, shape = shape, clip = false)
            .clip(shape)
            .background(c.surfaceElevated)
            .border(0.5.dp, c.hairline, shape)

        UiStyle.FLAT_MINIMAL -> this
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.hairline, shape)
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
fun AikoSectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalAikoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
        trailing?.invoke()
    }
}

@Composable
fun AikoSegmentedTabs(
    tabs: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAikoPalette.current
    val outerRadius = if (c.style == UiStyle.FLAT_MINIMAL) 10.dp else 16.dp
    val innerRadius = if (c.style == UiStyle.FLAT_MINIMAL) 7.dp else 12.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .aikoCard(c, outerRadius)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val sel = tab == selected
            val inter = remember { MutableInteractionSource() }
            val activeBg = when {
                !sel -> Color.Transparent
                c.style == UiStyle.MATERIAL -> c.accentContainer
                else -> c.primaryCta
            }
            val activeFg = when {
                !sel -> c.textSecondary
                c.style == UiStyle.MATERIAL -> c.accent
                else -> c.onPrimaryCta
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .springSquish(inter, 0.95f)
                    .clip(RoundedCornerShape(innerRadius))
                    .background(activeBg)
                    .clickable(interactionSource = inter, indication = null) { onSelect(tab) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    color = activeFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun AikoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalAikoPalette.current
    val shape = RoundedCornerShape(if (c.style == UiStyle.FLAT_MINIMAL) 8.dp else 14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surfacePill)
            .border(
                width = if (c.style == UiStyle.FLAT_MINIMAL) 1.dp else 0.75.dp,
                color = c.hairline,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.accent),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun AikoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = LocalAikoPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onPrimaryCta,
            checkedTrackColor = if (c.style == UiStyle.FLAT_MINIMAL) c.primaryCta else c.accent,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = c.textSecondary,
            uncheckedTrackColor = c.surfacePill,
            uncheckedBorderColor = c.hairline,
        ),
    )
}

@Composable
fun AikoDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "Cancel",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAikoPalette.current
    val shape = RoundedCornerShape(c.cardRadius)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(c.surfaceElevated)
                .border(
                    width = if (c.style == UiStyle.FLAT_MINIMAL) 1.dp else 0.9.dp,
                    color = if (c.style == UiStyle.LIQUID_GLASS) c.glassBorderTop else c.hairline,
                    shape = shape,
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AikoPill(bg = c.surfacePill, onClick = onDismiss) {
                    Text(
                        dismissText,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                if (confirmText != null && onConfirm != null) {
                    Spacer(Modifier.width(8.dp))
                    AikoPill(bg = c.primaryCta, onClick = onConfirm) {
                        Text(
                            confirmText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.onPrimaryCta,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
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
    val themeLabels = listOf("Auto", "Day", "Night")
    val selectedTheme = when (themeMode) {
        ThemeMode.SYSTEM -> "Auto"
        ThemeMode.LIGHT -> "Day"
        ThemeMode.DARK -> "Night"
    }
    val styleLabels = listOf("Liquid Glass", "Material", "Flat Minimal")
    val selectedStyle = when (uiStyle) {
        UiStyle.LIQUID_GLASS -> "Liquid Glass"
        UiStyle.MATERIAL -> "Material"
        UiStyle.FLAT_MINIMAL -> "Flat Minimal"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aikoCard(c)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Appearance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Theme", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            AikoSegmentedTabs(
                tabs = themeLabels,
                selected = selectedTheme,
                onSelect = { label ->
                    onThemeChange(
                        when (label) {
                            "Day" -> ThemeMode.LIGHT
                            "Night" -> ThemeMode.DARK
                            else -> ThemeMode.SYSTEM
                        }
                    )
                },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Surface Style", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            AikoSegmentedTabs(
                tabs = styleLabels,
                selected = selectedStyle,
                onSelect = { label ->
                    onStyleChange(
                        when (label) {
                            "Material" -> UiStyle.MATERIAL
                            "Flat Minimal" -> UiStyle.FLAT_MINIMAL
                            else -> UiStyle.LIQUID_GLASS
                        }
                    )
                },
            )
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
            .background(if (c.style == UiStyle.LIQUID_GLASS) Color.Transparent else c.canvas)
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
    val shape = if (c.style == UiStyle.FLAT_MINIMAL) RoundedCornerShape(10.dp) else CircleShape
    val borderMod = when (c.style) {
        UiStyle.LIQUID_GLASS -> Modifier.border(0.8.dp, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
        UiStyle.FLAT_MINIMAL -> Modifier.border(1.dp, c.hairline, shape)
        UiStyle.MATERIAL -> Modifier
    }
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
    val shape = RoundedCornerShape(c.pillRadius)
    val clickMod = if (onClick != null) {
        Modifier.springSquish(inter, 0.94f).clickable(interactionSource = inter, indication = null, onClick = onClick)
    } else Modifier
    val borderMod = when (c.style) {
        UiStyle.LIQUID_GLASS -> Modifier.border(0.8.dp, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
        UiStyle.FLAT_MINIMAL -> Modifier.border(1.dp, c.hairline, shape)
        UiStyle.MATERIAL -> Modifier
    }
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
    val dockShape = RoundedCornerShape(if (c.style == UiStyle.FLAT_MINIMAL) 12.dp else 28.dp)
    val itemShape = RoundedCornerShape(if (c.style == UiStyle.FLAT_MINIMAL) 8.dp else 999.dp)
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
                val activeBg = when {
                    !selected -> Color.Transparent
                    c.style == UiStyle.MATERIAL -> c.accentContainer
                    c.style == UiStyle.FLAT_MINIMAL -> c.primaryCta
                    else -> c.surfacePill
                }
                val activeFg = when {
                    !selected -> c.textSecondary
                    c.style == UiStyle.MATERIAL -> c.accent
                    c.style == UiStyle.FLAT_MINIMAL -> c.onPrimaryCta
                    else -> c.textPrimary
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .springSquish(inter, 0.91f)
                        .clip(itemShape)
                        .background(activeBg)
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
                            tint = activeFg,
                            modifier = Modifier.size(20.dp),
                        )
                        if (selected) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = activeFg,
                            )
                        }
                    }
                }
            }
        }
    }
}
