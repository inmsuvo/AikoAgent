package com.suvo.aiko.ui

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suvo.aiko.core.*
import com.suvo.aiko.core.AikoModels.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicBoolean

data class LiveToolStep(
    val tool: String,
    val summary: String,
    val status: String,
    val result: String,
    val durationMs: Long,
)

data class AikoUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    val activeBotId: String = "aiko_core",
    val bots: List<BotProfile> = emptyList(),
    val groups: List<BotGroup> = emptyList(),
    val llmConfigs: List<LlmProviderConfig> = emptyList(),
    val activeConfigId: String = "",
    val memories: List<MemoryEntry> = emptyList(),
    val rules: List<StandingRule> = emptyList(),
    val routines: List<RoutineItem> = emptyList(),
    val briefs: List<BriefArtifact> = emptyList(),
    val playbooks: List<DemoPlaybook> = emptyList(),
    val safetyConfig: SafetyConfig = SafetyConfig(true, true, true, false),
    val appPolicies: Map<String, AppPolicyMode> = emptyMap(),
    val auditLog: List<AuditRecord> = emptyList(),
    val mcpServers: List<McpServerConfig> = emptyList(),
    val agentMode: AgentMode = AgentMode.ACT,
    val agentSkills: List<AgentSkill> = emptyList(),
    val agentTodos: List<AgentTodo> = emptyList(),
    val agentHooks: List<AgentHook> = emptyList(),
    val checkpoints: List<WorkspaceCheckpoint> = emptyList(),
    val pendingQuestion: UserQuestionRequest? = null,
    val gatewayConfig: GatewayConfig = GatewayConfig("", "", "", false),
    val gatewayRunning: Boolean = false,
    val gatewayStatus: String = "Stopped",
    val totalPromptTokens: Long = 0L,
    val totalCompletionTokens: Long = 0L,
    val projects: List<AikoProject> = emptyList(),
    val activeProjectId: String = "",
    val chronicle: List<ChronicleEntry> = emptyList(),
    val deepThinkEnabled: Boolean = false,
    val deepSearchEnabled: Boolean = false,
    val dmMessages: Map<String, List<ChatMessage>> = emptyMap(),
    val groupMessages: Map<String, List<ChatMessage>> = emptyMap(),
    val isChatRunning: Boolean = false,
    val isGroupRunning: Boolean = false,
    val streamingText: String = "",
    val activeToolLabel: String = "",
    val liveToolSteps: List<LiveToolStep> = emptyList(),
    val isBriefGenerating: Boolean = false,
    val pendingApproval: ApprovalRequest? = null,
    val isRecordingDemo: Boolean = false,
    val recordedSteps: List<DemoStep> = emptyList(),
    val activeVirtualDisplayId: Int = -1,
    val floatingPreviewActive: Boolean = false,
)

class AikoViewModel(application: Application) : AndroidViewModel(application) {
    private val orchestrator = AikoAgentOrchestrator()
    private val briefEngine = BriefRoutineEngine()

    private val _state = MutableStateFlow(AikoUiState())
    val state: StateFlow<AikoUiState> = _state.asStateFlow()

    private var activeChatJob: Job? = null
    private var activeGroupJob: Job? = null
    private var chatCancelFlag = AtomicBoolean(false)
    private var groupCancelFlag = AtomicBoolean(false)
    private var approvalFuture: CompletableFuture<Boolean>? = null
    private var questionFuture: CompletableFuture<String>? = null

    init {
        TeachByDemoEngine.setChangeListener { refreshState() }
        FloatingPreviewService.setStateListener { refreshState() }
        refreshState()
    }

    fun refreshState() {
        val s = AikoStorage.get()
        val bots = s.bots
        val dmMap = LinkedHashMap<String, List<ChatMessage>>()
        for (b in bots) dmMap[b.id] = s.getDmMessages(b.id)
        val grpMap = LinkedHashMap<String, List<ChatMessage>>()
        for (g in s.groups) grpMap[g.id] = s.getGroupMessages(g.id)

        _state.update {
            it.copy(
                themeMode = s.themeMode,
                uiStyle = s.uiStyle,
                activeBotId = s.activeBotId,
                bots = bots,
                groups = s.groups,
                llmConfigs = s.llmConfigs,
                activeConfigId = s.activeConfigId,
                memories = s.memories,
                rules = s.rules,
                routines = s.routines,
                briefs = s.briefs,
                playbooks = s.playbooks,
                safetyConfig = s.safetyConfig,
                appPolicies = s.appPolicies,
                auditLog = s.auditLog,
                mcpServers = s.mcpServers,
                agentMode = s.agentMode,
                agentSkills = s.agentSkills,
                agentTodos = s.agentTodos,
                agentHooks = s.agentHooks,
                checkpoints = s.checkpoints,
                gatewayConfig = s.gatewayConfig,
                gatewayRunning = AikoGatewayBridge.get().isRunning,
                gatewayStatus = AikoGatewayBridge.get().lastStatus,
                totalPromptTokens = s.totalPromptTokens,
                totalCompletionTokens = s.totalCompletionTokens,
                projects = s.projects,
                activeProjectId = s.activeProjectId,
                chronicle = s.chronicle,
                deepThinkEnabled = s.isDeepThinkEnabled,
                deepSearchEnabled = s.isDeepSearchEnabled,
                dmMessages = dmMap,
                groupMessages = grpMap,
                isRecordingDemo = TeachByDemoEngine.isRecording(),
                recordedSteps = TeachByDemoEngine.getCapturedSteps(),
                activeVirtualDisplayId = VirtualDisplayController.get().activeDisplayId,
                floatingPreviewActive = FloatingPreviewService.isRunning(),
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) { AikoStorage.get().themeMode = mode; refreshState() }
    fun setUiStyle(style: UiStyle) { AikoStorage.get().uiStyle = style; refreshState() }

    fun selectActiveBot(botId: String) {
        if (_state.value.activeBotId != botId) stopChat()
        AikoStorage.get().activeBotId = botId
        refreshState()
    }

    fun resolveApproval(approved: Boolean) {
        val f = approvalFuture
        approvalFuture = null
        _state.update { it.copy(pendingApproval = null) }
        f?.complete(approved)
    }

    fun resolveUserQuestion(answer: String) {
        val f = questionFuture
        questionFuture = null
        _state.update { it.copy(pendingQuestion = null) }
        f?.complete(answer)
    }

    private fun makeCallbacks(): AikoAgentOrchestrator.TurnCallbacks =
        object : AikoAgentOrchestrator.TurnCallbacks {
            override fun onStreamDelta(accumulatedText: String) {
                _state.update { it.copy(streamingText = accumulatedText) }
            }
            override fun onToolStatus(toolLabel: String) {
                _state.update { it.copy(activeToolLabel = toolLabel) }
            }
            override fun onToolStep(toolName: String, summary: String, status: String, resultPreview: String, durationMs: Long) {
                _state.update { cur ->
                    val list = cur.liveToolSteps.toMutableList()
                    val step = LiveToolStep(toolName, summary, status, resultPreview, durationMs)
                    if (status != "running" && list.isNotEmpty() && list.last().tool == toolName && list.last().status == "running") {
                        list[list.lastIndex] = step
                    } else {
                        list.add(step)
                    }
                    cur.copy(liveToolSteps = list)
                }
            }
            override fun requestApproval(request: ApprovalRequest): CompletableFuture<Boolean> {
                val fut = CompletableFuture<Boolean>()
                approvalFuture = fut
                _state.update { it.copy(pendingApproval = request) }
                return fut
            }
            override fun requestUserQuestion(request: UserQuestionRequest): CompletableFuture<String> {
                val fut = CompletableFuture<String>()
                questionFuture = fut
                _state.update { it.copy(pendingQuestion = request) }
                return fut
            }
        }

    fun sendDm(botId: String, prompt: String, attachedImageB64: String? = null) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _state.value.isChatRunning) return
        val store = AikoStorage.get()
        val bot = store.getBot(botId) ?: return
        if (handleSlashCommand(bot, clean)) return
        val history = store.getDmMessages(bot.id)

        store.appendDmMessage(
            bot.id,
            ChatMessage(
                "usr_${UUID.randomUUID().toString().take(8)}",
                "user", "You", "@you", true, clean, 0xFF4F8CFFL, false, System.currentTimeMillis()
            )
        )
        chatCancelFlag = AtomicBoolean(false)
        _state.update { it.copy(isChatRunning = true, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList()) }
        refreshState()

        activeChatJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val reply = orchestrator.executeTurn(
                    getApplication(), bot, history, clean, attachedImageB64, makeCallbacks(), chatCancelFlag
                )
                store.appendDmMessage(bot.id, reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                store.appendDmMessage(
                    bot.id,
                    ChatMessage(
                        "err_${UUID.randomUUID().toString().take(8)}",
                        bot.id, bot.name, bot.handle, false,
                        "Error: ${e.message ?: "Unknown failure"}",
                        bot.accentHex, true, System.currentTimeMillis()
                    )
                )
            } finally {
                _state.update { it.copy(isChatRunning = false, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList(), pendingApproval = null, pendingQuestion = null) }
                refreshState()
            }
        }
    }

    fun stopChat() {
        chatCancelFlag.set(true)
        resolveApproval(false)
        resolveUserQuestion("Cancelled")
        activeChatJob?.cancel()
        activeChatJob = null
        _state.update { it.copy(isChatRunning = false, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList(), pendingApproval = null, pendingQuestion = null) }
    }

    fun clearDm(botId: String) {
        stopChat()
        AikoStorage.get().clearDmMessages(botId)
        refreshState()
    }

    fun sendGroupMessage(groupId: String, prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _state.value.isGroupRunning) return
        val store = AikoStorage.get()
        val group = store.getGroup(groupId) ?: return
        val history = store.getGroupMessages(groupId)

        store.appendGroupMessage(
            groupId,
            ChatMessage(
                "usr_${UUID.randomUUID().toString().take(8)}",
                "user", "You", "@you", true, clean, 0xFF4F8CFFL, false, System.currentTimeMillis()
            )
        )
        groupCancelFlag = AtomicBoolean(false)
        _state.update { it.copy(isGroupRunning = true, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList()) }
        refreshState()

        activeGroupJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val targets = orchestrator.resolveGroupTargets(group, clean)
                val runningHistory = history.toMutableList()
                for (bot in targets) {
                    if (groupCancelFlag.get()) break
                    _state.update { it.copy(streamingText = "", activeToolLabel = "") }
                    val reply = orchestrator.executeTurn(
                        getApplication(), bot, runningHistory.toList(), clean, makeCallbacks(), groupCancelFlag
                    )
                    store.appendGroupMessage(groupId, reply)
                    runningHistory.add(reply)
                    refreshState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                store.appendGroupMessage(
                    groupId,
                    ChatMessage(
                        "err_${UUID.randomUUID().toString().take(8)}",
                        "aiko", "Aiko", "@aiko", false,
                        "Group error: ${e.message ?: "Unknown failure"}",
                        0xFFDC2626L, true, System.currentTimeMillis()
                    )
                )
            } finally {
                _state.update { it.copy(isGroupRunning = false, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList(), pendingApproval = null, pendingQuestion = null) }
                refreshState()
            }
        }
    }

    fun stopGroup() {
        groupCancelFlag.set(true)
        resolveApproval(false)
        resolveUserQuestion("Cancelled")
        activeGroupJob?.cancel()
        activeGroupJob = null
        _state.update { it.copy(isGroupRunning = false, streamingText = "", activeToolLabel = "", liveToolSteps = emptyList(), pendingApproval = null, pendingQuestion = null) }
    }

    fun clearGroup(groupId: String) {
        stopGroup()
        AikoStorage.get().clearGroupMessages(groupId)
        refreshState()
    }

    fun createBot(name: String, handle: String, tagline: String, prompt: String, accentHex: Long) {
        val cleanName = name.trim().ifEmpty { return }
        val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@${it.ifEmpty { cleanName.lowercase().replace(" ", "_") }}" }
        AikoStorage.get().upsertBot(
            BotProfile(
                "bot_${UUID.randomUUID().toString().take(8)}",
                cleanName, cleanHandle,
                tagline.trim().ifEmpty { "Custom Aiko bot" },
                prompt.trim().ifEmpty { "You are $cleanName, a helpful assistant." },
                accentHex, false, false, ""
            )
        )
        refreshState()
    }

    fun togglePinBot(id: String) { AikoStorage.get().togglePinBot(id); refreshState() }
    fun deleteBot(id: String) { AikoStorage.get().deleteBot(id); refreshState() }

    fun createGroup(title: String, desc: String, memberIds: List<String>) {
        val cleanTitle = title.trim().ifEmpty { return }
        val members = memberIds.ifEmpty { listOf("aiko_core") }
        AikoStorage.get().upsertGroup(
            BotGroup("grp_${UUID.randomUUID().toString().take(8)}", cleanTitle, desc.trim(), members)
        )
        refreshState()
    }
    fun deleteGroup(id: String) { AikoStorage.get().deleteGroup(id); refreshState() }

    fun saveLlmConfig(
        editingId: String?, name: String, providerId: String, protocol: String,
        endpoint: String, apiKey: String, model: String
    ) {
        val id = editingId ?: "cfg_${UUID.randomUUID().toString().take(8)}"
        AikoStorage.get().upsertLlmConfig(
            LlmProviderConfig(id, name.trim(), providerId, protocol, endpoint.trim(), apiKey.trim(), model.trim(), System.currentTimeMillis()),
            true
        )
        refreshState()
    }
    fun activateLlmConfig(id: String) { AikoStorage.get().activeConfigId = id; refreshState() }
    fun deleteLlmConfig(id: String) { AikoStorage.get().deleteLlmConfig(id); refreshState() }

    fun addMemory(cat: String, title: String, content: String, pinned: Boolean) {
        if (title.isBlank() || content.isBlank()) return
        AikoStorage.get().addMemory(
            MemoryEntry("mem_${UUID.randomUUID().toString().take(8)}", cat, title.trim(), content.trim(), pinned, System.currentTimeMillis())
        )
        refreshState()
    }
    fun togglePinMemory(id: String) { AikoStorage.get().togglePinMemory(id); refreshState() }
    fun deleteMemory(id: String) { AikoStorage.get().deleteMemory(id); refreshState() }

    fun addRule(title: String, trigger: String, instruction: String) {
        if (title.isBlank() || instruction.isBlank()) return
        AikoStorage.get().addRule(
            StandingRule("rule_${UUID.randomUUID().toString().take(8)}", title.trim(), trigger.trim(), instruction.trim(), true)
        )
        refreshState()
    }
    fun toggleRule(id: String) { AikoStorage.get().toggleRule(id); refreshState() }
    fun deleteRule(id: String) { AikoStorage.get().deleteRule(id); refreshState() }

    fun addRoutine(title: String, prompt: String, intervalMins: Int) {
        if (title.isBlank() || prompt.isBlank()) return
        AikoStorage.get().addRoutine(
            RoutineItem("rt_${UUID.randomUUID().toString().take(8)}", title.trim(), prompt.trim(), intervalMins.coerceAtLeast(5), true, 0L)
        )
        RoutineScheduler.start(getApplication())
        refreshState()
    }
    fun toggleRoutine(id: String) {
        AikoStorage.get().toggleRoutine(id)
        RoutineScheduler.start(getApplication())
        refreshState()
    }
    fun deleteRoutine(id: String) { AikoStorage.get().deleteRoutine(id); refreshState() }

    fun generateMorningBrief(context: Context) {
        if (_state.value.isBriefGenerating) return
        _state.update { it.copy(isBriefGenerating = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                briefEngine.generateMorningBrief(context.applicationContext)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Morning Brief generated", Toast.LENGTH_SHORT).show()
                }
            } finally {
                _state.update { it.copy(isBriefGenerating = false) }
                refreshState()
            }
        }
    }

    fun runRoutineNow(context: Context, routine: RoutineItem) {
        viewModelScope.launch(Dispatchers.IO) {
            briefEngine.runRoutine(context, routine)
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Ran routine: ${routine.title}", Toast.LENGTH_SHORT).show()
            }
            refreshState()
        }
    }

    fun togglePinBrief(id: String) { AikoStorage.get().togglePinBrief(id); refreshState() }
    fun deleteBrief(id: String) { AikoStorage.get().deleteBrief(id); refreshState() }
    fun deletePlaybook(id: String) { AikoStorage.get().deletePlaybook(id); refreshState() }
    fun updateSafetyConfig(cfg: SafetyConfig) { AikoStorage.get().safetyConfig = cfg; refreshState() }
    fun setAppPolicy(pkg: String, mode: AppPolicyMode) { AikoStorage.get().setAppPolicy(pkg, mode); refreshState() }
    fun clearAuditLog() { AikoStorage.get().clearAuditLog(); refreshState() }

    override fun onCleared() {
        stopChat()
        stopGroup()
        super.onCleared()
    }

    fun addMcpServer(name: String, url: String, token: String) {
        if (name.isBlank() || url.isBlank()) return
        AikoStorage.get().addMcpServer(
            McpServerConfig("mcp_" + java.util.UUID.randomUUID().toString().substring(0, 8), name.trim(), url.trim(), token.trim())
        )
        refreshState()
    }

    fun deleteMcpServer(id: String) {
        AikoStorage.get().deleteMcpServer(id)
        refreshState()
    }

    fun setAgentMode(mode: AgentMode) {
        AikoStorage.get().agentMode = mode
        refreshState()
    }

    fun cycleAgentMode() {
        val next = when (_state.value.agentMode) {
            AgentMode.ACT -> AgentMode.PLAN
            AgentMode.PLAN -> AgentMode.ACCEPT_EDITS
            AgentMode.ACCEPT_EDITS -> AgentMode.AUTO
            AgentMode.AUTO -> AgentMode.ACT
        }
        setAgentMode(next)
    }

    fun saveGatewayConfig(token: String, chatId: String, webhook: String) {
        AikoStorage.get().gatewayConfig = GatewayConfig(token, chatId, webhook, AikoGatewayBridge.get().isRunning)
        refreshState()
    }

    fun toggleGateway(context: Context) {
        val gw = AikoGatewayBridge.get()
        if (gw.isRunning) gw.stop() else gw.start(context)
        val cur = AikoStorage.get().gatewayConfig
        AikoStorage.get().gatewayConfig = GatewayConfig(cur.telegramBotToken, cur.allowedChatId, cur.webhookUrl, gw.isRunning)
        refreshState()
    }

    fun addAgentSkill(name: String, trigger: String, procedure: String) {
        if (name.isBlank() || procedure.isBlank()) return
        AikoStorage.get().upsertAgentSkill(
            AgentSkill("sk_${UUID.randomUUID().toString().take(8)}", name.trim(), trigger.trim(), procedure.trim(), System.currentTimeMillis())
        )
        refreshState()
    }

    fun deleteAgentSkill(id: String) {
        AikoStorage.get().deleteAgentSkill(id)
        refreshState()
    }

    fun addAgentHook(phase: String, pattern: String, action: String, message: String) {
        if (pattern.isBlank()) return
        AikoStorage.get().addAgentHook(
            AgentHook("hk_${UUID.randomUUID().toString().take(8)}", phase, pattern.trim(), action, message.trim(), true)
        )
        refreshState()
    }

    fun toggleAgentHook(id: String) {
        AikoStorage.get().toggleAgentHook(id)
        refreshState()
    }

    fun deleteAgentHook(id: String) {
        AikoStorage.get().deleteAgentHook(id)
        refreshState()
    }

    fun clearAgentTodos() {
        AikoStorage.get().clearAgentTodos()
        refreshState()
    }

    fun restoreCheckpoint(context: Context, checkpointId: String) {
        val msg = orchestrator.restoreWorkspaceCheckpoint(context, "User", checkpointId)
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        refreshState()
    }

    fun compactDm(botId: String): String {
        val store = AikoStorage.get()
        val bot = store.getBot(botId) ?: return "Bot not found."
        val before = store.getDmMessages(botId)
        val after = orchestrator.compactMessages(bot, before, 1200)
        store.replaceDmMessages(botId, after)
        refreshState()
        return "Compacted conversation: ${before.size} -> ${after.size} messages."
    }

    private fun handleSlashCommand(bot: BotProfile, clean: String): Boolean {
        if (!clean.startsWith("/")) return false
        val store = AikoStorage.get()
        val cmd = clean.lowercase()
        val replyText: String = when {
            cmd == "/plan" -> {
                store.agentMode = AgentMode.PLAN
                "Switched to PLAN mode (read-only planning; mutating tools blocked)."
            }
            cmd == "/act" -> {
                store.agentMode = AgentMode.ACT
                "Switched to ACT mode (approval-gated execution)."
            }
            cmd == "/edits" -> {
                store.agentMode = AgentMode.ACCEPT_EDITS
                "Switched to ACCEPT_EDITS mode (workspace file edits auto-approved; phone/shell still ask)."
            }
            cmd == "/auto" -> {
                store.agentMode = AgentMode.AUTO
                "Switched to AUTO mode (auto-accept non-blocked tools)."
            }
            cmd == "/compact" -> compactDm(bot.id)
            cmd == "/skills" -> {
                val sks = store.agentSkills
                if (sks.isEmpty()) "No learned skills yet. Ask Aiko to save a reusable workflow or add one in Engine."
                else sks.joinToString("\n") { "- ${it.name}: ${it.triggerHint}" }
            }
            cmd == "/rewind" -> orchestrator.restoreWorkspaceCheckpoint(getApplication(), "User", "")
            else -> return false
        }
        store.appendDmMessage(
            bot.id,
            ChatMessage(
                "sys_${UUID.randomUUID().toString().take(8)}",
                bot.id, bot.name, bot.handle, false,
                replyText, bot.accentHex, false, System.currentTimeMillis()
            )
        )
        refreshState()
        return true
    }

    fun toggleDeepThink() {
        val s = AikoStorage.get()
        s.isDeepThinkEnabled = !s.isDeepThinkEnabled
        refreshState()
    }

    fun toggleDeepSearch() {
        val s = AikoStorage.get()
        s.isDeepSearchEnabled = !s.isDeepSearchEnabled
        refreshState()
    }

    fun createProject(name: String, instructions: String, knowledge: String) {
        if (name.isBlank()) return
        AikoStorage.get().upsertProject(
            AikoProject("prj_${UUID.randomUUID().toString().take(8)}", name.trim(), instructions.trim(), knowledge.trim(), System.currentTimeMillis()),
            true
        )
        refreshState()
    }

    fun selectProject(id: String) {
        val cur = AikoStorage.get().activeProjectId
        AikoStorage.get().activeProjectId = if (cur == id) "" else id
        refreshState()
    }

    fun deleteProject(id: String) {
        AikoStorage.get().deleteProject(id)
        refreshState()
    }

    fun addChronicleEntry(tag: String, summary: String) {
        if (summary.isBlank()) return
        AikoStorage.get().addChronicleEntry(
            ChronicleEntry("chr_${UUID.randomUUID().toString().take(8)}", tag.ifBlank { "Life" }, summary.trim(), System.currentTimeMillis())
        )
        refreshState()
    }

    fun deleteChronicleEntry(id: String) {
        AikoStorage.get().deleteChronicleEntry(id)
        refreshState()
    }

    fun generateCompanionCheckIn(context: Context) {
        val appCtx = context.applicationContext
        Toast.makeText(context, "Generating AI Companion Check-In...", Toast.LENGTH_SHORT).show()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                briefEngine.generateCompanionCheckIn(appCtx)
            }
            refreshState()
            Toast.makeText(appCtx, "Companion Check-In added to Chronicle", Toast.LENGTH_SHORT).show()
        }
    }
}
