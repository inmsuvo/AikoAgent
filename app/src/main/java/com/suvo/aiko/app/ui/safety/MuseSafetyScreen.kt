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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.suvo.aiko.app.ui.shell.AikoAppearanceSwitcher
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoSurfaceStyle
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.motion.springSquish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    var installedApps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == SafetyTab.PER_APP && installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) {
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
        }
    }

    val filteredApps = remember(installedApps, appQuery) {
        val q = appQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) installedApps.take(40)
        else installedApps.filter {
            it.label.lowercase(Locale.ROOT).contains(q) || it.packageName.lowercase(Locale.ROOT).contains(q)
        }.take(60)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        AikoFloatingTopBar(
            left = {
                Text(
                    text = "Aiko Studio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(start = 2.dp),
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
        AikoHairlineDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // 1. Clean flat Appearance Switcher (no heavy card)
            item(key = "appearance_switcher") {
                AikoAppearanceSwitcher(modifier = Modifier.padding(bottom = 18.dp))
                AikoHairlineDivider()
            }

            // 2. Clean flat list rows for core actions (zero heavy cards/elevations)
            item(key = "quick_actions_list") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    StudioFlatRow(
                        icon = Icons.Rounded.Key,
                        title = "Models & API Keys",
                        subtitle = "Configure LLM providers and active model",
                        onClick = onOpenModelConfig,
                    )
                    AikoHairlineDivider()
                    StudioFlatRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Phone Use · Virtual Display",
                        subtitle = "Launch 4-column app picker & floating PiP",
                        onClick = onOpenVirtualDisplay,
                    )
                    AikoHairlineDivider()
                    StudioFlatRow(
                        icon = Icons.Rounded.FiberManualRecord,
                        title = "Teach by Demo",
                        subtitle = "Record real taps & typing into replayable playbooks",
                        onClick = onOpenTeachByDemo,
                    )
                    AikoHairlineDivider()
                    StudioFlatRow(
                        icon = Icons.Rounded.Tune,
                        title = "Engine & Runtime Controls",
                        subtitle = "MCP servers, Python tools, backup & storage",
                        onClick = onOpenAdvancedSettings,
                    )
                    AikoHairlineDivider()
                }
            }

            // 3. Minimal inline Mouse-Type Task launcher
            item(key = "mouse_studio") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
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
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Mouse-Type Virtual Display Task",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(G2CapsuleShape())
                            .background(colors.surfacePill)
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (mouseTaskText.isEmpty()) {
                                Text(
                                    text = "Run task on Virtual Display…",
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
                AikoHairlineDivider()
            }

            // 4. Clean Safety Tabs (flat pill tabs)
            item(key = "safety_tabs") {
                Column(modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)) {
                    Text(
                        text = "Safety & Permissions",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SafetyTab.entries) { tab ->
                            val selected = selectedTab == tab
                            AikoLightPill(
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
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                SafetyTab.GUARDRAILS -> {
                    items(guardrails, key = { it.id }) { rule ->
                        GuardrailFlatRow(
                            rule = rule,
                            onToggle = { MuseSafetyRepository.toggleGuardrail(rule.id) },
                        )
                        AikoHairlineDivider()
                    }
                }

                SafetyTab.PER_APP -> {
                    item(key = "app_search") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clip(G2CapsuleShape())
                                .background(colors.surfacePill)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    items(filteredApps, key = { it.packageName }) { app ->
                        val currentMode = appPermissions[app.packageName] ?: AppPermissionMode.ASK
                        AppPermissionFlatRow(
                            app = app,
                            mode = currentMode,
                            onSelect = { newMode ->
                                MuseSafetyRepository.setAppPermission(app.packageName, newMode)
                            },
                        )
                        AikoHairlineDivider()
                    }
                }

                SafetyTab.AUDIT -> {
                    if (auditLog.isEmpty()) {
                        item(key = "audit_empty") {
                            Text(
                                text = "No safety or Phone-Use audit events recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    } else {
                        item(key = "audit_clear") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                AikoLightPill(
                                    containerColor = colors.dangerContainer,
                                    onClick = { MuseSafetyRepository.clearAuditLog() },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = "Clear Audit",
                                            tint = colors.danger,
                                            modifier = Modifier.size(15.dp),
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
                            AuditEventFlatRow(ev)
                            AikoHairlineDivider()
                        }
                    }
                }
            }
        }

    }
}

@Composable
private fun StudioFlatRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun GuardrailFlatRow(
    rule: MuseGuardrail,
    onToggle: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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
            onCheckedChange = { onToggle() },
        )
    }
}

@Composable
private fun AppPermissionFlatRow(
    app: InstalledAppEntry,
    mode: AppPermissionMode,
    onSelect: (AppPermissionMode) -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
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
                        .padding(vertical = 6.dp),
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

@Composable
private fun AuditEventFlatRow(ev: MuseAuditEvent) {
    val colors = AikoThemeTokens.colors
    val timeStr = remember(ev.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date(ev.timestampMs))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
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
