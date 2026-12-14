package com.suvo.aiko.app.bots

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
import com.suvo.aiko.app.safety.AikoSafetyRepository
import com.suvo.aiko.app.safety.SafetyPolicyVerdict
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume

data class GroupStreamingBubble(
    val bot: AikoBotProfile,
    val statusLabel: String,
    val partialText: String,
)

data class GroupChatUiState(
    val group: AikoGroupThread? = null,
    val members: List<AikoBotProfile> = emptyList(),
    val inputText: String = "",
    val isRunning: Boolean = false,
    val streamingBubble: GroupStreamingBubble? = null,
    val pendingApproval: ApprovalRequest? = null,
    val pendingApprovalBotName: String? = null,
)

class GroupChatViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GroupChatUiState())
    val uiState: StateFlow<GroupChatUiState> = _uiState.asStateFlow()

    private var boundGroupId: String? = null
    private var activeRunJob: Job? = null
    private var activeAgent: Agent? = null
    private var approvalContinuation: CancellableContinuation<ApprovalDecision>? = null

    fun bindGroup(groupId: String) {
        if (boundGroupId == groupId) return
        boundGroupId = groupId
        AikoBotRepository.ensureLoaded()
        viewModelScope.launch {
            AikoBotRepository.groups.collectLatest { allGroups ->
                val grp = allGroups.firstOrNull { it.id == groupId }
                val allBots = AikoBotRepository.bots.value
                val members = grp?.memberBotIds?.mapNotNull { id -> allBots.firstOrNull { it.id == id } }.orEmpty()
                _uiState.update { it.copy(group = grp, members = members) }
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun insertMention(handle: String) {
        _uiState.update { current ->
            val prefix = if (current.inputText.isBlank()) "" else "${current.inputText.trimEnd()} "
            current.copy(inputText = "$prefix$handle ")
        }
    }

    fun clearHistory() {
        val id = boundGroupId ?: return
        stopRun()
        AikoBotRepository.clearGroupMessages(id)
    }

    fun resolveApproval(decision: ApprovalDecision) {
        val cont = approvalContinuation
        approvalContinuation = null
        _uiState.update { it.copy(pendingApproval = null, pendingApprovalBotName = null) }
        if (cont != null && cont.isActive) {
            cont.resume(decision)
        }
    }

    fun stopRun() {
        resolveApproval(ApprovalDecision.Deny)
        activeAgent?.stop()
        activeRunJob?.cancel()
        activeRunJob = null
        _uiState.update { it.copy(isRunning = false, streamingBubble = null) }
    }

    fun sendMessage() {
        val groupId = boundGroupId ?: return
        val group = _uiState.value.group ?: return
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isRunning) return

        val userMsg = AikoGroupMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            senderId = "user",
            senderName = "You",
            senderHandle = "@you",
            isUser = true,
            content = text,
        )
        AikoBotRepository.appendGroupMessage(groupId, userMsg)
        _uiState.update { it.copy(inputText = "", isRunning = true) }

        val targetBots = AikoBotRepository.resolveTargetBots(group, text)

        activeRunJob = viewModelScope.launch {
            try {
                for (bot in targetBots) {
                    try {
                        runSingleBotTurn(groupId = groupId, bot = bot, userPrompt = text)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        AikoBotRepository.appendGroupMessage(
                            groupId,
                            AikoGroupMessage(
                                id = "err_${UUID.randomUUID().toString().take(8)}",
                                senderId = bot.id,
                                senderName = bot.name,
                                senderHandle = bot.handle,
                                isUser = false,
                                content = "Error: ${e.message ?: e::class.simpleName ?: "Unknown failure"}",
                                accentHex = bot.accentHex,
                                isError = true,
                            ),
                        )
                    }
                }
            } finally {
                activeAgent = null
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        streamingBubble = null,
                        pendingApproval = null,
                        pendingApprovalBotName = null,
                    )
                }
            }
        }
    }

    private suspend fun runSingleBotTurn(
        groupId: String,
        bot: AikoBotProfile,
        userPrompt: String,
    ) {
        val latestGroup = AikoBotRepository.getGroup(groupId) ?: return
        val transcript = latestGroup.messages.takeLast(12).joinToString("\n") { msg ->
            "${msg.senderName} (${msg.senderHandle}): ${msg.content}"
        }
        val composedPrompt = buildString {
            appendLine("[ROLE: ${bot.name} (${bot.handle})]")
            appendLine("[PERSONA INSTRUCTIONS]")
            appendLine(bot.systemPrompt)
            appendLine()
            appendLine("[GROUP THREAD: ${latestGroup.title}]")
            if (transcript.isNotBlank()) {
                appendLine(transcript)
            }
            appendLine()
            appendLine("Respond directly as ${bot.name} (${bot.handle}) to the latest user message: \"$userPrompt\".")
            appendLine("Do not speak on behalf of other bots. Keep your reply focused and actionable.")
        }

        val agentManager = requireService<AgentManager>()
        val agent = agentManager.createTaskAgent(isPersistent = false)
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
                    approvalContinuation = cont
                    _uiState.update {
                        it.copy(
                            pendingApproval = request,
                            pendingApprovalBotName = bot.name,
                        )
                    }
                    cont.invokeOnCancellation {
                        if (approvalContinuation === cont) {
                            approvalContinuation = null
                        }
                        _uiState.update { it.copy(pendingApproval = null, pendingApprovalBotName = null) }
                    }
                }
            }
        }
        agent.addApprover(approver)

        val statusCollector = viewModelScope.launch {
            agent.status.collect { st ->
                val bubble = when (st) {
                    is AgentState.Thinking -> GroupStreamingBubble(
                        bot = bot,
                        statusLabel = "Thinking…",
                        partialText = st.text.orEmpty(),
                    )
                    is AgentState.ToolRunning -> GroupStreamingBubble(
                        bot = bot,
                        statusLabel = "Running ${st.label.ifBlank { st.toolName }}…",
                        partialText = _uiState.value.streamingBubble?.partialText.orEmpty(),
                    )
                    is AgentState.Generating -> GroupStreamingBubble(
                        bot = bot,
                        statusLabel = "Typing…",
                        partialText = st.text.orEmpty(),
                    )
                    is AgentState.WaitingApproval -> GroupStreamingBubble(
                        bot = bot,
                        statusLabel = "Waiting for approval…",
                        partialText = _uiState.value.streamingBubble?.partialText.orEmpty(),
                    )
                    is AgentState.Stopping -> GroupStreamingBubble(
                        bot = bot,
                        statusLabel = "Stopping…",
                        partialText = _uiState.value.streamingBubble?.partialText.orEmpty(),
                    )
                    is AgentState.Idle -> null
                }
                _uiState.update { it.copy(streamingBubble = bubble) }
            }
        }

        try {
            bot.linkedConfigId?.takeIf { it.isNotBlank() }?.let { agent.bindConfig(it) }
            agent.updateDraft { it.copy(text = composedPrompt) }
            val start = agent.stream("group_chat:${bot.id}")
            if (start != TurnStart.Started) {
                AikoBotRepository.appendGroupMessage(
                    groupId,
                    AikoGroupMessage(
                        id = "err_${UUID.randomUUID().toString().take(8)}",
                        senderId = bot.id,
                        senderName = bot.name,
                        senderHandle = bot.handle,
                        isUser = false,
                        content = "Could not start turn ($start). Check that an LLM provider is configured in Settings.",
                        accentHex = bot.accentHex,
                        isError = true,
                    ),
                )
                return
            }

            // Wait until agent transitions away from initial Idle (if needed) and then settles back to Idle.
            val finalState = agent.status.first { st ->
                st is AgentState.Idle && st.lastOutcome != null
            } as AgentState.Idle

            val lastTurn = agent.conversation.value.turns.lastOrNull()
            val fullText = lastTurn?.blocks
                ?.filterIsInstance<TurnBlock.Text>()
                ?.joinToString("\n\n") { it.text }
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: finalState.lastText?.trim()
                ?: lastTurn?.blocks
                    ?.filterIsInstance<TurnBlock.Failure>()
                    ?.firstOrNull()
                    ?.message
                ?: "(No response)"

            val isErr = finalState.lastOutcome == TurnOutcome.Failed ||
                lastTurn?.blocks?.any { it is TurnBlock.Failure } == true

            AikoBotRepository.appendGroupMessage(
                groupId,
                AikoGroupMessage(
                    id = "msg_${UUID.randomUUID().toString().take(8)}",
                    senderId = bot.id,
                    senderName = bot.name,
                    senderHandle = bot.handle,
                    isUser = false,
                    content = fullText,
                    accentHex = bot.accentHex,
                    isError = isErr,
                ),
            )
        } finally {
            statusCollector.cancel()
            agent.removeApprover(approver)
            agent.release()
            if (activeAgent === agent) {
                activeAgent = null
            }
        }
    }

    override fun onCleared() {
        stopRun()
        super.onCleared()
    }
}
