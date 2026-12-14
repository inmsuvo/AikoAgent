package com.suvo.aiko.app.ui.bots

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.suvo.aiko.api.Agent
import com.suvo.aiko.api.AgentManager
import com.suvo.aiko.api.Approver
import com.suvo.aiko.api.TurnStart
import com.suvo.aiko.api.model.AgentState
import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest
import com.suvo.aiko.api.model.TurnBlock
import com.suvo.aiko.api.model.TurnOutcome
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.app.bots.AikoGroupMessage
import com.suvo.aiko.app.brief.AikoMemoryRepository
import com.suvo.aiko.app.safety.AikoSafetyRepository
import com.suvo.aiko.app.safety.SafetyPolicyVerdict
import com.suvo.aiko.app.ui.shell.InlineToolApprovalCard
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.app.ui.model.ThemeMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.suvo.aiko.app.ui.shell.AikoChromeSurface
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoAppearanceSwitcher
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoOrbitalMark
import com.suvo.aiko.app.ui.shell.AikoQuickActionChip
import com.suvo.aiko.app.ui.shell.AikoSurfaceStyle
import com.suvo.aiko.app.ui.shell.AikoTheme
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.service.requireService
import com.suvo.aiko.uikit.infra.LiquidGlassPresets
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.infra.shape.G2BubbleShape
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.motion.springSquish
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Calendar
import java.util.UUID
import kotlin.coroutines.resume

data class AikoDmUiState(
    val bot: AikoBotProfile? = null,
    val messages: List<AikoGroupMessage> = emptyList(),
    val inputText: String = "",
    val isRunning: Boolean = false,
    val statusLabel: String = "",
    val activeToolLabel: String = "",
    val partialText: String = "",
    val pendingApproval: ApprovalRequest? = null,
)

class AikoBotDmViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AikoDmUiState())
    val uiState: StateFlow<AikoDmUiState> = _uiState.asStateFlow()

    private var boundBotId: String? = null
    private var dispatchedInitialPrompt: String? = null
    private var activeJob: Job? = null
    private var activeAgent: Agent? = null
    private var approvalCont: CancellableContinuation<ApprovalDecision>? = null

    fun bindBot(botId: String, initialPrompt: String? = null) {
        if (boundBotId != botId || _uiState.value.bot == null) {
            boundBotId = botId
            AikoBotRepository.ensureLoaded()
            AikoMemoryRepository.ensureLoaded()
            AikoSafetyRepository.ensureLoaded()
            val bot = AikoBotRepository.getBot(botId) ?: AikoBotRepository.getActiveBot()
            AikoBotRepository.selectActiveBotForDm(bot.id)
            _uiState.update { it.copy(bot = bot) }
        }
        val prompt = initialPrompt?.trim()
        if (!prompt.isNullOrEmpty() && dispatchedInitialPrompt != prompt) {
            dispatchedInitialPrompt = prompt
            send(overrideText = prompt)
        }
    }

    fun switchBot(botId: String) {
        if (boundBotId != botId) {
            stop()
        }
        boundBotId = botId
        AikoBotRepository.ensureLoaded()
        val bot = AikoBotRepository.getBot(botId) ?: AikoBotRepository.getActiveBot()
        AikoBotRepository.selectActiveBotForDm(bot.id)
        _uiState.update { it.copy(bot = bot) }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun clearChat() {
        stop()
        _uiState.update { it.copy(messages = emptyList(), activeToolLabel = "") }
    }

    fun resolveApproval(decision: ApprovalDecision) {
        val cont = approvalCont
        approvalCont = null
        val req = _uiState.value.pendingApproval
        if (req is ApprovalRequest.ToolExecution) {
            AikoSafetyRepository.recordAudit(
                actor = _uiState.value.bot?.name ?: "Aiko",
                action = "TOOL_APPROVAL:${req.toolName}",
                target = req.command.take(60),
                verdict = decision.name.uppercase(),
            )
        }
        _uiState.update { it.copy(pendingApproval = null) }
        if (cont != null && cont.isActive) {
            cont.resume(decision)
        }
    }

    fun stop() {
        resolveApproval(ApprovalDecision.Deny)
        activeAgent?.stop()
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isRunning = false, statusLabel = "", activeToolLabel = "", partialText = "") }
    }

    fun send(overrideText: String? = null) {
        val bot = _uiState.value.bot ?: return
        val text = (overrideText ?: _uiState.value.inputText).trim()
        if (text.isEmpty() || _uiState.value.isRunning) return

        val userMsg = AikoGroupMessage(
            id = "u_${UUID.randomUUID().toString().take(8)}",
            senderId = "user",
            senderName = "You",
            senderHandle = "@you",
            isUser = true,
            content = text,
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                isRunning = true,
                statusLabel = "Thinking…",
                activeToolLabel = "",
                partialText = "",
            )
        }

        activeJob = viewModelScope.launch {
            val agent = requireService<AgentManager>().createTaskAgent(isPersistent = false)
            activeAgent = agent
            val approver = object : Approver {
                override suspend fun decide(request: ApprovalRequest): ApprovalDecision {
                    if (request is ApprovalRequest.ToolExecution) {
                        when (val verdict = AikoSafetyRepository.evaluateToolPolicy(request.toolName, request.command)) {
                            SafetyPolicyVerdict.AutoAllow -> {
                                AikoSafetyRepository.recordAudit(bot.name, "TOOL:${request.toolName}", request.command.take(60), "AUTO_ALLOWED")
                                return ApprovalDecision.Allow
                            }
                            is SafetyPolicyVerdict.AutoBlock -> {
                                AikoSafetyRepository.recordAudit(bot.name, "TOOL:${request.toolName}", request.command.take(60), "BLOCKED: ${verdict.reason}")
                                return ApprovalDecision.Deny
                            }
                            SafetyPolicyVerdict.RequireApproval -> Unit
                        }
                    }
                    return suspendCancellableCoroutine { cont ->
                        approvalCont = cont
                        _uiState.update { it.copy(pendingApproval = request) }
                        cont.invokeOnCancellation {
                            if (approvalCont === cont) approvalCont = null
                            _uiState.update { it.copy(pendingApproval = null) }
                        }
                    }
                }
            }
            agent.addApprover(approver)

            val collector = viewModelScope.launch {
                agent.status.collect { st ->
                    when (st) {
                        is AgentState.Thinking -> _uiState.update {
                            it.copy(statusLabel = "Thinking…", partialText = st.text.orEmpty())
                        }
                        is AgentState.ToolRunning -> _uiState.update {
                            val label = st.label.ifBlank { st.toolName }
                            it.copy(
                                statusLabel = "Running $label…",
                                activeToolLabel = "Phone Use · $label",
                            )
                        }
                        is AgentState.Generating -> _uiState.update {
                            it.copy(statusLabel = "Typing…", partialText = st.text.orEmpty())
                        }
                        is AgentState.WaitingApproval -> _uiState.update {
                            it.copy(statusLabel = "Waiting for your approval…")
                        }
                        else -> {}
                    }
                }
            }

            try {
                val history = _uiState.value.messages.takeLast(10).joinToString("\n") { m ->
                    "${m.senderName}: ${m.content}"
                }
                val memoryContext = AikoMemoryRepository.buildInjectedSystemContext()
                val fullPrompt = buildString {
                    appendLine("[BOT PERSONA: ${bot.name} (${bot.handle})]")
                    appendLine(bot.systemPrompt)
                    if (memoryContext.isNotBlank()) {
                        appendLine()
                        appendLine(memoryContext)
                    }
                    appendLine()
                    appendLine("[RECENT DM HISTORY]")
                    appendLine(history)
                    appendLine()
                    appendLine("Reply concisely as ${bot.name}. Use Phone-Use / Virtual Display tools when the user asks to control apps.")
                }

                bot.linkedConfigId?.takeIf { it.isNotBlank() }?.let { agent.bindConfig(it) }
                agent.updateDraft { it.copy(text = fullPrompt) }
                val started = agent.stream("aiko_dm:${bot.id}")
                if (started != TurnStart.Started) {
                    appendBotReply(
                        bot = bot,
                        text = "Configure an API key first (Studio tab → Model & API Keys) to chat with ${bot.name}.",
                        isError = true,
                    )
                    return@launch
                }

                val finalState = agent.status.first { st ->
                    st is AgentState.Idle && st.lastOutcome != null
                } as AgentState.Idle

                val lastTurn = agent.conversation.value.turns.lastOrNull()
                val reply = lastTurn?.blocks
                    ?.filterIsInstance<TurnBlock.Text>()
                    ?.joinToString("\n\n") { it.text }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: finalState.lastText?.trim()
                    ?: lastTurn?.blocks?.filterIsInstance<TurnBlock.Failure>()?.firstOrNull()?.message
                    ?: "(No response)"

                appendBotReply(
                    bot = bot,
                    text = reply,
                    isError = finalState.lastOutcome == TurnOutcome.Failed,
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                appendBotReply(
                    bot = bot,
                    text = e.message?.takeIf { it.isNotBlank() }
                        ?: "Failed to reach model. Check Studio → Models & API Keys.",
                    isError = true,
                )
            } finally {
                collector.cancel()
                agent.removeApprover(approver)
                agent.release()
                if (activeAgent === agent) activeAgent = null
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        statusLabel = "",
                        partialText = "",
                        pendingApproval = null,
                    )
                }
            }
        }
    }

    private fun appendBotReply(bot: AikoBotProfile, text: String, isError: Boolean) {
        val msg = AikoGroupMessage(
            id = "b_${UUID.randomUUID().toString().take(8)}",
            senderId = bot.id,
            senderName = bot.name,
            senderHandle = bot.handle,
            isUser = false,
            content = text,
            accentHex = bot.accentHex,
            isError = isError,
        )
        _uiState.update { it.copy(messages = it.messages + msg) }
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}

@Composable
internal fun AikoBotDmScreen(
    botId: String,
    initialPrompt: String? = null,
    onBack: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
) {
    val viewModel = pageViewModel<AikoBotDmViewModel>()
    LaunchedEffect(botId, initialPrompt) {
        viewModel.bindBot(botId, initialPrompt)
    }

    AikoTheme {
        AikoChatWorkspace(
            viewModel = viewModel,
            isHomeTab = false,
            onLeftButton = onBack,
            onOpenVirtualDisplay = onOpenVirtualDisplay,
            onOpenGroups = null,
            onOpenBrief = null,
            onOpenTeachByDemo = null,
        )
    }
}

@Composable
internal fun AikoHomeChatPane(
    onOpenVirtualDisplay: () -> Unit,
    onOpenGroupsTab: () -> Unit,
    onOpenBriefTab: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onOpenStudioTab: () -> Unit,
) {
    val viewModel = pageViewModel<AikoBotDmViewModel>()
    val activeBotId by AikoBotRepository.activeBotId.collectAsState()
    LaunchedEffect(activeBotId) {
        AikoBotRepository.ensureLoaded()
        val targetId = activeBotId.ifBlank { AikoBotRepository.getActiveBot().id }
        viewModel.bindBot(targetId)
    }

    AikoChatWorkspace(
        viewModel = viewModel,
        isHomeTab = true,
        onLeftButton = onOpenStudioTab,
        onOpenVirtualDisplay = onOpenVirtualDisplay,
        onOpenGroups = onOpenGroupsTab,
        onOpenBrief = onOpenBriefTab,
        onOpenTeachByDemo = onOpenTeachByDemo,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AikoChatWorkspace(
    viewModel: AikoBotDmViewModel,
    isHomeTab: Boolean,
    onLeftButton: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenGroups: (() -> Unit)?,
    onOpenBrief: (() -> Unit)?,
    onOpenTeachByDemo: (() -> Unit)?,
) {
    val colors = AikoThemeTokens.colors
    val uiState by viewModel.uiState.collectAsState()
    val bot = uiState.bot
    val bots by AikoBotRepository.bots.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showBotAndStyleSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.messages.size, uiState.isRunning) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // Real Column layout: TopBar -> weight(1f) Content -> Composer. Zero overlaps on any screen or keyboard state!
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .imePadding()
            .then(if (isHomeTab) Modifier else Modifier.navigationBarsPadding()),
    ) {
        AikoFloatingTopBar(
            left = {
                AikoCircleIconButton(
                    icon = if (isHomeTab) Icons.Rounded.Menu else Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (isHomeTab) "Studio & Settings" else "Back",
                    onClick = onLeftButton,
                )
            },
            center = {
                val interactionSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .springSquish(interactionSource = interactionSource, targetScale = 0.94f)
                        .clip(G2CapsuleShape())
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { showBotAndStyleSheet = true },
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = bot?.name ?: "Aiko",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Switch Bot or Style",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            },
            right = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AikoCircleIconButton(
                        icon = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle Day / Night",
                        onClick = {
                            scope.launch {
                                ThemeController.setMode(
                                    if (colors.isDark) ThemeMode.Light else ThemeMode.Dark,
                                )
                            }
                        },
                    )
                    AikoCircleIconButton(
                        icon = if (uiState.messages.isNotEmpty()) Icons.Rounded.DeleteOutline else Icons.Rounded.MoreHoriz,
                        contentDescription = if (uiState.messages.isNotEmpty()) "Clear Chat" else "Bot & Style Options",
                        onClick = {
                            if (uiState.messages.isNotEmpty()) viewModel.clearChat()
                            else showBotAndStyleSheet = true
                        },
                    )
                }
            },
        )

        if (uiState.messages.isEmpty() && !uiState.isRunning) {
            // Scrollable Hero + Stacked Quick-Action Chips so nothing ever overlaps even with keyboard open
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                item(key = "hero_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AikoOrbitalMark(
                            size = 38.dp,
                            tint = colors.textPrimary,
                            accent = colors.accent,
                        )
                        Text(
                            text = if (isHomeTab) greetingForTimeOfDay() else (bot?.name ?: "Aiko"),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = colors.textPrimary,
                        )
                        val modeTag = if (colors.isDark) "Night" else "Day"
                        AikoLightPill(
                            shape = G2CapsuleShape(),
                            onClick = { showBotAndStyleSheet = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${colors.style.label} · $modeTag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                                Text(
                                    text = "Switch",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                    }
                }

                item(key = "hero_chips") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        AikoQuickActionChip(
                            label = "Launch Phone Use · Virtual Display",
                            icon = Icons.Rounded.PhoneAndroid,
                            highlighted = true,
                            onClick = onOpenVirtualDisplay,
                        )
                        if (onOpenGroups != null) {
                            AikoQuickActionChip(
                                label = "Multi-Bot Group Chats",
                                icon = Icons.Rounded.Groups,
                                onClick = onOpenGroups,
                            )
                        }
                        if (onOpenBrief != null) {
                            AikoQuickActionChip(
                                label = "Morning Brief & Memory",
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = onOpenBrief,
                            )
                        }
                        if (onOpenTeachByDemo != null) {
                            AikoQuickActionChip(
                                label = "Teach by Demo",
                                icon = Icons.Rounded.FiberManualRecord,
                                onClick = onOpenTeachByDemo,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(uiState.messages, key = { it.id }) { msg ->
                    AikoChatMessageRow(msg = msg)
                }

                if (uiState.activeToolLabel.isNotBlank()) {
                    item(key = "active_tool_chip") {
                        AikoPhoneUseToolPill(
                            label = uiState.activeToolLabel,
                            onClick = onOpenVirtualDisplay,
                        )
                    }
                }

                if (uiState.isRunning) {
                    item(key = "streaming_status") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accent,
                                )
                                Text(
                                    text = uiState.statusLabel.ifBlank { "Thinking…" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            if (uiState.partialText.isNotBlank()) {
                                Text(
                                    text = uiState.partialText,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = colors.textPrimary,
                                )
                            }
                        }
                    }
                }

                val pending = uiState.pendingApproval as? ApprovalRequest.ToolExecution
                if (pending != null) {
                    item(key = "inline_approval") {
                        InlineToolApprovalCard(
                            request = pending,
                            onAllow = { viewModel.resolveApproval(ApprovalDecision.Allow) },
                            onDeny = { viewModel.resolveApproval(ApprovalDecision.Deny) },
                        )
                    }
                }
            }
        }

        // Compact 2-Row Composer cleanly anchored below content (never overlaps dock or messages!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            AikoTwoRowComposer(
                backdrop = null,
                text = uiState.inputText,
                onTextChange = viewModel::updateInput,
                botLabel = bot?.handle ?: "@aiko",
                isRunning = uiState.isRunning,
                onBotPillClick = { showBotAndStyleSheet = true },
                onVirtualDisplayClick = onOpenVirtualDisplay,
                onSend = { viewModel.send() },
                onStop = viewModel::stop,
            )
        }
    }

    if (showBotAndStyleSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBotAndStyleSheet = false },
            containerColor = colors.surface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AikoAppearanceSwitcher()

                AikoHairlineDivider()

                Text(
                    text = "Active Aiko Bot",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                )

                bots.forEach { candidate ->
                    val isSelected = candidate.id == bot?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(G2CardShape(12.dp))
                            .background(if (isSelected) colors.accentContainer else Color.Transparent)
                            .clickable {
                                viewModel.switchBot(candidate.id)
                                showBotAndStyleSheet = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(candidate.accentHex).copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = candidate.name.take(1).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(candidate.accentHex),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${candidate.name}  ${candidate.handle}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = candidate.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun AikoTwoRowComposer(
    backdrop: Backdrop?,
    text: String,
    onTextChange: (String) -> Unit,
    botLabel: String,
    isRunning: Boolean,
    onBotPillClick: () -> Unit,
    onVirtualDisplayClick: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    AikoChromeSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = G2CardShape(26.dp),
        backdrop = backdrop,
        glassStyle = LiquidGlassPresets.ComposerBar,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = "Ask Aiko anything…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left: + circle & ⚡ @bot selector pill (83640.jpg style)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val plusInter = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .springSquish(plusInter, 0.90f)
                            .clip(CircleShape)
                            .background(colors.surfacePill)
                            .clickable(interactionSource = plusInter, indication = null, onClick = onVirtualDisplayClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Phone Use & Actions",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    val pillInter = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .springSquish(pillInter, 0.94f)
                            .clip(G2CapsuleShape())
                            .background(colors.surfacePill)
                            .clickable(interactionSource = pillInter, indication = null, onClick = onBotPillClick)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = botLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                // Right: Phone-Use shortcut + solid circular Send / Stop button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val vdInter = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .springSquish(vdInter, 0.90f)
                            .clip(CircleShape)
                            .background(colors.surfacePill)
                            .clickable(interactionSource = vdInter, indication = null, onClick = onVirtualDisplayClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "Virtual Display",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    val sendInter = remember { MutableInteractionSource() }
                    val canSend = text.isNotBlank()
                    val ctaBg = when {
                        isRunning -> colors.dangerContainer
                        canSend -> colors.primaryCta
                        else -> colors.surfacePill
                    }
                    val ctaFg = when {
                        isRunning -> colors.danger
                        canSend -> colors.onPrimaryCta
                        else -> colors.textSecondary
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .springSquish(sendInter, 0.88f)
                            .clip(CircleShape)
                            .background(ctaBg)
                            .clickable(
                                interactionSource = sendInter,
                                indication = null,
                                enabled = isRunning || canSend,
                                onClick = { if (isRunning) onStop() else onSend() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = if (isRunning) "Stop" else "Send",
                            tint = ctaFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AikoPhoneUseToolPill(
    label: String,
    onClick: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    AikoLightPill(
        modifier = Modifier.fillMaxWidth(),
        shape = G2CapsuleShape(),
        containerColor = colors.surfaceSubtle,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.surfacePill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.surfacePill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open Virtual Display",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AikoChatMessageRow(msg: AikoGroupMessage) {
    val colors = AikoThemeTokens.colors
    if (msg.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .clip(G2BubbleShape(22.dp))
                    .background(colors.userBubble)
                    .border(0.6.dp, colors.border.copy(alpha = 0.6f), G2BubbleShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onUserBubble,
                )
            }
        }
    } else {
        // Editorial full-width assistant response (83642.jpg style)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (msg.isError) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(G2CardShape(16.dp))
                        .background(colors.dangerContainer)
                        .padding(14.dp),
                ) {
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger,
                    )
                }
            } else {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    color = colors.textPrimary,
                )
            }
        }
    }
}

private fun greetingForTimeOfDay(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Hello, night owl"
    }
}
