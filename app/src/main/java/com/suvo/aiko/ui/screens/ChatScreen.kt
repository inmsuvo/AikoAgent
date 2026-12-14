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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import android.widget.Toast
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.core.AikoModels.*
import com.suvo.aiko.ui.AikoViewModel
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
    onLeftAction: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenGroups: (() -> Unit)?,
    onOpenBrief: (() -> Unit)?,
    onOpenTeachByDemo: (() -> Unit)?,
) {
    val c = LocalAikoPalette.current
    val state by vm.state.collectAsState()
    val bot = state.bots.firstOrNull { it.id == botId } ?: state.bots.firstOrNull()
    val activeId = bot?.id ?: botId
    val messages = state.dmMessages[activeId].orEmpty()
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var showBotSheet by remember { mutableStateOf(false) }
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
            .background(c.canvas)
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
                    ChatMessageBubble(msg)
                }
                if (state.activeToolLabel.isNotBlank()) {
                    item(key = "tool_pill") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenVirtualDisplay)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(26.dp).clip(CircleShape).background(c.surfacePill),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                            }
                            Text(
                                text = "Phone Use · ${state.activeToolLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Virtual Display", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (state.isChatRunning) {
                    item(key = "thinking") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = c.accent)
                                Text(
                                    if (state.streamingText.isBlank()) "Aiko is thinking…" else "Streaming…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                )
                            }
                            if (state.streamingText.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 310.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(c.surface)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = state.streamingText,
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
            }
        }

        // 2-Row Floating Liquid Glass Composer + Optional Live Task Plan Strip
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.agentTodos.isNotEmpty()) {
                val doneCount = state.agentTodos.count { it.status == "completed" }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surface)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AikoCircleIconBtn(Icons.Rounded.Add, "Virtual Display", onClick = onOpenVirtualDisplay, size = 34.dp)
                        AikoPill(onClick = { showBotSheet = true }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                                Text(bot?.handle ?: "@aiko", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                        val modeLabel = when (state.agentMode) {
                            AgentMode.PLAN -> "Plan"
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
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AikoCircleIconBtn(Icons.Rounded.PhoneAndroid, "Phone Use", onClick = onOpenVirtualDisplay, size = 34.dp)
                        val canSend = input.isNotBlank()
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
                                    val prompt = input
                                    input = ""
                                    vm.sendDm(activeId, prompt)
                                }
                            },
                        )
                    }
                }
            }
        }
        }
    }

    if (showBotSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBotSheet = false },
            containerColor = c.surface,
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
                                vm.selectActiveBot(candidate.id)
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
fun ChatMessageBubble(msg: ChatMessage) {
    val c = LocalAikoPalette.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val parts = remember(msg.content) { msg.content.split("```") }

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
                        clipboard.setText(AnnotatedString(msg.content))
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(lang, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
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
                        Text(
                            text = codeBody,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 18.sp),
                            color = Color(0xFFE2E8F0),
                        )
                    }
                } else {
                    Text(
                        text = clean,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = when {
                            msg.isUser -> c.textPrimary
                            msg.isError -> c.danger
                            else -> c.textPrimary
                        },
                    )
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
