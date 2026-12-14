package com.suvo.aiko.app.ui.safety

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.safety.AppPermissionMode
import com.suvo.aiko.app.safety.MuseAuditEvent
import com.suvo.aiko.app.safety.MuseGuardrail
import com.suvo.aiko.app.safety.MuseSafetyRepository
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.app.ui.model.ThemeMode
import com.suvo.aiko.app.ui.shell.AikoAdaptiveSurface
import com.suvo.aiko.app.ui.shell.AikoAppearanceSwitcher
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.infra.LiquidGlassPresets
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.motion.springSquish
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SafetyTab(val label: String) {
    GUARDRAILS("Guardrails"),
    PER_APP("App Permissions"),
    AUDIT("Audit Trail"),
}

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
)

@Composable
internal fun MuseSafetyScreen(
    topPadding: PaddingValues = PaddingValues(top = 12.dp, bottom = 24.dp, start = 16.dp, end = 16.dp),
    onOpenModelConfig: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
) {
    MuseSafetyContent(
        onOpenVirtualDisplay = {},
        onOpenTeachByDemo = {},
        onOpenModelConfig = onOpenModelConfig,
        onOpenAdvancedSettings = onOpenAdvancedSettings,
        onLaunchMouseTask = {},
    )
}

@Composable
internal fun MuseSafetyContent(
    onOpenVirtualDisplay: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onOpenModelConfig: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onLaunchMouseTask: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = AikoThemeTokens.colors
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        MuseSafetyRepository.ensureLoaded()
    }

    val guardrails by MuseSafetyRepository.guardrails.collectAsState()
    val appPermissions by MuseSafetyRepository.appPermissions.collectAsState()
    val auditLog by MuseSafetyRepository.auditLog.collectAsState()

    var selectedTab by remember { mutableStateOf(SafetyTab.GUARDRAILS) }
    var appQuery by remember { mutableStateOf("") }
    var mouseTaskText by remember { mutableStateOf("") }

    val installedApps = remember(context) {
        runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    val label = ri.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    InstalledAppEntry(pkg, label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.ROOT) }
        }.getOrDefault(emptyList())
    }

    val filteredApps = remember(installedApps, appQuery) {
        val q = appQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) installedApps.take(40)
        else installedApps.filter {
            it.label.lowercase(Locale.ROOT).contains(q) || it.packageName.lowercase(Locale.ROOT).contains(q)
        }.take(60)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 84.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Live Appearance & Surface Engine Switcher (Day/Night/Auto + Liquid Glass | Material | Flat Minimal)
            item(key = "appearance_switcher") {
                AikoAppearanceSwitcher()
            }

            // 2. Quick Actions Row: Model & API Keys | Virtual Display | Teach by Demo
            item(key = "quick_controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudioQuickTile(
                        title = "API Keys",
                        subtitle = "Models",
                        icon = Icons.Rounded.Key,
                        onClick = onOpenModelConfig,
                        modifier = Modifier.weight(1f),
                    )
                    StudioQuickTile(
                        title = "Phone Use",
                        subtitle = "App Picker",
                        icon = Icons.Rounded.PhoneAndroid,
                        onClick = onOpenVirtualDisplay,
                        modifier = Modifier.weight(1f),
                    )
                    StudioQuickTile(
                        title = "Demo",
                        subtitle = "Record",
                        icon = Icons.Rounded.FiberManualRecord,
                        onClick = onOpenTeachByDemo,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 3. Mouse-Type Virtual Display Task Studio
            item(key = "mouse_studio") {
                AikoAdaptiveSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = G2CardShape(22.dp),
                    glassStyle = LiquidGlassPresets.ComposerBar,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mouse,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Mouse-Type Virtual Display Task",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(G2CapsuleShape())
                                .background(colors.surfacePill.copy(alpha = 0.7f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (mouseTaskText.isEmpty()) {
                                    Text(
                                        text = "e.g. Open WhatsApp and check unread…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = mouseTaskText,
                                    onValueChange = { mouseTaskText = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.accent),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            val runInter = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .springSquish(runInter, 0.88f)
                                    .clip(CircleShape)
                                    .background(colors.primaryCta)
                                    .clickable(
                                        interactionSource = runInter,
                                        indication = null,
                                        onClick = {
                                            val task = mouseTaskText.trim().ifBlank { "Open Virtual Display app picker" }
                                            onLaunchMouseTask(task)
                                            mouseTaskText = ""
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Run Mouse Task",
                                    tint = colors.onPrimaryCta,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Safety Section Tabs (Guardrails | App Permissions | Audit Trail)
            item(key = "safety_tabs") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SafetyTab.entries) { tab ->
                        val selected = selectedTab == tab
                        AikoAdaptiveSurface(
                            shape = G2CapsuleShape(),
                            containerColor = if (selected) colors.primaryCta else colors.surfacePill,
                            onClick = { selectedTab = tab },
                        ) {
                            Text(
                                text = when (tab) {
                                    SafetyTab.AUDIT -> "${tab.label} (${auditLog.size})"
                                    else -> tab.label
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) colors.onPrimaryCta else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                SafetyTab.GUARDRAILS -> {
                    items(guardrails, key = { it.id }) { rule ->
                        GuardrailCard(
                            rule = rule,
                            onToggle = { enabled -> MuseSafetyRepository.toggleGuardrail(rule.id, enabled) },
                        )
                    }
                }

                SafetyTab.PER_APP -> {
                    item(key = "app_search") {
                        AikoAdaptiveSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = G2CapsuleShape(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                if (appQuery.isEmpty()) {
                                    Text(
                                        text = "Search installed apps…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
                                }
                                BasicTextField(
                                    value = appQuery,
                                    onValueChange = { appQuery = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.accent),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    items(filteredApps, key = { it.packageName }) { app ->
                        val currentMode = appPermissions[app.packageName] ?: AppPermissionMode.ASK
                        AppPermissionCard(
                            app = app,
                            mode = currentMode,
                            onSelect = { newMode ->
                                MuseSafetyRepository.setAppPermission(app.packageName, newMode)
                            },
                        )
                    }
                }

                SafetyTab.AUDIT -> {
                    if (auditLog.isEmpty()) {
                        item(key = "audit_empty") {
                            AikoAdaptiveSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = G2CardShape(20.dp),
                            ) {
                                Text(
                                    text = "No safety or Phone-Use audit events recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        item(key = "audit_clear") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                AikoAdaptiveSurface(
                                    shape = G2CapsuleShape(),
                                    containerColor = colors.dangerContainer,
                                    onClick = { MuseSafetyRepository.clearAuditLog() },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = "Clear Audit",
                                            tint = colors.danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Clear Log",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.danger,
                                        )
                                    }
                                }
                            }
                        }
                        items(auditLog, key = { it.id }) { ev ->
                            AuditEventCard(ev)
                        }
                    }
                }
            }

            // 5. Subtle Advanced Runtime Link (so user can still reach deep engine tools if ever needed)
            item(key = "advanced_runtime") {
                AikoAdaptiveSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = G2CardShape(18.dp),
                    onClick = onOpenAdvancedSettings,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Engine & Runtime Controls",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "MCP servers, Python tools, backup & storage",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Floating Top Bar
        AikoFloatingTopBar(
            modifier = Modifier.align(Alignment.TopCenter),
            left = {
                Text(
                    text = "Aiko Studio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            },
            right = {
                AikoCircleIconButton(
                    icon = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle Day / Night",
                    onClick = {
                        scope.launch {
                            ThemeController.setMode(if (colors.isDark) ThemeMode.Light else ThemeMode.Dark)
                        }
                    },
                )
            },
        )
    }
}

@Composable
private fun StudioQuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AikoThemeTokens.colors
    AikoAdaptiveSurface(
        modifier = modifier,
        shape = G2CardShape(20.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GuardrailCard(
    rule: MuseGuardrail,
    onToggle: (Boolean) -> Unit,
) {
    val colors = AikoThemeTokens.colors
    AikoAdaptiveSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = G2CardShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = rule.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun AppPermissionCard(
    app: InstalledAppEntry,
    mode: AppPermissionMode,
    onSelect: (AppPermissionMode) -> Unit,
) {
    val colors = AikoThemeTokens.colors
    AikoAdaptiveSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = G2CardShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppPermissionMode.entries.forEach { candidate ->
                    val selected = mode == candidate
                    val fill = when {
                        !selected -> colors.surfacePill
                        candidate == AppPermissionMode.BLOCK -> colors.dangerContainer
                        candidate == AppPermissionMode.ALLOW -> colors.accentContainer
                        else -> colors.primaryCta
                    }
                    val fg = when {
                        !selected -> colors.textSecondary
                        candidate == AppPermissionMode.BLOCK -> colors.danger
                        candidate == AppPermissionMode.ALLOW -> colors.onAccentContainer
                        else -> colors.onPrimaryCta
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(G2CapsuleShape())
                            .background(fill)
                            .clickable { onSelect(candidate) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = candidate.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditEventCard(ev: MuseAuditEvent) {
    val colors = AikoThemeTokens.colors
    val timeStr = remember(ev.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date(ev.timestampMs))
    }
    AikoAdaptiveSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = G2CardShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${ev.actor} · ${ev.action}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.textSecondary,
                )
            }
            if (ev.target.isNotBlank()) {
                Text(
                    text = ev.target,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = ev.verdict,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (ev.verdict.contains("DENY", ignoreCase = true) || ev.verdict.contains("BLOCK", ignoreCase = true)) {
                    colors.danger
                } else {
                    colors.accent
                },
            )
        }
    }
}
