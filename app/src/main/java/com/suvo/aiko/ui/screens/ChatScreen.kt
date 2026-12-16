package com.suvo.aiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.core.AikoModels.*
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.LiveToolStep
import org.json.JSONArray
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.suvo.aiko.ui.theme.*
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    vm: AikoViewModel,
    botId: String,
    initialPrompt: String?,
    isHomeTab: Boolean,
    bottomDockClearance: Dp = 0.dp,
    onLeftAction: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenGroups: (() -> Unit)?,
    onOpenBrief: (() -> Unit)?,
    onOpenTeachByDemo: (() -> Unit)?,
) {
    val c = LocalAikoPalette.current
    val state by vm.state.collectAsState()
    var selectedBotId by remember(botId) { mutableStateOf(botId) }
    val bot = state.bots.firstOrNull { it.id == selectedBotId } ?: state.bots.firstOrNull()
    val activeId = bot?.id ?: selectedBotId
    val messages = state.dmMessages[activeId].orEmpty()
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var showBotSheet by remember { mutableStateOf(false) }
    var showComposerOptions by remember { mutableStateOf(false) }
    var attachedImageB64 by remember { mutableStateOf<String?>(null) }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var attachedTextPrefix by remember { mutableStateOf("") }
    var previewArtifactHtml by remember { mutableStateOf<Pair<String, String>?>(null) }
    val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
    val chatCtx = LocalContext.current
    val tts = remember(chatCtx) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(chatCtx) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.language = Locale.getDefault()
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose { tts.stop(); tts.shutdown() }
    }
    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val cr = chatCtx.contentResolver
            val mime = cr.getType(uri).orEmpty()
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
            if (mime.startsWith("image/")) {
                cr.openInputStream(uri)?.use { ins ->
                    val bmp = BitmapFactory.decodeStream(ins)
                    if (bmp != null) {
                        val scale = minOf(1f, 720f / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
                        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
                        val baos = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
                        attachedImageB64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        attachedLabel = "Image: $name"
                    }
                }
            } else {
                cr.openInputStream(uri)?.bufferedReader()?.use { br ->
                    val content = br.readText().take(12000)
                    attachedTextPrefix = "[Attached file: $name]\n$content\n\n"
                    attachedLabel = "File: $name"
                }
            }
        }.onFailure { Toast.makeText(chatCtx, "Could not read attachment", Toast.LENGTH_SHORT).show() }
    }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else "$input $spoken"
            }
        }
    }
    var dispatchedPrompt by remember(botId) { mutableStateOf<String?>(null) }

    LaunchedEffect(botId, initialPrompt) {
        val clean = initialPrompt?.trim()
        if (!clean.isNullOrEmpty() && dispatchedPrompt != clean) {
            dispatchedPrompt = clean
            vm.sendDm(activeId, clean)
        }
    }

    LaunchedEffect(messages.size, state.isChatRunning) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .aikoCanvas(c)
            .imePadding()
            .then(if (isHomeTab) Modifier else Modifier.navigationBarsPadding()),
    ) {
        AikoTopBar(
            left = {
                AikoCircleIconBtn(
                    icon = if (isHomeTab) Icons.Rounded.Menu else Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (isHomeTab) "Studio" else "Back",
                    onClick = onLeftAction,
                )
            },
            center = {
                val inter = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .springSquish(inter)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(interactionSource = inter, indication = null) { showBotSheet = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = bot?.name ?: "Aiko",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Switch Bot", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            },
            right = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AikoCircleIconBtn(
                        icon = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle Day / Night",
                        onClick = { vm.setThemeMode(if (c.isDark) ThemeMode.LIGHT else ThemeMode.DARK) },
                    )
                    AikoCircleIconBtn(
                        icon = if (messages.isNotEmpty()) Icons.Rounded.DeleteOutline else Icons.Rounded.Code,
                        contentDescription = if (messages.isNotEmpty()) "Clear Chat" else "Toggle Dev Mode",
                        tint = if (messages.isEmpty() && state.safetyConfig.devCodeMode) c.accent else c.textPrimary,
                        onClick = {
                            if (messages.isNotEmpty()) {
                                vm.clearDm(activeId)
                            } else {
                                val sc = state.safetyConfig
                                vm.updateSafetyConfig(
                                    SafetyConfig(sc.confirmPhoneActions, sc.blockFinancialApps, sc.requireVirtualDisplayOnly, !sc.devCodeMode)
                                )
                            }
                        },
                    )
                }
            },
        )

        val activeModelLabel = remember(state.llmConfigs, state.activeConfigId) {
            val cfg = state.llmConfigs.firstOrNull { it.id == state.activeConfigId } ?: state.llmConfigs.firstOrNull()
            cfg?.model?.ifBlank { cfg.name } ?: "No API Model"
        }
        val modeLabel = when (state.agentMode) {
            AgentMode.PLAN -> "Plan"
            AgentMode.ACCEPT_EDITS -> "Edits"
            AgentMode.AUTO -> "Auto"
            AgentMode.ACT -> "Act"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$activeModelLabel · $modeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.deepThinkEnabled) {
                Text("Think", style = MaterialTheme.typography.labelSmall, color = c.accent, fontWeight = FontWeight.Medium)
            }
            if (state.deepSearchEnabled) {
                Text("Web", style = MaterialTheme.typography.labelSmall, color = c.accent, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (state.activeVirtualDisplayId > 0) c.accentContainer else c.surfacePill)
                    .clickable(onClick = onOpenVirtualDisplay)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (state.activeVirtualDisplayId > 0) "VD #${state.activeVirtualDisplayId}" else "VD Off",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.activeVirtualDisplayId > 0) c.accent else c.textSecondary,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        val chatBackdrop = rememberLayerBackdrop()
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        if (messages.isEmpty() && !state.isChatRunning) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().layerBackdrop(chatBackdrop),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "hero") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AikoOrbitalMark(size = 44.dp)
                        Text(
                            text = if (isHomeTab) greetingText() else (bot?.name ?: "Aiko"),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif),
                            fontWeight = FontWeight.Medium,
                            color = c.textPrimary,
                        )
                        Text(
                            text = bot?.tagline ?: "Personal Agent OS",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                        )
                        if (state.safetyConfig.devCodeMode) {
                            AikoPill(bg = c.accentContainer) {
                                Text("Dev/Code Mode ON", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
                item(key = "chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickChip("Launch Phone Use · Virtual Display", Icons.Rounded.PhoneAndroid, true, onOpenVirtualDisplay)
                        if (onOpenGroups != null) QuickChip("Multi-Bot Group Chats", Icons.Rounded.Groups, false, onOpenGroups)
                        if (onOpenBrief != null) QuickChip("Morning Brief & Memory", Icons.Rounded.AutoAwesome, false, onOpenBrief)
                        if (onOpenTeachByDemo != null) QuickChip("Teach by Demo", Icons.Rounded.FiberManualRecord, false, onOpenTeachByDemo)
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().layerBackdrop(chatBackdrop),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(msg, onSpeak = { text -> tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, msg.id) }, onPreviewArtifact = { lang, code -> previewArtifactHtml = lang to code })
                }
                if (state.isChatRunning) {
                    item(key = "live_agent_trace") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aikoCard(c)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = c.accent)
                                Text(
                                    text = when {
                                        state.activeToolLabel.isNotBlank() -> "Using ${state.activeToolLabel}"
                                        state.streamingText.isNotBlank() -> "Writing reply…"
                                        else -> "Thinking with $activeModelLabel…"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (state.activeVirtualDisplayId > 0) {
                                    Text(
                                        "Live VD ↗",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable(onClick = onOpenVirtualDisplay),
                                    )
                                }
                            }
                            if (state.liveToolSteps.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    state.liveToolSteps.forEach { step ->
                                        ToolStepRow(step, c)
                                    }
                                }
                            }
                            if (state.streamingText.isNotBlank()) {
                                val cleanStream = remember(state.streamingText) {
                                    var s = state.streamingText
                                    s = Regex("<(?:think|thought)>[\\s\\S]*?</(?:think|thought)>", RegexOption.IGNORE_CASE).replace(s, "")
                                    val openIdx = Regex("<(?:think|thought)>", RegexOption.IGNORE_CASE).find(s)?.range?.first
                                    if (openIdx != null) s = s.substring(0, openIdx)
                                    s = Regex("```tool[\\s\\S]*?```").replace(s, "")
                                    val openTool = s.indexOf("```tool")
                                    if (openTool >= 0) s = s.substring(0, openTool)
                                    s.trim()
                                }
                                if (cleanStream.isNotEmpty()) {
                                    Text(
                                        text = renderMarkdown(cleanStream, c),
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                        color = c.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
                state.pendingApproval?.let { req ->
                    item(key = "approval") {
                        InlineApprovalCard(
                            request = req,
                            onAllow = { vm.resolveApproval(true) },
                            onDeny = { vm.resolveApproval(false) },
                        )
                    }
                }
                state.pendingQuestion?.let { uq ->
                    item(key = "user_question") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("${uq.botName} asks:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.accent)
                            Text(uq.question, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                uq.options.forEach { opt ->
                                    AikoPill(bg = c.surfacePill, onClick = { vm.resolveUserQuestion(opt) }) {
                                        Text(opt, style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2-Row Floating Liquid Glass Composer + Optional Live Task Plan Strip
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomDockClearance + 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.agentTodos.isNotEmpty()) {
                val doneCount = state.agentTodos.count { it.status == "completed" }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c, 16.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Task Plan · $doneCount/${state.agentTodos.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                        )
                        Text(
                            "Dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            modifier = Modifier.clickable { vm.clearAgentTodos() },
                        )
                    }
                    state.agentTodos.take(4).forEach { td ->
                        val mark = when (td.status) {
                            "completed" -> "✓"
                            "in_progress" -> "→"
                            else -> "○"
                        }
                        Text(
                            "$mark ${td.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (td.status == "completed") c.textSecondary else c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (attachedLabel != null || activeProject != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (activeProject != null) {
                        AikoPill(bg = c.accentContainer) {
                            Text("Project: ${activeProject.name}", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    if (attachedLabel != null) {
                        AikoPill(bg = c.surfacePill, onClick = { attachedImageB64 = null; attachedLabel = null; attachedTextPrefix = "" }) {
                            Text("${attachedLabel} ×", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .aikoGlassChrome(RoundedCornerShape(24.dp), c, chatBackdrop)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    if (input.isEmpty()) {
                        Text("Ask Aiko anything…", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                        cursorBrush = SolidColor(c.accent),
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (showComposerOptions) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AikoPill(onClick = { showBotSheet = true }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                                Text(bot?.handle ?: "@aiko", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            }
                        }
                        AikoPill(
                            bg = if (state.deepThinkEnabled) c.primaryCta else c.surfacePill,
                            onClick = { vm.toggleDeepThink() },
                        ) {
                            Text("DeepThink", style = MaterialTheme.typography.labelSmall, color = if (state.deepThinkEnabled) c.onPrimaryCta else c.textSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                        AikoPill(
                            bg = if (state.deepSearchEnabled) c.primaryCta else c.surfacePill,
                            onClick = { vm.toggleDeepSearch() },
                        ) {
                            Text("DeepSearch", style = MaterialTheme.typography.labelSmall, color = if (state.deepSearchEnabled) c.onPrimaryCta else c.textSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AikoCircleIconBtn(Icons.Rounded.AttachFile, "Attach Image or File", onClick = { attachLauncher.launch(arrayOf("image/*", "text/*", "application/json")) }, size = 34.dp)
                        val modeLabel = when (state.agentMode) {
                            AgentMode.PLAN -> "Plan"
                            AgentMode.ACCEPT_EDITS -> "Edits"
                            AgentMode.AUTO -> "Auto"
                            AgentMode.ACT -> "Act"
                        }
                        AikoPill(
                            bg = if (state.agentMode == AgentMode.PLAN) c.accentContainer else c.surfacePill,
                            onClick = { vm.cycleAgentMode() },
                        ) {
                            Text(
                                modeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.agentMode == AgentMode.PLAN) c.accent else c.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                        val hasExtras = state.deepThinkEnabled || state.deepSearchEnabled || showComposerOptions
                        AikoCircleIconBtn(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Thinking & Search Options",
                            tint = if (hasExtras) c.accent else c.textSecondary,
                            bg = if (hasExtras) c.accentContainer else c.surfacePill,
                            onClick = { showComposerOptions = !showComposerOptions },
                            size = 34.dp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AikoCircleIconBtn(
                            Icons.Rounded.Mic,
                            "Voice Input",
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Aiko…")
                                }
                                runCatching { voiceLauncher.launch(intent) }
                                    .onFailure { Toast.makeText(chatCtx, "Voice recognizer unavailable", Toast.LENGTH_SHORT).show() }
                            },
                            size = 34.dp,
                        )
                        AikoCircleIconBtn(Icons.Rounded.PhoneAndroid, "Phone Use", onClick = onOpenVirtualDisplay, size = 34.dp)
                        val canSend = input.isNotBlank() || attachedImageB64 != null || attachedTextPrefix.isNotBlank()
                        AikoCircleIconBtn(
                            icon = if (state.isChatRunning) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = if (state.isChatRunning) "Stop" else "Send",
                            tint = when {
                                state.isChatRunning -> c.danger
                                canSend -> c.onPrimaryCta
                                else -> c.textSecondary
                            },
                            bg = when {
                                state.isChatRunning -> c.dangerContainer
                                canSend -> c.primaryCta
                                else -> c.surfacePill
                            },
                            size = 36.dp,
                            onClick = {
                                if (state.isChatRunning) {
                                    vm.stopChat()
                                } else if (canSend) {
                                    val txt = (attachedTextPrefix + input.trim()).trim()
                                    val img = attachedImageB64
                                    input = ""
                                    attachedImageB64 = null
                                    attachedLabel = null
                                    attachedTextPrefix = ""
                                    vm.sendDm(activeId, txt.ifEmpty { if (img != null) "Analyze this image." else "Analyze this file." }, img)
                                }
                            },
                        )
                    }
                }
            }
        }
        }
    }

    previewArtifactHtml?.let { (artLang, artCode) ->
        AikoDialog(
            title = "Interactive Artifact · $artLang",
            onDismiss = { previewArtifactHtml = null },
            dismissText = "Close",
            confirmText = "Save",
            onConfirm = {
                runCatching {
                    val dir = File(chatCtx.filesDir, "aiko_workspace").apply { mkdirs() }
                    val ext = if (artLang.lowercase() == "svg") "svg" else "html"
                    File(dir, "artifact_${System.currentTimeMillis() % 10000}.$ext").writeText(artCode)
                    Toast.makeText(chatCtx, "Saved artifact to workspace", Toast.LENGTH_SHORT).show()
                }
            },
        ) {
            val htmlDoc = remember(artLang, artCode) {
                when (artLang.lowercase()) {
                    "svg" -> "<!doctype html><html><body style='margin:0;display:flex;justify-content:center;align-items:center;background:#fff;'>$artCode</body></html>"
                    "mermaid" -> "<!doctype html><html><head><script src='https://cdn.jsdelivr.net/npm/mermaid@10/dist/mermaid.min.js'></script></head><body><div class='mermaid'>$artCode</div><script>mermaid.initialize({startOnLoad:true});</script></body></html>"
                    else -> artCode
                }
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL("https://localhost/", htmlDoc, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
    }

    if (showBotSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBotSheet = false },
            containerColor = c.surfaceElevated,
            contentColor = c.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AikoAppearanceControls(
                    themeMode = state.themeMode,
                    uiStyle = state.uiStyle,
                    onThemeChange = { vm.setThemeMode(it) },
                    onStyleChange = { vm.setUiStyle(it) },
                )
                AikoDivider()
                Text("Switch Active Bot", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                state.bots.forEach { candidate ->
                    val sel = candidate.id == activeId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) c.accentContainer else Color.Transparent)
                            .clickable {
                                selectedBotId = candidate.id
                                if (isHomeTab) vm.selectActiveBot(candidate.id)
                                showBotSheet = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(candidate.accentHex).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(candidate.name.take(1).uppercase(), color = Color(candidate.accentHex), fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${candidate.name} ${candidate.handle}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text(candidate.tagline, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (sel) Icon(Icons.Rounded.Check, contentDescription = "Active", tint = c.accent, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, icon: ImageVector, highlighted: Boolean, onClick: () -> Unit) {
    val c = LocalAikoPalette.current
    AikoPill(
        bg = if (highlighted) c.accentContainer else c.surfacePill,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = if (highlighted) c.accent else c.textPrimary, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (highlighted) c.accent else c.textPrimary)
        }
    }
}

@Composable
fun ChatMessageBubble(
    msg: ChatMessage,
    onSpeak: ((String) -> Unit)? = null,
    onPreviewArtifact: ((String, String) -> Unit)? = null,
) {
    val c = LocalAikoPalette.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val parsedPayload = remember(msg.content) {
        if (msg.isUser) Triple(emptyList<LiveToolStep>(), "", msg.content)
        else {
            var working = msg.content
            val steps = mutableListOf<LiveToolStep>()
            val stepsRegex = Regex("<aiko_steps>([\\s\\S]*?)</aiko_steps>")
            val sm = stepsRegex.find(working)
            if (sm != null) {
                runCatching {
                    val arr = JSONArray(sm.groupValues[1])
                    for (idx in 0 until arr.length()) {
                        val o = arr.getJSONObject(idx)
                        steps.add(
                            LiveToolStep(
                                tool = o.optString("tool", "tool"),
                                summary = o.optString("args", ""),
                                status = o.optString("status", "ok"),
                                result = o.optString("result", ""),
                                durationMs = o.optLong("ms", 0L),
                            )
                        )
                    }
                }
                working = stepsRegex.replace(working, "").trim()
            }
            val closedRegex = Regex("<(?:think|thought)>([\\s\\S]*?)</(?:think|thought)>", RegexOption.IGNORE_CASE)
            val allClosed = closedRegex.findAll(working).toList()
            if (allClosed.isNotEmpty()) {
                val t = allClosed.joinToString("\n\n") { it.groupValues[1].trim() }.trim()
                val body = closedRegex.replace(working, "").trim()
                Triple(steps, t, body)
            } else {
                val openMatch = Regex("<(?:think|thought)>([\\s\\S]*)$", RegexOption.IGNORE_CASE).find(working)
                if (openMatch != null) {
                    Triple(steps, openMatch.groupValues[1].trim(), working.substring(0, openMatch.range.first).trim())
                } else {
                    Triple(steps, "", working)
                }
            }
        }
    }
    val usedSteps = parsedPayload.first
    val thoughtText = parsedPayload.second
    val visibleBody = parsedPayload.third
    var showSteps by remember(msg.id) { mutableStateOf(false) }
    var showThought by remember(msg.id) { mutableStateOf(false) }
    val parts = remember(visibleBody) { visibleBody.split("```") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
    ) {
        if (!msg.isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 3.dp),
            ) {
                Text(
                    text = "${msg.senderName} ${msg.senderHandle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.isError) c.danger else Color(msg.accentHex),
                )
                Text(
                    text = "Copy",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    modifier = Modifier.clickable {
                        clipboard.setText(AnnotatedString(visibleBody.ifEmpty { msg.content }))
                        Toast.makeText(context, "Copied message", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
        val bubbleMod = when {
            msg.isUser -> Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surfacePill)
                .padding(horizontal = 15.dp, vertical = 10.dp)
            msg.isError -> Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.dangerContainer)
                .padding(horizontal = 14.dp, vertical = 10.dp)
            else -> Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        }
        Column(
            modifier = bubbleMod,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (usedSteps.isNotEmpty()) {
                val toolsPreview = remember(usedSteps) {
                    usedSteps.map { it.tool }.distinct().take(3).joinToString(", ")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .clickable { showSteps = !showSteps }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Used ${usedSteps.size} ${if (usedSteps.size == 1) "tool" else "tools"} · $toolsPreview",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (showSteps) "Hide ▴" else "Details ▾",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                        )
                    }
                    if (showSteps) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            usedSteps.forEach { step ->
                                ToolStepRow(step, c)
                            }
                        }
                    }
                }
            }
            if (thoughtText.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface)
                        .clickable { showThought = !showThought }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (showThought) "Hide Thought Process ▴" else "Show Thought Process ▾",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.accent,
                    )
                    if (showThought) {
                        Text(thoughtText, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
            parts.forEachIndexed { idx, segment ->
                val clean = segment.trim()
                if (clean.isEmpty()) return@forEachIndexed
                if (idx % 2 == 1 && !msg.isUser) {
                    val lines = clean.lines()
                    val lang = if (lines.size > 1 && lines.first().length <= 16 && !lines.first().contains(" ")) lines.first() else "code"
                    val codeBody = if (lang != "code") lines.drop(1).joinToString("\n") else clean
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0D12))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(lang, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (onPreviewArtifact != null && lang.lowercase() in setOf("html", "svg", "mermaid")) {
                                    Text(
                                        "Preview",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF34D399),
                                        modifier = Modifier.clickable { onPreviewArtifact(lang, codeBody) },
                                    )
                                }
                                Text(
                                    "Copy code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF60A5FA),
                                    modifier = Modifier.clickable {
                                        clipboard.setText(AnnotatedString(codeBody))
                                        Toast.makeText(context, "Copied code", Toast.LENGTH_SHORT).show()
                                    },
                                )
                            }
                        }
                        SelectionContainer {
                            Text(
                                text = codeBody,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 18.sp),
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                } else {
                    SelectionContainer {
                        Text(
                            text = if (msg.isUser || msg.isError) AnnotatedString(clean) else renderMarkdown(clean, c),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = when {
                                msg.isUser -> c.textPrimary
                                msg.isError -> c.danger
                                else -> c.textPrimary
                            },
                        )
                    }
                }
            }
            if (!msg.isUser && !msg.isError) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AikoCircleIconBtn(
                        icon = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Reply",
                        onClick = {
                            clipboard.setText(AnnotatedString(visibleBody.ifEmpty { msg.content }))
                            Toast.makeText(context, "Copied reply", Toast.LENGTH_SHORT).show()
                        },
                        size = 28.dp,
                    )
                    if (onSpeak != null) {
                        AikoCircleIconBtn(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Speak Reply",
                            onClick = { onSpeak(visibleBody) },
                            size = 28.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InlineApprovalCard(
    request: ApprovalRequest,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
) {
    val c = LocalAikoPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Approval Required · ${request.botName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c.accent)
        Text("${request.toolName}: ${request.commandSummary}", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AikoPill(bg = c.primaryCta, onClick = onAllow) {
                Text("Approve", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            AikoPill(bg = c.dangerContainer, onClick = onDeny) {
                Text("Deny", style = MaterialTheme.typography.labelMedium, color = c.danger, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

private fun greetingText(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

private fun renderMarkdown(raw: String, c: AikoPalette): AnnotatedString = buildAnnotatedString {
    val lines = raw.lines()
    lines.forEachIndexed { lineIdx, origLine ->
        val line = origLine
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("### ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.textPrimary)) {
                    appendInlineMarkdown(trimmed.removePrefix("### "), c)
                }
            }
            trimmed.startsWith("## ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.textPrimary)) {
                    appendInlineMarkdown(trimmed.removePrefix("## "), c)
                }
            }
            trimmed.startsWith("# ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.textPrimary)) {
                    appendInlineMarkdown(trimmed.removePrefix("# "), c)
                }
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.accent)) { append("• ") }
                appendInlineMarkdown(trimmed.substring(2), c)
            }
            else -> appendInlineMarkdown(line, c)
        }
        if (lineIdx < lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, c: AikoPalette) {
    var i = 0
    val n = text.length
    while (i < n) {
        if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.textPrimary)) {
                    append(text.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = c.surfacePill, color = c.accent, fontSize = 13.sp)) {
                    append(" ${text.substring(i + 1, end)} ")
                }
                i = end + 1
                continue
            }
        }
        if (text[i] == '*' && (i == 0 || text[i - 1] != '*')) {
            val end = text.indexOf('*', i + 1)
            if (end > i + 1 && (end + 1 >= n || text[end + 1] != '*')) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}

@Composable
private fun ToolStepRow(step: LiveToolStep, c: AikoPalette) {
    val dotColor = when (step.status) {
        "running" -> c.accent
        "blocked" -> Color(0xFFF59E0B)
        "error" -> c.danger
        else -> c.success
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfacePill.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (step.status == "running") {
                CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = c.accent)
            } else {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            }
            Text(
                text = step.tool,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary,
            )
            if (step.summary.isNotBlank()) {
                Text(
                    text = step.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (step.durationMs > 0L) {
                Text(
                    text = "${step.durationMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                )
            }
        }
        if (step.result.isNotBlank()) {
            Text(
                text = step.result,
                style = MaterialTheme.typography.labelSmall,
                color = if (step.status == "error" || step.status == "blocked") dotColor else c.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
