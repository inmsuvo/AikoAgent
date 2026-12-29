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
import com.suvo.aiko.crash.AikoCrashActivity
import com.suvo.aiko.crash.AikoCrashHandler
import com.suvo.aiko.data.AikoPrefs
import com.suvo.aiko.data.AikoSettingsState
import com.suvo.aiko.data.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun AikoChatHubScreen(
    onOpenControl: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Aiko",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Build ${BuildConfig.VERSION_NAME} • Step F01 Core Shell active",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Chat & Agent Harness (F02)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Core shell, theme, navigation, DataStore preferences, and isolated :crash recovery are live. Confirm F01 on your phone to unlock F02 (Agent Loop + Streaming).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenControl) { Text("Check Permissions") }
                    OutlinedButton(onClick = onOpenSettings) { Text("Settings") }
                }
            }
        }
    }
}

@Composable
fun AikoControlHubScreen(
    onRequestNotifications: () -> Unit
) {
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
            ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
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
            text = "Live status checked directly from Android system services.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        StatusActionCard(
            title = "Notifications",
            status = if (notifGranted) "Granted" else "Not granted",
            actionLabel = if (notifGranted) "App Settings" else "Grant",
            onAction = {
                if (notifGranted) openAppInfo(ctx) else onRequestNotifications()
            }
        )

        StatusActionCard(
            title = "Draw Over Other Apps (Overlay)",
            status = if (overlayGranted) "Granted" else "Not granted",
            actionLabel = "Open Overlay Settings",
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
            title = "Shizuku Package",
            status = if (shizukuInstalled) "Installed (ready for F06 Virtual Display)" else "Not installed",
            actionLabel = "Accessibility Settings",
            onAction = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    .onFailure { Toast.makeText(ctx, "Cannot open accessibility settings", Toast.LENGTH_SHORT).show() }
            }
        )
    }
}

@Composable
fun AikoLabHubScreen() {
    val ctx = LocalContext.current
    val mb = 1024L * 1024L
    val freeMb = ctx.filesDir.usableSpace / mb
    val totalMb = ctx.filesDir.totalSpace / mb
    val crashFile = AikoCrashHandler.reportFile(ctx)
    val hasCrashLog = crashFile.exists() && crashFile.length() > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Lab & Runtime Info",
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
                InfoRow("Package", BuildConfig.APPLICATION_ID)
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                InfoRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
                InfoRow("ABIs", Build.SUPPORTED_ABIS.joinToString(", "))
                InfoRow("Storage", "$freeMb MB free / $totalMb MB total")
                InfoRow("App Data", ctx.filesDir.absolutePath)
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
                Text(
                    text = "Last Crash Report",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (hasCrashLog) "A saved crash report is available." else "No crashes recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasCrashLog) {
                    Button(onClick = {
                        ctx.startActivity(Intent(ctx, AikoCrashActivity::class.java))
                    }) {
                        Text("Open Crash Viewer")
                    }
                }
            }
        }
    }
}

@Composable
fun AikoAutomateHubScreen() {
    val modules = remember {
        listOf(
            "F01 Core Shell, Theme, Navigation & Crash Handler" to "ACTIVE (verify on phone)",
            "F02 Autonomous Agent Harness" to "NEXT",
            "F03 Room Branch Tree & SQLite FTS4 Memory" to "PENDING",
            "F04 Cloud Providers & AndroidKeyStore Vault" to "PENDING",
            "F05 On-Device Offline LLM (LiteRT-LM)" to "PENDING",
            "F06 Virtual-First Shizuku Display Control" to "PENDING",
            "F07 Multi-Display Accessibility & Screen Capture" to "PENDING",
            "F08 In-App Linux, PTY Terminal & CLI Agents" to "PENDING"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Build Roadmap",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Each feature is ported and verified on your phone one at a time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        modules.forEach { (name, state) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.startsWith("ACTIVE")) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
    var showLicenses by remember { mutableStateOf(false) }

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
                        throw RuntimeException("Aiko F01 intentional test crash")
                    }) { Text("Test Crash Screen") }
                }
            }
        }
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
