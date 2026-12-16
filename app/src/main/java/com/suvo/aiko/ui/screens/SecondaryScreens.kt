package com.suvo.aiko.ui.screens

import android.content.Intent
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.ui.viewinterop.AndroidView
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.core.*
import com.suvo.aiko.core.AikoModels.ThemeMode
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ProviderPreset(
    val id: String, val name: String, val protocol: String, val endpoint: String, val defaultModel: String
)

private val ProviderPresets = listOf(
    ProviderPreset("openai", "OpenAI", "openai", "https://api.openai.com/v1/chat/completions", "gpt-4o-mini"),
    ProviderPreset("anthropic", "Anthropic", "anthropic", "https://api.anthropic.com/v1/messages", "claude-3-5-sonnet-latest"),
    ProviderPreset("gemini", "Gemini", "gemini", "https://generativelanguage.googleapis.com/v1beta/", "gemini-2.5-flash"),
    ProviderPreset("openrouter", "OpenRouter", "openai", "https://openrouter.ai/api/v1/chat/completions", "google/gemini-2.5-flash"),
    ProviderPreset("deepseek", "DeepSeek", "openai", "https://api.deepseek.com/chat/completions", "deepseek-chat"),
    ProviderPreset("custom", "Custom", "openai", "https://", "custom-model"),
)

@Composable
fun ModelsScreen(vm: AikoViewModel, onBack: () -> Unit) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()

    var showEditor by remember { mutableStateOf(state.llmConfigs.isEmpty()) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var selectedPreset by remember { mutableStateOf(ProviderPresets.first()) }
    var name by remember { mutableStateOf(selectedPreset.name) }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(selectedPreset.defaultModel) }
    var endpoint by remember { mutableStateOf(selectedPreset.endpoint) }
    var showKey by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Models & API Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Add, "Add Provider", onClick = {
                    editingId = null
                    selectedPreset = ProviderPresets.first()
                    name = selectedPreset.name
                    endpoint = selectedPreset.endpoint
                    model = selectedPreset.defaultModel
                    apiKey = ""
                    showEditor = true
                })
            },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showEditor) {
                item(key = "editor") {
                    Column(
                        modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(if (editingId == null) "Connect BYOK Provider" else "Edit Provider", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ProviderPresets, key = { it.id }) { preset ->
                                val sel = preset.id == selectedPreset.id
                                AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = {
                                    selectedPreset = preset
                                    if (editingId == null) name = preset.name
                                    endpoint = preset.endpoint
                                    model = preset.defaultModel
                                }) {
                                    Text(preset.name, style = MaterialTheme.typography.labelMedium, color = if (sel) c.onPrimaryCta else c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                        AikoTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            placeholder = "API Key",
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailing = {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(18.dp).clickable { showKey = !showKey },
                                )
                            },
                        )
                        AikoTextField(value = model, onValueChange = { model = it }, placeholder = "Model ID")
                        AikoTextField(value = endpoint, onValueChange = { endpoint = it }, placeholder = "Endpoint URL")
                        AikoTextField(value = name, onValueChange = { name = it }, placeholder = "Label")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AikoPill(bg = c.primaryCta, onClick = {
                                if (apiKey.isBlank() || model.isBlank() || endpoint.isBlank()) {
                                    Toast.makeText(context, "Enter API key, model, and endpoint", Toast.LENGTH_SHORT).show()
                                    return@AikoPill
                                }
                                vm.saveLlmConfig(editingId, name.ifBlank { selectedPreset.name }, selectedPreset.id, selectedPreset.protocol, endpoint, apiKey, model)
                                showEditor = false
                                Toast.makeText(context, "Saved & activated $model", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Save & Activate", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                            }
                            if (state.llmConfigs.isNotEmpty()) {
                                AikoPill(onClick = { showEditor = false }) {
                                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = c.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "saved_hdr") {
                Text("Saved Configurations (${state.llmConfigs.size})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            }
            items(state.llmConfigs, key = { it.id }) { cfg ->
                val isActive = cfg.id == state.activeConfigId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isActive) c.accentContainer else c.surface)
                        .clickable {
                            vm.activateLlmConfig(cfg.id)
                            Toast.makeText(context, "Active model: ${cfg.model}", Toast.LENGTH_SHORT).show()
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cfg.name} ${if (isActive) "· ACTIVE" else ""}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("${cfg.model} · ${cfg.protocol}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        editingId = cfg.id
                        selectedPreset = ProviderPresets.firstOrNull { it.id == cfg.providerId } ?: ProviderPresets.last()
                        name = cfg.name
                        apiKey = cfg.apiKey
                        model = cfg.model
                        endpoint = cfg.endpoint
                        showEditor = true
                    }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { vm.deleteLlmConfig(cfg.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TeachByDemoScreen(vm: AikoViewModel, onBack: () -> Unit, onRunPlaybook: (String) -> Unit) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var title by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Teach by Demo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "recorder_card") {
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (AikoAccessibilityService.isConnected()) "Accessibility Connected" else "Enable Aiko Accessibility to record taps",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (AikoAccessibilityService.isConnected()) c.success else c.danger,
                    )
                    AikoTextField(value = title, onValueChange = { title = it }, placeholder = "Playbook Title")
                    if (!state.isRecordingDemo) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AikoPill(bg = c.primaryCta, onClick = {
                                TeachByDemoEngine.startRecording(title)
                                vm.refreshState()
                                Toast.makeText(context, "Recording started — perform steps in target app", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Start Recording", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                            AikoPill(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    Toast.makeText(context, "Could not open Accessibility Settings", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Text("A11y Settings", style = MaterialTheme.typography.labelLarge, color = c.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                        }
                    } else {
                        Text("Recording live… ${state.recordedSteps.size} steps captured", style = MaterialTheme.typography.bodySmall, color = c.accent)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AikoPill(bg = c.danger, onClick = {
                                val saved = TeachByDemoEngine.stopAndSave(title)
                                title = ""
                                vm.refreshState()
                                Toast.makeText(context, if (saved != null) "Saved \"${saved.title}\" (${saved.steps.size} steps)" else "No steps captured", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Stop & Save", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                            AikoPill(onClick = { TeachByDemoEngine.cancelRecording(); vm.refreshState() }) {
                                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = c.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                        }
                    }
                }
            }

            item(key = "pb_hdr") {
                Text("Saved Playbooks (${state.playbooks.size})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            }
            items(state.playbooks, key = { it.id }) { pb ->
                Row(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pb.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("${pb.steps.size} recorded steps", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    AikoPill(bg = c.accentContainer, onClick = { onRunPlaybook(pb.toReplayPrompt()) }) {
                        Text("Run", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    IconButton(onClick = { vm.deletePlaybook(pb.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private data class InstalledAppTile(
    val label: String,
    val pkg: String,
    val icon: ImageBitmap?,
)

@Composable
fun VirtualDisplayScreen(vm: AikoViewModel, onBack: () -> Unit) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val vd = remember { VirtualDisplayController.get() }
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppTile>>(emptyList()) }
    var appQuery by remember { mutableStateOf("") }
    DisposableEffect(vd) {
        val listener = Runnable { vm.refreshState() }
        vd.addShizukuStateListener(listener)
        onDispose { vd.removeShizukuStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(intent, 0)
                    .distinctBy { it.activityInfo.packageName }
                    .sortedBy { it.loadLabel(pm).toString().lowercase() }
                    .map { ri ->
                        val bmp = runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                        InstalledAppTile(
                            label = ri.loadLabel(pm).toString(),
                            pkg = ri.activityInfo.packageName,
                            icon = bmp,
                        )
                    }
            }.getOrDefault(emptyList())
        }
    }

    val filteredApps = remember(apps, appQuery) {
        if (appQuery.isBlank()) apps
        else apps.filter { it.label.contains(appQuery, true) || it.pkg.contains(appQuery, true) }
    }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Phone Use · Virtual Display", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
        )
        AikoDivider()

        var permTick by remember { mutableIntStateOf(0) }
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val obs = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    permTick++
                    vm.refreshState()
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
        }
        val overlayGranted = remember(permTick, state.floatingPreviewActive) { Settings.canDrawOverlays(context) }
        val a11yGranted = remember(permTick, state.activeVirtualDisplayId) { AikoAccessibilityService.isConnected() }
        val shizukuGranted = remember(permTick, state.activeVirtualDisplayId) { vd.isShizukuReady }
        val scope = rememberCoroutineScope()

        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!shizukuGranted || !overlayGranted || !a11yGranted) {
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Required Permissions", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!shizukuGranted) {
                            AikoPill(bg = c.accentContainer, onClick = {
                                if (vd.isShizukuBinderAlive) vd.requestShizukuPermission(1001)
                                else {
                                    runCatching {
                                        val i = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                                        if (i != null) context.startActivity(i)
                                        else Toast.makeText(context, "Install & start Shizuku app first", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) {
                                Text("Grant Shizuku", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                        if (!overlayGranted) {
                            AikoPill(bg = c.accentContainer, onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                }
                            }) {
                                Text("Grant Overlay", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                        if (!a11yGranted) {
                            AikoPill(bg = c.accentContainer, onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            }) {
                                Text("Grant A11y", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }
            Text(
                text = "Display: ${if (state.activeVirtualDisplayId > 0) "#${state.activeVirtualDisplayId}" else "Idle"} · Shizuku: ${if (shizukuGranted) "Ready" else "Needed"} · A11y: ${if (a11yGranted) "On" else "Off"}",
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
            )
            // Live Interactive Virtual Display Mirror Surface (tap + swipe forwards coordinates via input -d)
            if (state.activeVirtualDisplayId > 0) {
                val vdRatio = (vd.currentWidth.toFloat() / vd.currentHeight.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.floatingPreviewActive) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0A0D14))
                                .padding(vertical = 22.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Live in Floating Preview (Display #${state.activeVirtualDisplayId})",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0),
                            )
                            AikoPill(bg = c.accentContainer, onClick = {
                                FloatingPreviewService.stop(context)
                                vm.refreshState()
                            }) {
                                Text("Bring Preview Back Here", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    } else {
                    Box(
                        modifier = Modifier
                            .height(280.dp)
                            .aspectRatio(vdRatio)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0D14)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Virtual Display #${state.activeVirtualDisplayId}\nTap an app below to launch",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center,
                        )
                        AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                isOpaque = false
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                        st.setDefaultBufferSize(vd.currentWidth, vd.currentHeight)
                                        setTransform(android.graphics.Matrix())
                                        vd.attachPreviewSurface(ctx, Surface(st))
                                    }
                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                        st.setDefaultBufferSize(vd.currentWidth, vd.currentHeight)
                                        setTransform(android.graphics.Matrix())
                                    }
                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        vd.detachPreviewSurface()
                                        return true
                                    }
                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                                }
                                var downX = 0f
                                var downY = 0f
                                var downTime = 0L
                                setOnTouchListener { v, ev ->
                                    if (v.width > 0 && v.height > 0) {
                                        if (ev.action == MotionEvent.ACTION_DOWN) {
                                            downX = ev.x; downY = ev.y; downTime = System.currentTimeMillis()
                                        } else if (ev.action == MotionEvent.ACTION_UP) {
                                            val dx = ev.x - downX
                                            val dy = ev.y - downY
                                            val x1 = ((downX / v.width) * vd.currentWidth).toInt()
                                            val y1 = ((downY / v.height) * vd.currentHeight).toInt()
                                            val x2 = ((ev.x / v.width) * vd.currentWidth).toInt()
                                            val y2 = ((ev.y / v.height) * vd.currentHeight).toInt()
                                            if (kotlin.math.hypot(dx.toDouble(), dy.toDouble()) < 18.0) {
                                                vd.dispatchTapAsync(x2, y2)
                                            } else {
                                                val dur = (System.currentTimeMillis() - downTime).coerceIn(120L, 800L).toInt()
                                                vd.dispatchSwipeAsync(x1, y1, x2, y2, dur)
                                            }
                                        }
                                    }
                                    true
                                }
                            }
                        },
                    )
                    }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AikoPill(onClick = { vd.dispatchKeyEventAsync(4) }) {
                        Text("Back", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    AikoPill(onClick = { vd.dispatchKeyEventAsync(3) }) {
                        Text("Home", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    AikoPill(onClick = { vd.dispatchKeyEventAsync(187) }) {
                        Text("Recents", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    AikoPill(onClick = {
                        val res = vd.toggleOrientation()
                        vm.refreshState()
                        Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Rotate", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    AikoPill(bg = c.dangerContainer, onClick = {
                        vd.releaseVirtualDisplay()
                        FloatingPreviewService.stop(context)
                        vm.refreshState()
                        Toast.makeText(context, "Virtual Display stopped", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Stop VD", style = MaterialTheme.typography.labelSmall, color = c.danger, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AikoPill(bg = c.primaryCta, onClick = {
                    val id = vd.ensureVirtualDisplay(context)
                    vm.refreshState()
                    Toast.makeText(context, if (id > 0) "Virtual Display #$id active" else "Display creation failed", Toast.LENGTH_SHORT).show()
                }) {
                    Text(if (state.activeVirtualDisplayId > 0) "Display #${state.activeVirtualDisplayId}" else "Start Display", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                AikoPill(onClick = {
                    if (state.floatingPreviewActive) {
                        FloatingPreviewService.stop(context)
                    } else {
                        val vdId = if (vd.activeDisplayId > 0) vd.activeDisplayId else vd.ensureVirtualDisplay(context)
                        if (vdId <= 0) {
                            Toast.makeText(context, "Virtual Display creation failed", Toast.LENGTH_SHORT).show()
                        } else {
                            val started = FloatingPreviewService.start(context, "Virtual Display #$vdId")
                            if (!started) {
                                Toast.makeText(context, "Enable 'Display over other apps' for Aiko", Toast.LENGTH_SHORT).show()
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                }
                            }
                        }
                    }
                    vm.refreshState()
                }) {
                    Text(if (state.floatingPreviewActive) "Stop Preview" else "Floating Preview", style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                if (!vd.isShizukuReady) {
                    AikoPill(bg = c.accentContainer, onClick = {
                        if (vd.isShizukuBinderAlive) vd.requestShizukuPermission(1001)
                        else Toast.makeText(context, "Start Shizuku app first", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Shizuku", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }
            AikoTextField(value = appQuery, onValueChange = { appQuery = it }, placeholder = "Search installed apps (${apps.size})…")
        }
        AikoDivider()

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filteredApps, key = { it.pkg }) { tile ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface)
                        .clickable {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) { vd.launchAppOnVirtualDisplay(context, tile.pkg) }
                                vm.refreshState()
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (tile.icon != null) {
                        Image(
                            bitmap = tile.icon,
                            contentDescription = tile.label,
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = c.accent, modifier = Modifier.size(28.dp))
                    }
                    Text(tile.label, style = MaterialTheme.typography.labelSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun EngineScreen(
    vm: AikoViewModel,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsState()

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Engine & Runtime", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "native_status") {
                var diagResult by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("C++17 Native JNI Engine (aiko_core.cpp)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    Text(
                        text = if (AikoNativeCore.isNativeLoaded()) "Native .so loaded: BM25, A11y prune, compaction, RGBA diff" else "Fallback active (native .so loads on device)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (AikoNativeCore.isNativeLoaded()) c.success else c.textSecondary,
                    )
                    AikoPill(bg = c.accentContainer, onClick = {
                        val t0 = System.nanoTime()
                        val pruned = AikoNativeCore.pruneAccessibilityTree("cls=Button click=1 text=Send\ncls=View click=0", 10)
                        val bm25 = AikoNativeCore.rankMemoriesBm25("kotlin android", arrayOf("Java core", "Kotlin Android Compose UI"), 1)
                        val cut = AikoNativeCore.computeCompactionCutoff(intArrayOf(800, 900, 500, 400), 1000)
                        val diff = AikoNativeCore.computeRgbaFrameDiff(byteArrayOf(0, 0, 0, -1), byteArrayOf(90, 90, 90, -1))
                        val us = (System.nanoTime() - t0) / 1000L
                        diagResult = "OK in ${us}µs · pruned=${pruned.lines().count { it.isNotBlank() }} · bm25Top=${bm25.firstOrNull()} · cut=$cut · diff=$diff"
                    }) {
                        Text("Run C++17 JNI Self-Test", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                    if (diagResult.isNotBlank()) {
                        Text(diagResult, style = MaterialTheme.typography.labelSmall, color = c.textPrimary)
                    }
                }
            }
            item(key = "theme_row") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val sel = state.themeMode == mode
                        AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { vm.setThemeMode(mode) }) {
                            Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = if (sel) c.onPrimaryCta else c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
            item(key = "telemetry_card") {
                Row(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Session Token Telemetry", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text(
                            "Prompt: ${state.totalPromptTokens} · Completion: ${state.totalCompletionTokens} · Failover: ${state.llmConfigs.size} provider(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                        )
                    }
                }
            }
            item(key = "context_files_card") {
                val fileNames = listOf("SOUL.md", "USER.md", "MEMORY.md", "AGENTS.md")
                var selectedFile by remember { mutableStateOf("SOUL.md") }
                var fileText by remember(selectedFile) { mutableStateOf(AikoSecurityGuard.readContextFile(context, selectedFile)) }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Identity & Context Files", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fileNames.forEach { fn ->
                            val sel = selectedFile == fn
                            AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { selectedFile = fn }) {
                                Text(fn.removeSuffix(".md"), style = MaterialTheme.typography.labelSmall, color = if (sel) c.onPrimaryCta else c.textPrimary, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                            }
                        }
                    }
                    AikoTextField(value = fileText, onValueChange = { fileText = it }, placeholder = "File contents…", singleLine = false, minLines = 3, maxLines = 6)
                    AikoPill(bg = c.primaryCta, onClick = {
                        val ok = AikoSecurityGuard.writeContextFile(context, selectedFile, fileText)
                        Toast.makeText(context, if (ok) "Saved $selectedFile" else "Blocked by Prompt-Injection Guard", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Save $selectedFile", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            item(key = "gateway_bridge_card") {
                var tgToken by remember(state.gatewayConfig) { mutableStateOf(state.gatewayConfig.telegramBotToken) }
                var chatId by remember(state.gatewayConfig) { mutableStateOf(state.gatewayConfig.allowedChatId) }
                var webhook by remember(state.gatewayConfig) { mutableStateOf(state.gatewayConfig.webhookUrl) }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Messaging Gateway (Telegram + Webhook)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text(state.gatewayStatus, style = MaterialTheme.typography.labelSmall, color = if (state.gatewayRunning) c.success else c.textSecondary)
                    }
                    AikoTextField(value = tgToken, onValueChange = { tgToken = it }, placeholder = "Telegram Bot Token")
                    AikoTextField(value = chatId, onValueChange = { chatId = it }, placeholder = "Allowed Chat ID (optional)")
                    AikoTextField(value = webhook, onValueChange = { webhook = it }, placeholder = "Outbound Webhook URL (optional)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AikoPill(bg = c.surfacePill, onClick = {
                            vm.saveGatewayConfig(tgToken, chatId, webhook)
                            Toast.makeText(context, "Gateway saved", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Save", style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                        AikoPill(bg = if (state.gatewayRunning) c.dangerContainer else c.primaryCta, onClick = {
                            vm.saveGatewayConfig(tgToken, chatId, webhook)
                            vm.toggleGateway(context)
                        }) {
                            Text(if (state.gatewayRunning) "Stop Gateway" else "Start Gateway", style = MaterialTheme.typography.labelMedium, color = if (state.gatewayRunning) c.danger else c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
            item(key = "agent_skills_card") {
                var skName by remember { mutableStateOf("") }
                var skTrigger by remember { mutableStateOf("") }
                var skProc by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Learned Procedural Skills (${state.agentSkills.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    if (state.agentSkills.isEmpty()) {
                        Text("Reusable workflows saved by you or the agent (auto-injected via C++17 BM25).", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    } else {
                        state.agentSkills.forEach { sk ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sk.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                    Text(sk.triggerHint.ifBlank { sk.procedure }, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Delete Skill", onClick = { vm.deleteAgentSkill(sk.id) }, tint = c.danger, size = 30.dp)
                            }
                        }
                    }
                    AikoTextField(value = skName, onValueChange = { skName = it }, placeholder = "Skill Name")
                    AikoTextField(value = skTrigger, onValueChange = { skTrigger = it }, placeholder = "When to Trigger")
                    AikoTextField(value = skProc, onValueChange = { skProc = it }, placeholder = "Procedure Steps", singleLine = false, minLines = 2, maxLines = 4)
                    AikoPill(bg = c.primaryCta, onClick = {
                        if (skName.isNotBlank() && skProc.isNotBlank()) {
                            vm.addAgentSkill(skName, skTrigger, skProc)
                            skName = ""; skTrigger = ""; skProc = ""
                        }
                    }) {
                        Text("Save Skill", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            item(key = "agent_hooks_card") {
                var hkPattern by remember { mutableStateOf("") }
                var hkMsg by remember { mutableStateOf("") }
                var hkBlock by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Agent Harness Hooks (${state.agentHooks.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    state.agentHooks.forEach { hk ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${hk.phase} · ${hk.action} · ${hk.toolPattern}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                if (hk.message.isNotBlank()) Text(hk.message, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                AikoSwitch(checked = hk.enabled, onCheckedChange = { vm.toggleAgentHook(hk.id) })
                                AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Delete Hook", onClick = { vm.deleteAgentHook(hk.id) }, tint = c.danger, size = 30.dp)
                            }
                        }
                    }
                    AikoTextField(value = hkPattern, onValueChange = { hkPattern = it }, placeholder = "Tool/Args Pattern (e.g. run_shell)")
                    AikoTextField(value = hkMsg, onValueChange = { hkMsg = it }, placeholder = "Rule Message")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AikoPill(bg = if (hkBlock) c.dangerContainer else c.surfacePill, onClick = { hkBlock = !hkBlock }) {
                            Text(if (hkBlock) "PRE_TOOL · BLOCK" else "POST_TOOL · LOG", style = MaterialTheme.typography.labelSmall, color = if (hkBlock) c.danger else c.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                        AikoPill(bg = c.primaryCta, onClick = {
                            if (hkPattern.isNotBlank()) {
                                vm.addAgentHook(if (hkBlock) "PRE_TOOL" else "POST_TOOL", hkPattern, if (hkBlock) "BLOCK" else "LOG", hkMsg)
                                hkPattern = ""; hkMsg = ""
                            }
                        }) {
                            Text("Add Hook", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
            item(key = "checkpoints_card") {
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Workspace Checkpoints (${state.checkpoints.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    if (state.checkpoints.isEmpty()) {
                        Text("Automatic file snapshots appear here before write_file, edit_file, or delete_file.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    } else {
                        state.checkpoints.take(8).forEach { cp ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cp.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                    Text("${cp.label} · ${cp.id}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                }
                                AikoPill(bg = c.accentContainer, onClick = { vm.restoreCheckpoint(context, cp.id) }) {
                                    Text("Rewind", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                }
            }
            item(key = "mcp_servers_card") {
                var mcpName by remember { mutableStateOf("") }
                var mcpUrl by remember { mutableStateOf("") }
                var mcpToken by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("MCP Servers (JSON-RPC 2.0)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    if (state.mcpServers.isEmpty()) {
                        Text("No MCP servers saved yet.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    } else {
                        state.mcpServers.forEach { srv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(srv.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                    Text(srv.endpointUrl, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Remove MCP", onClick = { vm.deleteMcpServer(srv.id) }, tint = c.danger, size = 32.dp)
                            }
                        }
                    }
                    AikoTextField(value = mcpName, onValueChange = { mcpName = it }, placeholder = "Server Name")
                    AikoTextField(value = mcpUrl, onValueChange = { mcpUrl = it }, placeholder = "JSON-RPC URL (https://...)")
                    AikoTextField(value = mcpToken, onValueChange = { mcpToken = it }, placeholder = "Bearer Token (optional)")
                    AikoPill(bg = c.primaryCta, onClick = {
                        if (mcpName.isNotBlank() && mcpUrl.isNotBlank()) {
                            vm.addMcpServer(mcpName, mcpUrl, mcpToken)
                            mcpName = ""; mcpUrl = ""; mcpToken = ""
                        }
                    }) {
                        Text("Save MCP Server", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            item(key = "workspace_files_card") {
                var wsRefresh by remember { mutableIntStateOf(0) }
                val wsFiles = remember(wsRefresh) {
                    val dir = java.io.File(context.filesDir, "aiko_workspace")
                    dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
                }
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Agent Workspace Files (${wsFiles.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        AikoPill(bg = c.surfacePill, onClick = { wsRefresh++ }) {
                            Text("Refresh", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    if (wsFiles.isEmpty()) {
                        Text("Files written by agents via write_file appear here.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    } else {
                        wsFiles.forEach { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${f.name} (${f.length()} B)", style = MaterialTheme.typography.bodySmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                                AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Delete file", onClick = { f.delete(); wsRefresh++ }, tint = c.danger, size = 30.dp)
                            }
                        }
                    }
                }
            }
            item(key = "perm_actions") {
                Column(modifier = Modifier.fillMaxWidth().aikoCard(c)) {
                    EngineRow("Accessibility Service", "Required for UI tree & Teach by Demo") {
                        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { Toast.makeText(context, "Could not open Accessibility Settings", Toast.LENGTH_SHORT).show() }
                    }
                    AikoDivider()
                    EngineRow("Display Over Other Apps", "Required for Floating Virtual Display Preview") {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { Toast.makeText(context, "Could not open Overlay Settings", Toast.LENGTH_SHORT).show() }
                    }
                    AikoDivider()
                    EngineRow("Models & API Keys", "Manage BYOK LLM providers", onOpenModels)
                    AikoDivider()
                    EngineRow("Phone Use · Virtual Display", "Launch apps on isolated display", onOpenVirtualDisplay)
                    AikoDivider()
                    EngineRow("Teach by Demo", "Record & replay playbooks", onOpenTeachByDemo)
                    AikoDivider()
                    EngineRow("Clear Local Cache", "Delete temp cache without touching bots or keys") {
                        scope.launch {
                            val kb = withContext(Dispatchers.IO) {
                                val before = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                (before / 1024L).coerceAtLeast(0L)
                            }
                            Toast.makeText(context, "Cleared $kb KB cache", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineRow(title: String, subtitle: String, onClick: () -> Unit) {
    val c = LocalAikoPalette.current
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
    }
}
