package com.suvo.aiko.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.suvo.aiko.BuildConfig
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.core.llm.ProviderConfig
import com.suvo.aiko.crash.AikoCrashActivity
import com.suvo.aiko.crash.AikoCrashHandler
import com.suvo.aiko.data.AikoPrefs
import com.suvo.aiko.data.AikoSettingsState
import com.suvo.aiko.data.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun AikoControlHubScreen(onRequestNotifications: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val notifGranted = remember(refreshTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val overlayGranted = remember(refreshTick) { Settings.canDrawOverlays(ctx) }
    val shizukuInstalled = remember(refreshTick) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            }
            true
        }.getOrDefault(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Device Control Readiness",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Live status checked directly from Android system APIs.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        StatusActionCard(
            title = "Notifications",
            status = if (notifGranted) "Granted" else "Not granted",
            actionLabel = if (notifGranted) "App Info" else "Allow",
            onAction = { if (notifGranted) openAppInfo(ctx) else onRequestNotifications() }
        )

        StatusActionCard(
            title = "Overlay Permission",
            status = if (overlayGranted) "Granted" else "Not granted",
            actionLabel = "Open Settings",
            onAction = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${ctx.packageName}")
                )
                runCatching { ctx.startActivity(intent) }
                    .onFailure { Toast.makeText(ctx, "Cannot open overlay settings", Toast.LENGTH_SHORT).show() }
            }
        )

        StatusActionCard(
            title = "Shizuku App",
            status = if (shizukuInstalled) "Installed" else "Not installed",
            actionLabel = "Refresh",
            onAction = { refreshTick++ }
        )
    }
}

@Composable
fun AikoLabHubScreen() {
    val ctx = LocalContext.current
    val crashFile = remember { AikoCrashHandler.reportFile(ctx) }
    var hasCrashReport by remember { mutableStateOf(crashFile.exists()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Runtime Diagnostics",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow("Package", ctx.packageName)
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Android", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                InfoRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
                InfoRow("ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown")
                InfoRow("Last Crash File", if (hasCrashReport) "Present" else "None")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(ctx, AikoCrashActivity::class.java)
                    ctx.startActivity(intent)
                },
                enabled = hasCrashReport
            ) {
                Text("Open Last Crash")
            }
            OutlinedButton(
                onClick = {
                    if (crashFile.exists()) crashFile.delete()
                    hasCrashReport = crashFile.exists()
                    Toast.makeText(ctx, "Crash log cleared", Toast.LENGTH_SHORT).show()
                },
                enabled = hasCrashReport
            ) {
                Text("Clear Log")
            }
        }
    }
}

@Composable
fun AikoAutomateHubScreen() {
    val engine by AikoEngine.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tasks & Memory",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = { AikoEngine.refreshAll() }) { Text("Refresh") }
        }

        Text(
            text = "Recent Agent Runs (${engine.recentTasks.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (engine.recentTasks.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Text(
                    text = "No agent runs recorded yet. Send a message in Chat to start.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            engine.recentTasks.take(10).forEach { task ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = task.goal.ifBlank { "Untitled task" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${task.status.name} • ${task.llmTurns} turns • ${task.toolCalls} tool calls",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (task.error.isNotBlank()) {
                            Text(
                                text = task.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Saved Memories (${engine.memories.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (engine.memories.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Text(
                    text = "No saved memories in SQLite yet.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            engine.memories.forEach { mem ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "[${mem.category.name}] #${mem.id}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        TextButton(onClick = { AikoEngine.deleteMemory(mem.id) }) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AikoSettingsHubScreen(
    settings: AikoSettingsState,
    onRequestNotifications: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine by AikoEngine.state.collectAsState()
    var showLicenses by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<ProviderConfig?>(null) }
    var showProviderDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // LLM Providers card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LLM Providers (${engine.providers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            editingProvider = null
                            showProviderDialog = true
                        }
                    ) { Text("Add") }
                }

                if (engine.providers.isEmpty()) {
                    Text(
                        text = "No providers added yet. Add an OpenAI-compatible API endpoint to chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    engine.providers.forEach { p ->
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (p.isDefault) "${p.name} (Default)" else p.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${p.model} • ${p.baseUrl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!p.isDefault) {
                                    TextButton(onClick = { AikoEngine.setDefaultProvider(p.id) }) {
                                        Text("Use")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        editingProvider = p
                                        showProviderDialog = true
                                    }
                                ) { Text("Edit") }
                                TextButton(onClick = { AikoEngine.deleteProvider(p.id) }) {
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { scope.launch { AikoPrefs.setThemeMode(mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider()
                    SettingSwitchRow(
                        title = "Dynamic Color",
                        subtitle = "Match wallpaper palette (Android 12+)",
                        checked = settings.dynamicColor,
                        onCheckedChange = { scope.launch { AikoPrefs.setDynamicColor(it) } }
                    )
                }

                HorizontalDivider()
                SettingSwitchRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle vibration when switching hubs",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { scope.launch { AikoPrefs.setHapticsEnabled(it) } }
                )

                HorizontalDivider()
                SettingSwitchRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent sleep while Aiko is open",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { scope.launch { AikoPrefs.setKeepScreenOn(it) } }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Diagnostics & System", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRequestNotifications) { Text("Notifications") }
                    OutlinedButton(onClick = { openAppInfo(ctx) }) { Text("App Info") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showLicenses = true }) { Text("Licenses") }
                    Button(onClick = {
                        throw RuntimeException("Aiko intentional test crash")
                    }) { Text("Test Crash Screen") }
                }
            }
        }
    }

    if (showProviderDialog) {
        AikoProviderDialog(
            initial = editingProvider,
            onDismiss = { showProviderDialog = false },
            onSaved = { showProviderDialog = false }
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Open Source Notices") },
            text = {
                Text(
                    "Aiko incorporates adapted open-source components under Apache-2.0, MIT, and GPL-3.0, plus AndroidX, Jetpack Compose, and Kotlin libraries."
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StatusActionCard(
    title: String,
    status: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}

private fun openAppInfo(ctx: android.content.Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${ctx.packageName}")
    )
    runCatching { ctx.startActivity(intent) }
        .onFailure { Toast.makeText(ctx, "Cannot open App Info", Toast.LENGTH_SHORT).show() }
}
