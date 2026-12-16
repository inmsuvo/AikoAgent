package com.suvo.aiko.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.suvo.aiko.core.AikoMiniAppsEngine
import com.suvo.aiko.core.AikoNetworkInspector
import com.suvo.aiko.core.AikoWorkspaceEngine
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ==============================================================================
// 1. Mini Apps Screen + Sandboxed window.Aiko JS Bridge Runner
// ==============================================================================
private class AikoMiniAppJsBridge(
    private val ctx: Context,
    private val appId: String,
    private val appName: String,
) {
    private val prefs = ctx.getSharedPreferences("aiko_miniapp_$appId", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun storageGet(key: String): String = prefs.getString(key, "") ?: ""

    @JavascriptInterface
    fun storageSet(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    @JavascriptInterface
    fun toast(msg: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    @JavascriptInterface
    fun getAppInfo(): String = "{\"appId\":\"$appId\",\"name\":\"$appName\",\"platform\":\"Aiko OS\"}"
}

@Composable
fun MiniAppsScreen(
    onBack: () -> Unit,
    onBuildWithAiko: (String) -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val engine = remember { AikoMiniAppsEngine.get() }
    var tick by remember { mutableIntStateOf(0) }
    val apps = remember(tick) { engine.listApps(context) }
    var runningApp by remember { mutableStateOf<AikoMiniAppsEngine.MiniApp?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val active = runningApp
    if (active != null) {
        val html = remember(active.id, reloadNonce) { engine.readAppHtml(active) }
        Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
            AikoTopBar(
                left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Exit Mini App", onClick = { runningApp = null }) },
                center = { Text(active.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
                right = { AikoCircleIconBtn(Icons.Rounded.Refresh, "Hot Reload", onClick = { reloadNonce++ }) },
            )
            AikoDivider()
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        addJavascriptInterface(AikoMiniAppJsBridge(ctx, active.id, active.name), "Aiko")
                        loadDataWithBaseURL("https://aiko.local/${active.id}/", html, "text/html", "UTF-8", null)
                    }
                },
                update = { wv ->
                    wv.loadDataWithBaseURL("https://aiko.local/${active.id}/", html, "text/html", "UTF-8", null)
                },
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Aiko Mini Apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = { AikoCircleIconBtn(Icons.Rounded.Refresh, "Rescan", onClick = { tick++ }) },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "build_cta") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .clickable {
                            onBuildWithAiko("Build a sleek on-device Mini App using the create_mini_app tool. Ask me what app I want to build!")
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(c.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.accent)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Build a Mini App with Aiko", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("Ask Aiko to code & hot-reload zero-server apps", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.textSecondary)
                }
            }
            item(key = "hdr") {
                AikoSectionHeader("Installed Mini Apps (${apps.size})")
            }
            items(apps, key = { it.id }) { app ->
                val badgeColor = remember(app.accentHex) {
                    runCatching { Color(android.graphics.Color.parseColor(app.accentHex)) }.getOrDefault(c.accent)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .clickable { runningApp = app }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(badgeColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(app.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = badgeColor)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text(app.description, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    AikoPill(bg = c.primaryCta, onClick = { runningApp = app }) {
                        Text("Open", style = MaterialTheme.typography.labelSmall, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }
}

// ==============================================================================
// 2. Persistent Notes & To-Dos Screen
// ==============================================================================
@Composable
fun NotesScreen(onBack: () -> Unit) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val engine = remember { AikoWorkspaceEngine.get() }

    var tick by remember { mutableIntStateOf(0) }
    var filterTab by remember { mutableIntStateOf(0) } // 0=All, 1=Notes, 2=To-Dos
    var query by remember { mutableStateOf("") }
    val allItems = remember(tick) { engine.getNotes(context) }
    val filtered = remember(allItems, filterTab, query) {
        allItems.filter { item ->
            (filterTab == 0 || (filterTab == 1 && !item.isTodo) || (filterTab == 2 && item.isTodo)) &&
                (query.isBlank() || item.title.contains(query, true) || item.body.contains(query, true))
        }
    }

    var showDialog by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var bodyInput by remember { mutableStateOf("") }
    var isTodoInput by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Notes & To-Dos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Add, "New Note", tint = c.accent, onClick = {
                    editId = ""; titleInput = ""; bodyInput = ""; isTodoInput = filterTab == 2
                    showDialog = true
                })
            },
        )
        AikoDivider()

        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AikoSegmentedTabs(tabs = listOf("All", "Notes", "To-Dos"), selectedIndex = filterTab, onSelect = { filterTab = it })
            AikoTextField(value = query, onValueChange = { query = it }, placeholder = "Search notes & tasks…")
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().aikoCard(c).padding(20.dp), contentAlignment = Alignment.Center) {
                        Text("No notes yet — tap + to create one.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
            }
            items(filtered, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .clickable {
                            editId = item.id; titleInput = item.title; bodyInput = item.body; isTodoInput = item.isTodo
                            showDialog = true
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (item.isTodo) {
                        IconButton(onClick = {
                            engine.upsertNote(context, item.id, item.title, item.body, item.pinned, true, !item.done)
                            tick++
                        }) {
                            Icon(
                                imageVector = if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle Done",
                                tint = if (item.done) c.success else c.textSecondary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title.ifBlank { "Untitled" },
                            style = MaterialTheme.typography.titleSmall.copy(
                                textDecoration = if (item.isTodo && item.done) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                        )
                        if (item.body.isNotBlank()) {
                            Text(item.body, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = {
                        engine.upsertNote(context, item.id, item.title, item.body, !item.pinned, item.isTodo, item.done)
                        tick++
                    }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (item.pinned) c.accent else c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        engine.deleteNote(context, item.id)
                        tick++
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showDialog) {
        AikoDialog(
            title = if (editId.isEmpty()) "New Item" else "Edit Item",
            onDismiss = { showDialog = false },
            actions = {
                AikoPill(onClick = { showDialog = false }) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                AikoPill(bg = c.primaryCta, onClick = {
                    if (titleInput.isNotBlank() || bodyInput.isNotBlank()) {
                        engine.upsertNote(context, editId, titleInput, bodyInput, false, isTodoInput, false)
                        tick++
                    }
                    showDialog = false
                }) {
                    Text("Save", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("To-Do Task", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                AikoSwitch(checked = isTodoInput, onCheckedChange = { isTodoInput = it })
            }
            AikoTextField(value = titleInput, onValueChange = { titleInput = it }, placeholder = "Title…")
            AikoTextField(value = bodyInput, onValueChange = { bodyInput = it }, placeholder = "Details or Markdown notes…", singleLine = false, maxLines = 6)
        }
    }
}

// ==============================================================================
// 3. Aiko Voice Assistant Screen (Hands-Free Voice Orb — AntiGem Jarvis equivalent)
// ==============================================================================
@Composable
fun VoiceAssistantScreen(
    vm: AikoViewModel,
    onBack: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val messages = state.dmMessages[state.activeBotId].orEmpty()
    val lastReply = messages.lastOrNull { !it.isUser }

    var autoSpeak by remember { mutableStateOf(true) }
    var lastSpokenId by remember { mutableStateOf(lastReply?.id ?: "") }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.language = Locale.getDefault()
        }
        engine
    }
    DisposableEffect(Unit) { onDispose { tts.stop(); tts.shutdown() } }

    LaunchedEffect(lastReply?.id, state.isChatRunning) {
        if (autoSpeak && !state.isChatRunning && lastReply != null && lastReply.id != lastSpokenId) {
            lastSpokenId = lastReply.id
            val clean = lastReply.content
                .replace(Regex("<aiko_steps>[\\s\\S]*?</aiko_steps>"), "")
                .replace(Regex("<(?:think|thought)>[\\s\\S]*?</(?:think|thought)>", RegexOption.IGNORE_CASE), "")
                .trim()
            if (clean.isNotEmpty()) tts.speak(clean.take(600), TextToSpeech.QUEUE_FLUSH, null, lastReply.id)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) vm.sendDm(state.activeBotId, spoken)
        }
    }

    fun startListening() {
        tts.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Aiko…")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            Toast.makeText(context, "Speech recognizer unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    val inf = rememberInfiniteTransition(label = "voice_orb")
    val pulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(if (state.isChatRunning) 650 else 1600), RepeatMode.Reverse),
        label = "pulse",
    )

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Aiko Voice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoPill(bg = if (autoSpeak) c.accentContainer else c.surfacePill, onClick = { autoSpeak = !autoSpeak }) {
                    Text(if (autoSpeak) "TTS On" else "Muted", style = MaterialTheme.typography.labelSmall, color = if (autoSpeak) c.accent else c.textSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            },
        )
        AikoDivider()

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .clip(CircleShape)
                    .clickable { if (state.isChatRunning) vm.stopChat() else startListening() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = (size.minDimension / 2f) * pulse * 0.85f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (state.isChatRunning) Color(0xFF8B5CF6) else c.accent,
                                Color(0xFF06B6D4).copy(alpha = 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = r,
                        ),
                        radius = r,
                    )
                }
                Icon(
                    imageVector = if (state.isChatRunning) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = "Speak",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = when {
                    state.activeToolLabel.isNotBlank() -> "Running ${state.activeToolLabel}"
                    state.isChatRunning -> "Aiko is working…"
                    else -> "Tap the orb and speak"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary,
            )
            Spacer(Modifier.height(14.dp))
            if (lastReply != null) {
                val preview = lastReply.content
                    .replace(Regex("<aiko_steps>[\\s\\S]*?</aiko_steps>"), "")
                    .replace(Regex("<(?:think|thought)>[\\s\\S]*?</(?:think|thought)>", RegexOption.IGNORE_CASE), "")
                    .trim()
                Box(modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp)) {
                    Text(preview, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ==============================================================================
// 4. Network Inspector Screen (Live HTTP Traffic + Replay)
// ==============================================================================
@Composable
fun NetworkInspectorScreen(onBack: () -> Unit) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inspector = remember { AikoNetworkInspector.get() }
    var tick by remember { mutableIntStateOf(0) }
    val entries = remember(tick) { inspector.entries }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Network Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AikoCircleIconBtn(Icons.Rounded.Refresh, "Refresh", onClick = { tick++ })
                    AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Clear", tint = c.danger, onClick = { inspector.clear(); tick++ })
                }
            },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (entries.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().aikoCard(c).padding(20.dp), contentAlignment = Alignment.Center) {
                        Text("No HTTP traffic captured yet. Send a chat message or web search to inspect live requests.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
            }
            items(entries, key = { it.id }) { e ->
                val ok = e.statusCode in 200..299
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(e.method, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), fontWeight = FontWeight.Bold, color = c.accent)
                        Text(
                            if (e.statusCode > 0) "${e.statusCode}" else "ERR",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            color = if (ok) c.success else c.danger,
                        )
                        Text("${e.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        Spacer(Modifier.weight(1f))
                        if (e.method == "GET") {
                            Text(
                                "Replay",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) { inspector.replayGet(e.url) }
                                        tick++
                                        Toast.makeText(context, res.take(80), Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                    }
                    Text(e.url, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val detail = e.error.ifBlank { e.bodyPreview }
                    if (detail.isNotBlank()) {
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ==============================================================================
// 5. Reactive Aiko Companion Pet Badge
// ==============================================================================
@Composable
fun AikoCompanionPet(
    isRunning: Boolean,
    activeTool: String,
    hasApproval: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAikoPalette.current
    val inf = rememberInfiniteTransition(label = "aiko_pet")
    val bounce by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (isRunning) -5f else -2f,
        animationSpec = infiniteRepeatable(tween(if (isRunning) 420 else 1200), RepeatMode.Reverse),
        label = "bounce",
    )
    val moodColor = when {
        hasApproval -> Color(0xFFF59E0B)
        activeTool.isNotBlank() -> Color(0xFF06B6D4)
        isRunning -> Color(0xFF8B5CF6)
        else -> c.accent
    }
    val moodText = when {
        hasApproval -> "!"
        activeTool.isNotBlank() -> "⚡"
        isRunning -> "…"
        else -> "✦"
    }
    Box(
        modifier = modifier
            .offset(y = bounce.dp)
            .clip(CircleShape)
            .background(moodColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("Aiko $moodText", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
