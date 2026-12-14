package com.suvo.aiko.app.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.suvo.aiko.app.duet.DuetHermesRepository
import com.suvo.aiko.app.safety.MuseSafetyRepository
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.PageChromeMenuItem
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.home.InlineToolApprovalCard
import com.suvo.aiko.app.ui.nav.TopBarActionSpec
import com.suvo.aiko.app.ui.shell.AikoGrokPalette
import com.suvo.aiko.app.ui.shell.AikoGrokTheme
import com.suvo.aiko.service.requireService
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume

data class GrokDmUiState(
    val bot: AikoBotProfile? = null,
    val messages: List<AikoGroupMessage> = emptyList(),
    val inputText: String = "",
    val isRunning: Boolean = false,
    val statusLabel: String = "",
    val partialText: String = "",
    val pendingApproval: ApprovalRequest? = null,
)

class GrokBotDmViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GrokDmUiState())
    val uiState: StateFlow<GrokDmUiState> = _uiState.asStateFlow()

    private var boundBotId: String? = null
    private var activeJob: Job? = null
    private var activeAgent: Agent? = null
    private var approvalCont: CancellableContinuation<ApprovalDecision>? = null

    fun bindBot(botId: String) {
        if (boundBotId == botId) return
        boundBotId = botId
        AikoBotRepository.ensureLoaded()
        DuetHermesRepository.ensureLoaded()
        val bot = AikoBotRepository.getBot(botId) ?: AikoBotRepository.getActiveBot()
        AikoBotRepository.selectActiveBotForDm(bot.id)
        _uiState.update { it.copy(bot = bot) }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun clearChat() {
        stop()
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun resolveApproval(decision: ApprovalDecision) {
        val cont = approvalCont
        approvalCont = null
        val req = _uiState.value.pendingApproval
        if (req is ApprovalRequest.ToolExecution) {
            MuseSafetyRepository.recordAudit(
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
        _uiState.update { it.copy(isRunning = false, statusLabel = "", partialText = "") }
    }

    fun send() {
        val bot = _uiState.value.bot ?: return
        val text = _uiState.value.inputText.trim()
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
                partialText = "",
            )
        }

        activeJob = viewModelScope.launch {
            val agent = requireService<AgentManager>().createTaskAgent(isPersistent = false)
            activeAgent = agent
            val approver = object : Approver {
                override suspend fun decide(request: ApprovalRequest): ApprovalDecision {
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
                            it.copy(statusLabel = "Running ${st.label.ifBlank { st.toolName }}…")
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
                val hermesContext = DuetHermesRepository.buildInjectedSystemContext()
                val fullPrompt = buildString {
                    appendLine("[BOT PERSONA: ${bot.name} (${bot.handle})]")
                    appendLine(bot.systemPrompt)
                    if (hermesContext.isNotBlank()) {
                        appendLine()
                        appendLine(hermesContext)
                    }
                    appendLine()
                    appendLine("[RECENT DM HISTORY]")
                    appendLine(history)
                    appendLine()
                    appendLine("Reply concisely as ${bot.name}. Use Phone-Use / Virtual Display tools when the user asks to control apps.")
                }

                bot.linkedConfigId?.takeIf { it.isNotBlank() }?.let { agent.bindConfig(it) }
                agent.updateDraft { it.copy(text = fullPrompt) }
                val started = agent.stream("grok_dm:${bot.id}")
                if (started != TurnStart.Started) {
                    appendBotReply(
                        bot = bot,
                        text = "Configure an API key first (Safety tab → API Keys) to chat with ${bot.name}.",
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
            } finally {
                collector.cancel()
                agent.removeApprover(approver)
                agent.release()
                if (activeAgent === agent) activeAgent = null
                _uiState.update { it.copy(isRunning = false, statusLabel = "", partialText = "", pendingApproval = null) }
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
internal fun GrokBotDmScreen(
    botId: String,
    onBack: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
) {
    val viewModel = pageViewModel<GrokBotDmViewModel>()
    LaunchedEffect(botId) {
        viewModel.bindBot(botId)
    }

    val uiState by viewModel.uiState.collectAsState()
    val bot = uiState.bot
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.partialText.length) {
        val target = (uiState.messages.size + if (uiState.isRunning) 1 else 0).coerceAtLeast(1) - 1
        listState.animateScrollToItem(target)
    }

    val chrome = remember(bot?.name, onBack, onOpenVirtualDisplay) {
        PageChromeContribution(
            titleContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = bot?.name ?: "Aiko",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AikoGrokPalette.TextPrimary,
                    )
                    bot?.handle?.let { h ->
                        Text(
                            text = h,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(bot.accentHex),
                        )
                    }
                }
            },
            actionsVisible = true,
            topBarLoad = TopBarLoad.None,
            leftAction = TopBarActionSpec(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
            ),
            menuItems = listOf(
                PageChromeMenuItem(
                    key = "vd_open",
                    title = "Open Virtual Display",
                    onClick = onOpenVirtualDisplay,
                ),
                PageChromeMenuItem(
                    key = "clear_dm",
                    title = "Clear Conversation",
                    onClick = { viewModel.clearChat() },
                ),
            ),
        )
    }
    RegisterPageChrome(chrome)

    AikoGrokTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AikoGrokPalette.Canvas)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    top = aikoScreenTopPadding() + 12.dp,
                    bottom = 12.dp,
                    start = 14.dp,
                    end = 14.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.messages.isEmpty() && !uiState.isRunning && bot != null) {
                    item {
                        GrokEmptyBotHero(bot = bot, onOpenVirtualDisplay = onOpenVirtualDisplay)
                    }
                }

                items(uiState.messages, key = { it.id }) { msg ->
                    GrokDmBubble(msg)
                }

                if (uiState.isRunning) {
                    item(key = "streaming") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = AikoGrokPalette.SurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .border(1.dp, AikoGrokPalette.Border, RoundedCornerShape(18.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = AikoGrokPalette.PrimaryPill,
                                    )
                                    Text(
                                        text = uiState.statusLabel.ifBlank { "Thinking…" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AikoGrokPalette.TextSecondary,
                                    )
                                }
                                if (uiState.partialText.isNotBlank()) {
                                    Text(
                                        text = uiState.partialText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AikoGrokPalette.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            InlineToolApprovalCard(
                request = uiState.pendingApproval as? ApprovalRequest.ToolExecution,
                botLabel = bot?.name,
                onAllow = { viewModel.resolveApproval(ApprovalDecision.Allow) },
                onDeny = { viewModel.resolveApproval(ApprovalDecision.Deny) },
            )

            // Grok-style pill composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = { viewModel.updateInput(it) },
                    placeholder = {
                        Text(
                            text = "Ask ${bot?.name ?: "Aiko"} anything…",
                            color = AikoGrokPalette.TextSecondary,
                        )
                    },
                    shape = RoundedCornerShape(26.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AikoGrokPalette.SurfaceElevated,
                        unfocusedContainerColor = AikoGrokPalette.Surface,
                        focusedBorderColor = AikoGrokPalette.TextPrimary.copy(alpha = 0.45f),
                        unfocusedBorderColor = AikoGrokPalette.Border,
                        focusedTextColor = AikoGrokPalette.TextPrimary,
                        unfocusedTextColor = AikoGrokPalette.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (uiState.isRunning) {
                    FilledIconButton(
                        onClick = { viewModel.stop() },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AikoGrokPalette.DangerContainer,
                            contentColor = AikoGrokPalette.Danger,
                        ),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                    }
                } else {
                    FilledIconButton(
                        onClick = { viewModel.send() },
                        enabled = uiState.inputText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AikoGrokPalette.PrimaryPill,
                            contentColor = AikoGrokPalette.PrimaryPillText,
                        ),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

@Composable
private fun GrokEmptyBotHero(
    bot: AikoBotProfile,
    onOpenVirtualDisplay: () -> Unit,
) {
    val accent = Color(bot.accentHex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.5.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = bot.badgeLetter,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        Text(
            text = bot.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AikoGrokPalette.TextPrimary,
        )
        Text(
            text = bot.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = AikoGrokPalette.TextSecondary,
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = AikoGrokPalette.SurfaceElevated,
            onClick = onOpenVirtualDisplay,
            modifier = Modifier.border(1.dp, AikoGrokPalette.Border, RoundedCornerShape(20.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = AikoGrokPalette.TextPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Launch Virtual Display",
                    style = MaterialTheme.typography.labelLarge,
                    color = AikoGrokPalette.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun GrokDmBubble(msg: AikoGroupMessage) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = if (msg.isUser) 20.dp else 6.dp,
                topEnd = if (msg.isUser) 6.dp else 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            ),
            color = when {
                msg.isError -> AikoGrokPalette.DangerContainer
                msg.isUser -> AikoGrokPalette.PrimaryPill
                else -> AikoGrokPalette.SurfaceElevated
            },
            modifier = Modifier
                .fillMaxWidth(if (msg.isUser) 0.85f else 0.94f)
                .then(
                    if (!msg.isUser && !msg.isError) {
                        Modifier.border(0.5.dp, AikoGrokPalette.Border, RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
                    } else {
                        Modifier
                    }
                ),
        ) {
            Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    msg.isError -> AikoGrokPalette.Danger
                    msg.isUser -> AikoGrokPalette.PrimaryPillText
                    else -> AikoGrokPalette.TextPrimary
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            )
        }
    }
}
