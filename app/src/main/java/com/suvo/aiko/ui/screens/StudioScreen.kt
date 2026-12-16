package com.suvo.aiko.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.core.AikoModels.*
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledAppInfo(val label: String, val pkg: String)

@Composable
fun StudioScreen(
    vm: AikoViewModel,
    onOpenModels: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onOpenEngine: () -> Unit,
    onLaunchOperatorTask: (String) -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()

    var sectionTab by remember { mutableStateOf("Guardrails") }
    var appQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }

    LaunchedEffect(sectionTab) {
        if (sectionTab == "Apps" && installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = context.packageManager
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    pm.queryIntentActivities(intent, 0)
                        .map { InstalledAppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                        .distinctBy { it.pkg }
                        .sortedBy { it.label.lowercase() }
                }.getOrDefault(emptyList())
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding()) {
        AikoTopBar(
            center = { Text("Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(
                    icon = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Day / Night",
                    onClick = { vm.setThemeMode(if (c.isDark) ThemeMode.LIGHT else ThemeMode.DARK) },
                )
            },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "appearance_bar") {
                AikoAppearanceControls(
                    themeMode = state.themeMode,
                    uiStyle = state.uiStyle,
                    onThemeChange = { vm.setThemeMode(it) },
                    onStyleChange = { vm.setUiStyle(it) },
                )
            }

            item(key = "core_hdr") {
                AikoSectionHeader("Intelligence & Runtime")
            }

            item(key = "nav_links") {
                Column(modifier = Modifier.fillMaxWidth().aikoCard(c)) {
                    StudioNavRow(Icons.Rounded.Key, "Models & API Keys", "${state.llmConfigs.size} BYOK configs", onOpenModels)
                    AikoDivider()
                    StudioNavRow(Icons.Rounded.PhoneAndroid, "Phone Use · Virtual Display", "Shizuku display & floating preview", onOpenVirtualDisplay)
                    AikoDivider()
                    StudioNavRow(Icons.Rounded.FiberManualRecord, "Teach by Demo", "${state.playbooks.size} saved playbooks", onOpenTeachByDemo)
                    AikoDivider()
                    StudioNavRow(Icons.Rounded.Settings, "Engine & Runtime", "C++17 JNI core, A11y, MCP & Hooks", onOpenEngine)
                }
            }

            item(key = "safety_hdr") {
                AikoSectionHeader("Safety & Permissions")
            }

            item(key = "sec_tabs") {
                AikoSegmentedTabs(
                    tabs = listOf("Guardrails", "Apps", "Audit"),
                    selected = sectionTab,
                    onSelect = { sectionTab = it },
                )
            }

            when (sectionTab) {
                "Guardrails" -> {
                    item(key = "guard_switches") {
                        val sc = state.safetyConfig
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(horizontal = 14.dp),
                        ) {
                            GuardrailSwitch("Confirm Phone Actions", "Require inline Approve/Deny before phone-use actions", sc.confirmPhoneActions) {
                                vm.updateSafetyConfig(SafetyConfig(it, sc.blockFinancialApps, sc.requireVirtualDisplayOnly, sc.devCodeMode))
                            }
                            AikoDivider()
                            GuardrailSwitch("Block Financial Apps", "Prevent autonomous taps in banking/UPI apps", sc.blockFinancialApps) {
                                vm.updateSafetyConfig(SafetyConfig(sc.confirmPhoneActions, it, sc.requireVirtualDisplayOnly, sc.devCodeMode))
                            }
                            AikoDivider()
                            GuardrailSwitch("Virtual Display Only", "Isolate background tasks on virtual display", sc.requireVirtualDisplayOnly) {
                                vm.updateSafetyConfig(SafetyConfig(sc.confirmPhoneActions, sc.blockFinancialApps, it, sc.devCodeMode))
                            }
                            AikoDivider()
                            GuardrailSwitch("Dev / Code Mode", "Optimize system prompts for Java, Kotlin & C++", sc.devCodeMode) {
                                vm.updateSafetyConfig(SafetyConfig(sc.confirmPhoneActions, sc.blockFinancialApps, sc.requireVirtualDisplayOnly, it))
                            }
                        }
                    }
                }

                "Apps" -> {
                    item(key = "app_search") {
                        AikoTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            placeholder = "Filter installed apps…",
                        )
                    }
                    val filtered = installedApps.filter { appQuery.isBlank() || it.label.contains(appQuery, true) || it.pkg.contains(appQuery, true) }
                    items(filtered.take(40), key = { it.pkg }) { app ->
                        val policy = state.appPolicies[app.pkg] ?: AppPolicyMode.ASK
                        Row(
                            modifier = Modifier.fillMaxWidth().aikoCard(c, 14.dp).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.pkg, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            AppPolicyMode.entries.forEach { m ->
                                val sel = policy == m
                                AikoPill(
                                    bg = if (sel) c.primaryCta else c.surfacePill,
                                    onClick = { vm.setAppPolicy(app.pkg, m) },
                                ) {
                                    Text(m.name, style = MaterialTheme.typography.labelSmall, color = if (sel) c.onPrimaryCta else c.textSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                }

                else -> {
                    item(key = "audit_hdr") {
                        AikoSectionHeader(
                            title = "Audit Trail (${state.auditLog.size})",
                            trailing = {
                                AikoPill(bg = c.dangerContainer, onClick = { vm.clearAuditLog() }) {
                                    Text("Clear Log", style = MaterialTheme.typography.labelSmall, color = c.danger, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                            },
                        )
                    }
                    items(state.auditLog, key = { it.id }) { rec ->
                        Column(modifier = Modifier.fillMaxWidth().aikoCard(c, 14.dp).padding(12.dp)) {
                            Text("${rec.actor} · ${rec.action} [${rec.verdict}]", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text(rec.target, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioNavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val c = LocalAikoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(if (c.style == UiStyle.FLAT_MINIMAL) 8.dp else 10.dp))
                .background(c.accentContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.textSecondary)
    }
}

@Composable
private fun GuardrailSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalAikoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        AikoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
