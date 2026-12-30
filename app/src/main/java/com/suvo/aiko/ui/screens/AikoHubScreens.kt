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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.suvo.aiko.terminal.AikoPtySession
import com.suvo.aiko.control.PointerCurveMath
import com.suvo.aiko.control.PointerOverlay
import com.suvo.aiko.lab.WorkPower
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.suvo.aiko.ui.components.AikoCodeEditorCard
import com.suvo.aiko.ui.components.AikoPetCard
import com.suvo.aiko.miniapps.AikoMiniAppRuntimeCard
import com.suvo.aiko.security.AikoVpnFirewallService
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.linux.AikoBridgeController
import com.suvo.aiko.linux.AikoLinuxBootstrap
import com.suvo.aiko.linux.AikoX11Manager
import com.suvo.aiko.offline.AikoOfflineModelManager
import com.suvo.aiko.offline.AikoOfflineVoiceCapture
import com.suvo.aiko.remote.AikoRemoteViewController
import com.suvo.aiko.xposed.AikoDynamicHookStore
import com.suvo.aiko.core.llm.ProviderConfig
import com.suvo.aiko.crash.AikoCrashActivity
import com.suvo.aiko.crash.AikoCrashHandler
import com.suvo.aiko.data.AikoPrefs
import com.suvo.aiko.data.AikoSettingsState
import com.suvo.aiko.data.ThemeMode
import com.suvo.aiko.notes.NoteKind
import com.suvo.aiko.notes.NotesRepository
import com.suvo.aiko.conversation.AikoConversationBackup
import com.suvo.aiko.ssh.AikoSshAuth
import com.suvo.aiko.ssh.AikoSshOpenOptions
import com.suvo.aiko.ssh.AikoSshSendResult
import com.suvo.aiko.ssh.AikoSshStartResult
import com.suvo.aiko.ssh.AikoSshTerminalBackend
import com.suvo.aiko.netcap.AikoNetApps
import com.suvo.aiko.netcap.AikoNetcapCert
import com.suvo.aiko.skills.AikoAgentSkill
import com.suvo.aiko.skills.AikoAgentSkillsManager
import com.suvo.aiko.workspace.AikoProjectCheckpointSummary
import com.suvo.aiko.workspace.AikoProjectCheckpoints
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AikoControlHubScreen(onRequestNotifications: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val engine by AikoEngine.state.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }
    var screenDump by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
                AikoEngine.refreshDeviceStatus()
            }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Device Control",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        AikoPetCard(agentWorking = engine.isRunning)
        Text(
            text = "${engine.toolCount} agent tools active • Accessibility & Shizuku live bindings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        StatusActionCard(
            title = "Accessibility Service",
            status = if (engine.accessibilityConnected) "Connected (UI tree & gestures ready)" else "Not enabled",
            actionLabel = if (engine.accessibilityConnected) "Read Screen" else "Enable",
            onAction = {
                if (engine.accessibilityConnected) {
                    scope.launch {
                        val res = AikoEngine.readLiveScreenTree()
                        screenDump = res.fold(
                            onSuccess = { it.take(3000) },
                            onFailure = { "Error: ${it.message}" }
                        )
                    }
                } else {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { Toast.makeText(ctx, "Cannot open Accessibility settings", Toast.LENGTH_SHORT).show() }
                }
            }
        )

        if (engine.accessibilityConnected) {
            StatusActionCard(
                title = "Semantic UI Tree",
                status = "Pruned YAML tree with indexed clickable nodes",
                actionLabel = "Dump YAML",
                onAction = {
                    scope.launch {
                        screenDump = AikoEngine.dumpSemanticTree().take(3000)
                    }
                }
            )
        }


        StatusActionCard(
            title = "Shizuku Privileged Shell",
            status = buildString {
                append(engine.shizukuState)
                if (engine.shizukuIdentity.isNotBlank()) append(" (${engine.shizukuIdentity})")
            },
            actionLabel = if (engine.shizukuState == "NEEDS_PERMISSION") "Grant" else "Refresh",
            onAction = {
                if (engine.shizukuState == "NEEDS_PERMISSION") {
                    AikoEngine.requestShizukuPermission()
                }
                AikoEngine.refreshDeviceStatus()
            }
        )

        StatusActionCard(
            title = "Shizuku Virtual Display",
            status = engine.virtualDisplayStatus,
            actionLabel = if (engine.virtualDisplayId > 0) "Stop" else "Start",
            onAction = {
                if (engine.virtualDisplayId > 0) AikoEngine.stopVirtualDisplay()
                else AikoEngine.startVirtualDisplay()
            }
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

        val pointerOverlay = remember { PointerOverlay() }
        var pointerVisible by remember { mutableStateOf(false) }
        DisposableEffect(pointerOverlay) {
            onDispose { pointerOverlay.dispose() }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Floating Pointer Overlay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (pointerVisible) "Overlay cursor active on screen" else "Requires Overlay Permission to test cursor animation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = overlayGranted,
                        onClick = {
                            pointerOverlay.init(ctx)
                            pointerOverlay.show(300f, 500f)
                            pointerVisible = true
                            scope.launch {
                                pointerOverlay.animateTo(620f, 820f, PointerCurveMath.MovementMode.FLY)
                            }
                        }
                    ) { Text("Test Pointer") }
                    OutlinedButton(
                        enabled = pointerVisible,
                        onClick = {
                            pointerOverlay.hide()
                            pointerVisible = false
                        }
                    ) { Text("Hide") }
                }
            }
        }

        val vpnState by AikoVpnFirewallService.state.collectAsState()
        var blockedPkgInput by rememberSaveable { mutableStateOf("") }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Local VPN Firewall (F14)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = vpnState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = blockedPkgInput,
                    onValueChange = { blockedPkgInput = it },
                    label = { Text("Blocked package names (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !vpnState.active,
                        onClick = {
                            val prep = AikoVpnFirewallService.prepareIntent(ctx)
                            if (prep != null) {
                                runCatching { ctx.startActivity(prep) }
                                    .onFailure { Toast.makeText(ctx, "Grant VPN permission first", Toast.LENGTH_SHORT).show() }
                            } else {
                                val pkgs = blockedPkgInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                                AikoVpnFirewallService.startFirewall(ctx, pkgs)
                            }
                        }
                    ) { Text("Start Firewall") }
                    OutlinedButton(
                        enabled = vpnState.active,
                        onClick = { AikoVpnFirewallService.stopFirewall(ctx) }
                    ) { Text("Stop") }
                }
            }
        }

        screenDump?.let { dump ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Accessibility Tree", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { screenDump = null }) { Text("Clear") }
                    }
                    Text(
                        text = dump,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        var netAppSummary by remember { mutableStateOf("Tap Refresh to scan installed apps & CA store") }
        var netAppBusy by remember { mutableStateOf(false) }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Network Apps & CA Store", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        enabled = !netAppBusy,
                        onClick = {
                            netAppBusy = true
                            scope.launch {
                                val apps = AikoNetApps.all(ctx, refresh = true)
                                val ca = withContext(Dispatchers.IO) { AikoNetcapCert.statusText(ctx) }
                                val userApps = apps.count { !it.system }
                                val sysApps = apps.count { it.system }
                                netAppSummary = "$userApps user apps, $sysApps system apps • CA: $ca"
                                netAppBusy = false
                            }
                        }
                    ) { Text(if (netAppBusy) "Scanning..." else "Scan") }
                }
                Text(
                    text = netAppSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // Xposed Dynamic Hooks & Remote View Card
        val remoteState by AikoRemoteViewController.state.collectAsState()
        var hookBundles by remember { mutableStateOf(AikoDynamicHookStore.listBundles(ctx)) }
        var hookEventsCount by remember { mutableStateOf(AikoDynamicHookStore.recentEvents(ctx, 25).size) }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Xposed Dynamic Hooks & Remote View",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "DEX Hook Bundles: ${hookBundles.size} | Recent Events: $hookEventsCount",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Remote Ball: ${remoteState.mode.name} (Display ${remoteState.activeDisplayId}) — ${remoteState.statusText}",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { AikoRemoteViewController.toggleExpanded() }) {
                        Text("Toggle Remote Ball")
                    }
                    OutlinedButton(onClick = {
                        hookBundles = AikoDynamicHookStore.listBundles(ctx)
                        hookEventsCount = AikoDynamicHookStore.recentEvents(ctx, 25).size
                    }) {
                        Text("Refresh Hooks")
                    }
                }
            }
        }
    }
}

@Composable
fun AikoLabHubScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine by AikoEngine.state.collectAsState()
    val crashFile = remember { AikoCrashHandler.reportFile(ctx) }
    val ptyState by AikoPtySession.state.collectAsState()
    var ptyInput by rememberSaveable { mutableStateOf("") }
    val ptyScroll = rememberScrollState()
    LaunchedEffect(Unit) {
        if (!ptyState.running && ptyState.output.isEmpty()) {
            AikoPtySession.start(ctx)
        }
    }
    LaunchedEffect(ptyState.output.length) {
        ptyScroll.scrollTo(ptyScroll.maxValue)
    }
    var hasCrashReport by remember { mutableStateOf(crashFile.exists()) }

    var command by rememberSaveable { mutableStateOf("id && pwd && ls -la") }
    var useShizuku by rememberSaveable { mutableStateOf(false) }
    var runningCmd by remember { mutableStateOf(false) }
    var shellOutput by rememberSaveable { mutableStateOf("") }
    var jsCode by rememberSaveable { mutableStateOf("const nums = [1, 2, 3, 4]; nums.reduce((a, b) => a + b, 0)") }
    var runningJs by remember { mutableStateOf(false) }
    var jsOutput by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Lab & Shell",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // Native JNI PTY Interactive Terminal Card (libaiko_pty.so)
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
                        text = "Native PTY Terminal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (ptyState.running) "PID ${ptyState.pid} · LIVE" else "STOPPED",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ptyState.running) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!ptyState.error.isNullOrBlank()) {
                    Text(
                        text = ptyState.error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1116))
                        .padding(10.dp)
                        .verticalScroll(ptyScroll)
                ) {
                    Text(
                        text = ptyState.output.ifBlank { "Starting native PTY..." },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFD6F5D6)
                    )
                }

                OutlinedTextField(
                    value = ptyInput,
                    onValueChange = { ptyInput = it },
                    label = { Text("Terminal input (stdin)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = ptyState.running,
                        onClick = {
                            val line = ptyInput
                            ptyInput = ""
                            AikoPtySession.writeLine(line)
                        }
                    ) { Text("Send") }

                    OutlinedButton(
                        enabled = ptyState.running,
                        onClick = { AikoPtySession.sendCtrlC() }
                    ) { Text("Ctrl+C") }

                    OutlinedButton(
                        enabled = ptyState.running,
                        onClick = { AikoPtySession.clear() }
                    ) { Text("Clear") }

                    OutlinedButton(
                        onClick = { AikoPtySession.start(ctx) }
                    ) { Text(if (ptyState.running) "Restart" else "Start") }
                }
            }
        }

        // Interactive Local / Shizuku Shell Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("In-App Shell Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useShizuku,
                        onClick = { useShizuku = false },
                        label = { Text("Local Shell") }
                    )
                    FilterChip(
                        selected = useShizuku,
                        onClick = { useShizuku = true },
                        label = { Text("Shizuku (${engine.shizukuState})") }
                    )
                }

                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("Command") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !runningCmd && command.isNotBlank(),
                        onClick = {
                            runningCmd = true
                            scope.launch {
                                val res = AikoEngine.runShell(command.trim(), useShizuku)
                                shellOutput = buildString {
                                    append("[${res.backend}] exit=${res.exitCode} (${res.durationMs}ms)\n")
                                    if (!res.error.isNullOrBlank()) append("error: ${res.error}\n")
                                    if (res.stdout.isNotBlank()) append(res.stdout)
                                    if (res.stderr.isNotBlank()) append("\n[stderr]\n${res.stderr}")
                                }.trim()
                                runningCmd = false
                            }
                        }
                    ) { Text(if (runningCmd) "Running..." else "Run") }

                    if (shellOutput.isNotBlank()) {
                        OutlinedButton(onClick = { shellOutput = "" }) { Text("Clear") }
                    }
                }

                if (shellOutput.isNotBlank()) {
                    Text(
                        text = shellOutput.take(4000),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        AikoCodeEditorCard()

        // QuickJS Code-Mode Sandbox Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("QuickJS Code-Mode Sandbox", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = jsCode,
                    onValueChange = { jsCode = it },
                    label = { Text("JavaScript") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !runningJs && jsCode.isNotBlank(),
                        onClick = {
                            runningJs = true
                            scope.launch {
                                jsOutput = AikoEngine.runJs(jsCode.trim())
                                runningJs = false
                            }
                        }
                    ) { Text(if (runningJs) "Running..." else "Run JS") }
                    if (jsOutput.isNotBlank()) {
                        OutlinedButton(onClick = { jsOutput = "" }) { Text("Clear") }
                    }
                }
                if (jsOutput.isNotBlank()) {
                    Text(
                        text = jsOutput.take(3000),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Workspace Files Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Workspace Files (${engine.workspaceFiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { AikoEngine.refreshDeviceStatus() }) { Text("Refresh") }
                }
                if (engine.workspaceFiles.isEmpty()) {
                    Text(
                        text = "Workspace is empty. Agent file_write and shell commands store files here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    engine.workspaceFiles.take(25).forEach { entry ->
                        Text(entry, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        // Linux Rootfs, Go Bridge & X11 Card
        var rootfsStatus by remember { mutableStateOf(AikoLinuxBootstrap.inspect(ctx)) }
        var rootfsBusy by remember { mutableStateOf(false) }
        var rootfsProgress by remember { mutableStateOf("") }
        var bridgeStatus by remember { mutableStateOf<com.suvo.aiko.linux.BridgeStatus?>(null) }
        var x11Status by remember { mutableStateOf<com.suvo.aiko.linux.X11SessionStatus?>(null) }
        var linuxOpMsg by remember { mutableStateOf("") }

        LaunchedEffect(Unit) {
            bridgeStatus = AikoBridgeController.status(ctx)
            x11Status = AikoX11Manager.inspect(ctx)
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Linux Rootfs, Go Bridge & X11",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Alpine: ${if (rootfsStatus.installed) "${rootfsStatus.release} (${rootfsStatus.arch}, ${rootfsStatus.fileCount} files)" else "Not installed (${rootfsStatus.arch})"}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (rootfsProgress.isNotEmpty()) {
                    Text(text = rootfsProgress, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !rootfsBusy,
                        onClick = {
                            rootfsBusy = true
                            scope.launch {
                                val res = AikoLinuxBootstrap.install(ctx) { msg ->
                                    scope.launch(Dispatchers.Main) { rootfsProgress = msg }
                                }
                                res.onSuccess { st ->
                                    rootfsStatus = st
                                    linuxOpMsg = "Alpine ${st.release} installed (${st.fileCount} files)"
                                }.onFailure { e ->
                                    linuxOpMsg = "Install error: ${e.message}"
                                }
                                rootfsBusy = false
                            }
                        }
                    ) { Text(if (rootfsBusy) "Installing..." else if (rootfsStatus.installed) "Reinstall Alpine" else "Install Alpine") }
                    if (rootfsStatus.installed) {
                        OutlinedButton(
                            enabled = !rootfsBusy,
                            onClick = {
                                scope.launch {
                                    AikoLinuxBootstrap.remove(ctx)
                                    rootfsStatus = AikoLinuxBootstrap.inspect(ctx)
                                    linuxOpMsg = "Alpine rootfs removed"
                                }
                            }
                        ) { Text("Remove") }
                    }
                }

                val bSt = bridgeStatus
                Text(
                    text = "Go Bridge: ${if (bSt?.running == true) "Running on :${bSt.port}" else if (bSt?.binaryExists == true) "Stopped (binary ready)" else "Stopped (binary built by CI)"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                if (bSt?.running == true) {
                                    bridgeStatus = AikoBridgeController.stop(ctx)
                                    linuxOpMsg = "Go bridge stopped"
                                } else {
                                    AikoBridgeController.start(ctx).onSuccess { st ->
                                        bridgeStatus = st
                                        linuxOpMsg = if (st.healthJson.isNotEmpty()) st.healthJson else "Go bridge started"
                                    }.onFailure { e ->
                                        linuxOpMsg = "Bridge error: ${e.message}"
                                    }
                                }
                            }
                        }
                    ) { Text(if (bSt?.running == true) "Stop Bridge" else "Start Bridge") }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val st = AikoBridgeController.status(ctx)
                                bridgeStatus = st
                                linuxOpMsg = st.healthJson.ifEmpty { "Bridge running=${st.running}" }
                            }
                        }
                    ) { Text("Health") }
                }

                val xSt = x11Status
                Text(
                    text = "X11 (${xSt?.display ?: ":0"}): running=${xSt?.processRunning == true}, socket=${xSt?.socketDetected == true}, tcp6000=${xSt?.tcp6000Listening == true}",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                if (xSt?.processRunning == true) {
                                    x11Status = AikoX11Manager.stopSession(ctx)
                                    linuxOpMsg = "X11 session stopped"
                                } else {
                                    AikoX11Manager.startSession(ctx).onSuccess { st ->
                                        x11Status = st
                                        linuxOpMsg = "X11 prepared (${st.display})"
                                    }.onFailure { e ->
                                        linuxOpMsg = "X11 error: ${e.message}"
                                    }
                                }
                            }
                        }
                    ) { Text(if (xSt?.processRunning == true) "Stop X11" else "Start X11") }
                }

                if (linuxOpMsg.isNotEmpty()) {
                    Text(text = linuxOpMsg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // SSH Remote Terminal Card
        var sshHost by rememberSaveable { mutableStateOf("") }
        var sshPort by rememberSaveable { mutableStateOf("22") }
        var sshUser by rememberSaveable { mutableStateOf("") }
        var sshPass by rememberSaveable { mutableStateOf("") }
        var sshCmd by rememberSaveable { mutableStateOf("") }
        var sshOutput by remember { mutableStateOf("Disconnected") }
        var sshConnected by remember { mutableStateOf(false) }
        var sshBusy by remember { mutableStateOf(false) }
        var sshBackend by remember { mutableStateOf<AikoSshTerminalBackend?>(null) }

        DisposableEffect(Unit) {
            onDispose {
                val active = sshBackend
                sshBackend = null
                if (active != null) {
                    scope.launch(Dispatchers.IO) { active.close() }
                }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (sshConnected) "SSH Terminal (Connected)" else "SSH Remote Terminal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sshConnected) {
                        OutlinedButton(
                            onClick = {
                                val active = sshBackend
                                sshBackend = null
                                sshConnected = false
                                scope.launch {
                                    withContext(Dispatchers.IO) { active?.close() }
                                    sshOutput = (sshOutput + "\n[disconnected]").takeLast(4000)
                                }
                            }
                        ) { Text("Disconnect") }
                    } else {
                        Button(
                            enabled = !sshBusy && sshHost.isNotBlank() && sshUser.isNotBlank(),
                            onClick = {
                                sshBusy = true
                                val portNum = sshPort.trim().toIntOrNull() ?: 22
                                val opts = AikoSshOpenOptions(
                                    host = sshHost.trim(),
                                    port = portNum,
                                    username = sshUser.trim(),
                                    auth = AikoSshAuth.Password(sshPass)
                                )
                                val backend = AikoSshTerminalBackend(opts, scope)
                                sshBackend = backend
                                scope.launch {
                                    val started = withContext(Dispatchers.IO) { backend.start() }
                                    when (started) {
                                        is AikoSshStartResult.Started -> {
                                            sshConnected = true
                                            sshOutput = "[connected to ${opts.username}@${opts.host}:${opts.port}]\n"
                                            scope.launch {
                                                backend.output.collect { bytes ->
                                                    val chunk = bytes.toString(Charsets.UTF_8)
                                                    sshOutput = (sshOutput + chunk).takeLast(4000)
                                                }
                                            }
                                        }
                                        is AikoSshStartResult.Failed -> {
                                            sshConnected = false
                                            sshBackend = null
                                            sshOutput = "SSH error: ${started.failure.message ?: started.failure.javaClass.simpleName}"
                                        }
                                    }
                                    sshBusy = false
                                }
                            }
                        ) { Text(if (sshBusy) "Connecting..." else "Connect") }
                    }
                }

                if (!sshConnected) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sshHost,
                            onValueChange = { sshHost = it },
                            modifier = Modifier.weight(2f),
                            singleLine = true,
                            label = { Text("Host / IP") }
                        )
                        OutlinedTextField(
                            value = sshPort,
                            onValueChange = { sshPort = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Port") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sshUser,
                            onValueChange = { sshUser = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Username") }
                        )
                        OutlinedTextField(
                            value = sshPass,
                            onValueChange = { sshPass = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Password") }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = sshCmd,
                            onValueChange = { sshCmd = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Command (e.g. ls -la)") }
                        )
                        Button(
                            enabled = sshCmd.isNotBlank(),
                            onClick = {
                                val line = sshCmd + "\n"
                                sshCmd = ""
                                val active = sshBackend ?: return@Button
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) { active.send(line) }
                                    if (res is AikoSshSendResult.Failed) {
                                        sshOutput = (sshOutput + "\n[send failed: ${res.failure.message}]").takeLast(4000)
                                    }
                                }
                            }
                        ) { Text("Send") }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 180.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(10.dp)
                ) {
                    Text(
                        text = sshOutput,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Runtime Diagnostics Card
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
    val notes by NotesRepository.notes.collectAsState()
    var noteTitle by rememberSaveable { mutableStateOf("") }
    var noteBody by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AikoMiniAppRuntimeCard()
        var teamName by remember { mutableStateOf("") }
        var teamPurpose by remember { mutableStateOf("") }
        var teamsTick by remember { mutableIntStateOf(0) }
        val teams = remember(teamsTick) { AikoEngine.listTeams() }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Agent Teams (${teams.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = teamName,
                    onValueChange = { teamName = it },
                    label = { Text("Team name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = teamPurpose,
                    onValueChange = { teamPurpose = it },
                    label = { Text("Purpose (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (teamName.isNotBlank()) {
                            AikoEngine.createTeam(teamName, teamPurpose)
                            teamName = ""
                            teamPurpose = ""
                            teamsTick++
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create Team")
                }
                teams.take(5).forEach { t ->
                    Text(
                        text = "• ${t.name}" + if (t.purpose.isNotBlank()) " — ${t.purpose}" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tasks, Notes & Memory",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = { AikoEngine.refreshAll() }) { Text("Refresh") }
        }

        // Persistent Notes card (Repo 3 NotesRepository)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Notes (${notes.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text("Note title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    label = { Text("Note text") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = noteTitle.isNotBlank() || noteBody.isNotBlank(),
                    onClick = {
                        NotesRepository.create(
                            kind = NoteKind.NOTE,
                            title = noteTitle.trim(),
                            text = noteBody.trim()
                        )
                        noteTitle = ""
                        noteBody = ""
                    }
                ) { Text("Save Note") }

                notes.take(15).forEach { note ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = (if (note.pinned) "[Pinned] " else "") + note.title.ifBlank { "Untitled" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            if (note.text.isNotBlank()) {
                                Text(
                                    text = note.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row {
                            TextButton(onClick = {
                                NotesRepository.update(note.id) { it.copy(pinned = !it.pinned) }
                            }) { Text(if (note.pinned) "Unpin" else "Pin") }
                            TextButton(onClick = { NotesRepository.delete(note.id) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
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

        val autoCtx = LocalContext.current
        val autoScope = rememberCoroutineScope()
        var localSkills by remember { mutableStateOf<List<AikoAgentSkill>>(emptyList()) }
        var skillName by rememberSaveable { mutableStateOf("") }
        var skillDesc by rememberSaveable { mutableStateOf("") }
        var skillBody by rememberSaveable { mutableStateOf("") }
        var projectSnaps by remember { mutableStateOf<List<AikoProjectCheckpointSummary>>(emptyList()) }
        var snapLabel by rememberSaveable { mutableStateOf("") }
        var snapStatus by remember { mutableStateOf("Snapshots copy workspace files locally for rollback.") }

        LaunchedEffect(Unit) {
            localSkills = withContext(Dispatchers.IO) { AikoAgentSkillsManager.list(autoCtx) }
            projectSnaps = withContext(Dispatchers.IO) { AikoProjectCheckpoints.list(autoCtx, AikoEngine.workspaceRoot()) }
        }

        // Local Agent Skills Manager Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Agent Skills (${localSkills.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = skillName,
                    onValueChange = { skillName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Skill name") }
                )
                OutlinedTextField(
                    value = skillDesc,
                    onValueChange = { skillDesc = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Description") }
                )
                OutlinedTextField(
                    value = skillBody,
                    onValueChange = { skillBody = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                    label = { Text("Instructions (SKILL.md body)") }
                )
                Button(
                    enabled = skillName.isNotBlank() && skillBody.isNotBlank(),
                    onClick = {
                        val n = skillName.trim()
                        val d = skillDesc.trim()
                        val b = skillBody.trim()
                        autoScope.launch {
                            val res = withContext(Dispatchers.IO) { AikoAgentSkillsManager.save(autoCtx, n, d, b) }
                            localSkills = withContext(Dispatchers.IO) { AikoAgentSkillsManager.list(autoCtx) }
                            if (res.isSuccess) {
                                skillName = ""
                                skillDesc = ""
                                skillBody = ""
                                Toast.makeText(autoCtx, "Saved skill", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) { Text("Save Skill") }

                localSkills.forEach { sk ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(sk.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (sk.description.isNotBlank()) {
                                Text(sk.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sk.enabled,
                            onCheckedChange = { on ->
                                autoScope.launch {
                                    withContext(Dispatchers.IO) { AikoAgentSkillsManager.setEnabled(autoCtx, sk.id, on) }
                                    localSkills = withContext(Dispatchers.IO) { AikoAgentSkillsManager.list(autoCtx) }
                                }
                            }
                        )
                        TextButton(
                            onClick = {
                                autoScope.launch {
                                    withContext(Dispatchers.IO) { AikoAgentSkillsManager.delete(autoCtx, sk.id) }
                                    localSkills = withContext(Dispatchers.IO) { AikoAgentSkillsManager.list(autoCtx) }
                                }
                            }
                        ) { Text("Delete") }
                    }
                }
            }
        }

        // Workspace Project Checkpoints Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Project Checkpoints (${projectSnaps.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(snapStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = snapLabel,
                        onValueChange = { snapLabel = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Snapshot label...") }
                    )
                    Button(
                        onClick = {
                            val dir = AikoEngine.workspaceRoot()
                            if (dir == null) {
                                snapStatus = "Workspace not initialized yet."
                                return@Button
                            }
                            val lbl = snapLabel.trim()
                            autoScope.launch {
                                val res = withContext(Dispatchers.IO) { AikoProjectCheckpoints.create(autoCtx, dir, lbl) }
                                projectSnaps = withContext(Dispatchers.IO) { AikoProjectCheckpoints.list(autoCtx, dir) }
                                snapStatus = res.fold(
                                    onSuccess = { s ->
                                        snapLabel = ""
                                        "Saved ${s.id} (${s.fileCount} files, ${s.totalBytes} B)"
                                    },
                                    onFailure = { e -> "Snapshot failed: ${e.message}" }
                                )
                            }
                        }
                    ) { Text("Snapshot") }
                }

                projectSnaps.take(6).forEach { snap ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(snap.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${snap.id} • ${snap.fileCount} files • ${snap.kind}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                autoScope.launch {
                                    val res = withContext(Dispatchers.IO) { AikoProjectCheckpoints.restore(autoCtx, snap.id) }
                                    projectSnaps = withContext(Dispatchers.IO) { AikoProjectCheckpoints.list(autoCtx, AikoEngine.workspaceRoot()) }
                                    snapStatus = res.fold(
                                        onSuccess = { r -> "Restored ${r.restoredCount} files (removed ${r.deletedCount})" },
                                        onFailure = { e -> "Restore failed: ${e.message}" }
                                    )
                                }
                            }
                        ) { Text("Restore") }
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

        LaunchedEffect(Unit) {
            WorkPower.init(ctx)
        }
        val powerStatus by WorkPower.status.collectAsState()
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
                    Text("CPU & Wi-Fi Keep-Alive Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (powerStatus.manual) "Manual WakeLock active (prevents sleep during agent runs)" else "Inactive — toggle to keep CPU/Wi-Fi awake",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = powerStatus.manual,
                    onCheckedChange = { enabled ->
                        WorkPower.init(ctx)
                        WorkPower.setManual(enabled)
                    }
                )
            }
        }

        var backupFiles by remember { mutableStateOf<List<File>>(emptyList()) }
        var backupStatus by remember { mutableStateOf("Ready to export or restore conversation ZIP archives.") }
        var backupBusy by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            backupFiles = withContext(Dispatchers.IO) { AikoConversationBackup.listBackups(ctx) }
        }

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
                        text = "Conversation Backup (${backupFiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        enabled = !backupBusy,
                        onClick = {
                            backupBusy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { AikoConversationBackup.exportZip(ctx) }
                                val list = withContext(Dispatchers.IO) { AikoConversationBackup.listBackups(ctx) }
                                backupFiles = list
                                backupStatus = res.fold(
                                    onSuccess = { f -> "Exported ${f.name} (${f.length()} B)" },
                                    onFailure = { e -> "Export failed: ${e.message ?: e.javaClass.simpleName}" }
                                )
                                backupBusy = false
                            }
                        }
                    ) { Text("Export ZIP") }
                }

                Text(
                    text = backupStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (backupFiles.isNotEmpty()) {
                    backupFiles.take(5).forEach { file ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${file.length()} B",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    enabled = !backupBusy,
                                    onClick = {
                                        backupBusy = true
                                        scope.launch {
                                            val info = withContext(Dispatchers.IO) {
                                                AikoConversationBackup.inspectZip(file)
                                            }
                                            backupStatus = "${file.name}: ${info.message}"
                                            backupBusy = false
                                        }
                                    }
                                ) { Text("Inspect") }
                                TextButton(
                                    enabled = !backupBusy,
                                    onClick = {
                                        backupBusy = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                AikoConversationBackup.restoreZip(ctx, file)
                                            }
                                            res.fold(
                                                onSuccess = { count ->
                                                    AikoEngine.syncFromBackupDb { added ->
                                                        scope.launch(Dispatchers.Main) {
                                                            backupStatus = "Restored $count chats from ${file.name} ($added synced to Chat)"
                                                            backupBusy = false
                                                        }
                                                    }
                                                },
                                                onFailure = { e ->
                                                    backupStatus = "Restore failed: ${e.message ?: e.javaClass.simpleName}"
                                                    backupBusy = false
                                                }
                                            )
                                        }
                                    }
                                ) { Text("Restore") }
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

        // Offline AI & Voice Models Card
        var offlineModels by remember { mutableStateOf(AikoOfflineModelManager.listStates(ctx)) }
        var downloadingId by remember { mutableStateOf<String?>(null) }
        var modelStatusMsg by remember { mutableStateOf("") }
        val micGranted = remember { AikoOfflineVoiceCapture.hasMicPermission(ctx) }
        val savedVoiceCount = remember(modelStatusMsg) { AikoOfflineVoiceCapture.listCaptures(ctx).size }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Offline AI & Voice Models",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Mic Permission: ${if (micGranted) "Granted" else "Not granted"} | Saved 16kHz WAV Clips: $savedVoiceCount",
                    style = MaterialTheme.typography.bodySmall
                )
                offlineModels.forEach { st ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(st.spec.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (st.installed) "${st.spec.kind.name} • Installed (${st.sizeBytes / (1024 * 1024)} MB)" else "${st.spec.kind.name} • ~${st.spec.approxSizeMb} MB",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (st.installed) {
                            OutlinedButton(
                                enabled = downloadingId == null,
                                onClick = {
                                    AikoOfflineModelManager.delete(ctx, st.spec.id)
                                    offlineModels = AikoOfflineModelManager.listStates(ctx)
                                    modelStatusMsg = "Deleted ${st.spec.name}"
                                }
                            ) { Text("Delete") }
                        } else {
                            Button(
                                enabled = downloadingId == null,
                                onClick = {
                                    downloadingId = st.spec.id
                                    modelStatusMsg = "Downloading ${st.spec.name}..."
                                    scope.launch {
                                        val res = AikoOfflineModelManager.download(ctx, st.spec.id)
                                        res.onSuccess {
                                            offlineModels = AikoOfflineModelManager.listStates(ctx)
                                            modelStatusMsg = "Downloaded ${st.spec.name}"
                                        }.onFailure { e ->
                                            modelStatusMsg = "Error: ${e.message}"
                                        }
                                        downloadingId = null
                                    }
                                }
                            ) { Text(if (downloadingId == st.spec.id) "..." else "Download") }
                        }
                    }
                }
                if (modelStatusMsg.isNotEmpty()) {
                    Text(text = modelStatusMsg, style = MaterialTheme.typography.bodySmall)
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
}
