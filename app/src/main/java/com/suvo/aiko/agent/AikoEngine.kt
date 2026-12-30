package com.suvo.aiko.agent

import android.content.Context
import com.suvo.aiko.core.agent.AgentHost
import com.suvo.aiko.core.agent.AgentListener
import com.suvo.aiko.core.agent.AgentLoop
import com.suvo.aiko.core.agent.HistorySanitizer
import com.suvo.aiko.core.agent.PromptAssembler
import com.suvo.aiko.core.agent.TaskState
import com.suvo.aiko.core.llm.ChatMessage
import com.suvo.aiko.core.llm.LlmClient
import com.suvo.aiko.core.llm.OpenAiCompatClient
import com.suvo.aiko.core.llm.ProviderConfig
import com.suvo.aiko.core.llm.ToolCall
import com.suvo.aiko.core.memory.ContextCompactor
import com.suvo.aiko.core.memory.MemoryEntry
import com.suvo.aiko.core.memory.MemoryRanker
import com.suvo.aiko.core.memory.TokenEstimator
import com.suvo.aiko.core.tools.ApprovalPolicy
import com.suvo.aiko.core.tools.Approver
import com.suvo.aiko.core.tools.Capability
import com.suvo.aiko.core.tools.CapabilityProvider
import com.suvo.aiko.core.tools.CapabilityState
import com.suvo.aiko.core.tools.ToolEvent
import com.suvo.aiko.core.tools.ToolExecutor
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.util.CancellationToken
import com.suvo.aiko.conversation.AikoConversationDb
import com.suvo.aiko.conversation.AikoTurnRecord
import com.suvo.aiko.crash.AikoCrashBreadcrumbs
import com.suvo.aiko.data.AuditLog
import com.suvo.aiko.data.ConversationRepo
import com.suvo.aiko.data.Db
import com.suvo.aiko.data.ProviderRepo
import com.suvo.aiko.data.SecretStore
import com.suvo.aiko.data.Settings
import com.suvo.aiko.data.SqlMemoryStore
import com.suvo.aiko.data.TaskRepo
import com.suvo.aiko.data.UsageStore
import com.suvo.aiko.device.accessibility.AgentAccessibilityService
import com.suvo.aiko.device.accessibility.ScreenReader
import com.suvo.aiko.device.shizuku.ShizukuManager
import com.suvo.aiko.files.Workspace
import com.suvo.aiko.terminal.ExecResult
import com.suvo.aiko.terminal.LocalShellBackend
import com.suvo.aiko.tools.AikoBuiltinTools
import com.suvo.aiko.notes.NotesRepository
import com.suvo.aiko.tools.AikoDeviceTools
import com.suvo.aiko.core.audio.SpeakableText
import com.suvo.aiko.tools.AikoNotesTools
import com.suvo.aiko.tools.AikoAdvancedTools
import android.graphics.ImageFormat
import android.media.ImageReader
import com.suvo.aiko.connectors.Connector
import com.suvo.aiko.connectors.ConnectorRepo
import com.suvo.aiko.connectors.EmailClient
import com.suvo.aiko.shizuku.display.VirtualDisplayController
import com.suvo.aiko.codemode.CodeModeExecuteOptions
import com.suvo.aiko.codemode.CodeModeOutputItem
import com.suvo.aiko.codemode.CodeModeResult
import com.suvo.aiko.codemode.CodeModeSandbox
import com.suvo.aiko.miniapps.MiniAppKv
import com.suvo.aiko.teams.Team
import com.suvo.aiko.teams.TeamFiles
import com.suvo.aiko.tools.AikoWorkspaceExtraTools
import com.suvo.aiko.tools.AikoSystemTools
import com.suvo.aiko.tools.AikoRuntimeExtraTools
import com.suvo.aiko.tools.AikoLinuxTools
import com.suvo.aiko.tools.AikoAdvancedSubsystemTools
import java.util.UUID
import com.suvo.aiko.screen.DisplayNodeExtractor
import com.suvo.aiko.screen.DisplayNodeTable
import com.suvo.aiko.screen.TreeFormatter
import com.suvo.aiko.tools.AikoCodeModeTools
import com.suvo.aiko.tools.AikoVoiceTools
import com.suvo.aiko.voice.AudioPlayback
import com.suvo.aiko.voice.SystemTtsEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AikoEngineState(
    val providers: List<ProviderConfig> = emptyList(),
    val activeProvider: ProviderConfig? = null,
    val conversations: List<ConversationRepo.Conversation> = emptyList(),
    val activeConversationId: Long = -1L,
    val messages: List<ChatMessage> = emptyList(),
    val recentTasks: List<TaskState> = emptyList(),
    val memories: List<MemoryEntry> = emptyList(),
    val shizukuState: String = "NOT_INSTALLED",
    val shizukuIdentity: String = "",
    val accessibilityConnected: Boolean = false,
    val workspaceFiles: List<String> = emptyList(),
    val connectors: List<Connector> = emptyList(),
    val virtualDisplayId: Int = -1,
    val virtualDisplayStatus: String = "Stopped",
    val toolCount: Int = 0,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val streamingText: String = "",
    val streamingReasoning: String = "",
    val activeToolStatus: String = "",
    val pendingApproval: Approver.Request? = null,
    val lastError: String? = null
)

object AikoEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var appCtx: Context
    private lateinit var db: Db
    private lateinit var settings: Settings
    private lateinit var providerRepo: ProviderRepo
    private lateinit var conversationRepo: ConversationRepo
    private lateinit var memoryStore: SqlMemoryStore
    private lateinit var taskRepo: TaskRepo
    private lateinit var usageStore: UsageStore
    private lateinit var auditLog: AuditLog
    private lateinit var toolRegistry: ToolRegistry
    private lateinit var approvalPolicy: ApprovalPolicy
    private lateinit var toolExecutor: ToolExecutor
    private lateinit var shizuku: ShizukuManager
    private lateinit var localShell: LocalShellBackend
    private lateinit var workspace: Workspace
    private lateinit var connectorRepo: ConnectorRepo
    private lateinit var virtualDisplay: VirtualDisplayController
    private lateinit var codeSandbox: CodeModeSandbox
    private lateinit var miniAppKv: MiniAppKv
    private lateinit var teamFiles: TeamFiles
    @Volatile private var vdReader: ImageReader? = null

    @Volatile private var initialized = false
    @Volatile private var activeLoop: AgentLoop? = null
    @Volatile private var activeCancel: CancellationToken? = null
    @Volatile private var approvalDeferred: CompletableDeferred<Approver.Outcome>? = null

    private val _state = MutableStateFlow(AikoEngineState())
    val state: StateFlow<AikoEngineState> = _state.asStateFlow()

    fun init(ctx: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appCtx = ctx.applicationContext
            SecretStore.attach(appCtx)
            db = Db.get(appCtx)
            settings = Settings.get(appCtx)
            providerRepo = ProviderRepo(db, SecretStore.get())
            conversationRepo = ConversationRepo(db)
            memoryStore = SqlMemoryStore(db)
            taskRepo = TaskRepo(db)
            usageStore = UsageStore.get(appCtx)
            auditLog = AuditLog(db)

            workspace = Workspace(appCtx)
            val tmpDir = File(appCtx.cacheDir, "shell_tmp").apply { mkdirs() }
            localShell = LocalShellBackend(workspace.root(), tmpDir, emptyMap())
            shizuku = ShizukuManager(appCtx)
            shizuku.addListener { refreshDeviceStatus() }
            AgentAccessibilityService.addListener { refreshDeviceStatus() }

            toolRegistry = ToolRegistry()
            AikoBuiltinTools.registerAll(toolRegistry, memoryStore, settings)
            NotesRepository.init(appCtx)
            AikoDeviceTools.registerAll(toolRegistry, appCtx, shizuku, localShell, workspace)
            AikoNotesTools.registerAll(toolRegistry)
            AikoVoiceTools.registerAll(toolRegistry, appCtx, settings)
            connectorRepo = ConnectorRepo(settings.raw(), SecretStore.get())
            virtualDisplay = VirtualDisplayController.create(appCtx)
            codeSandbox = CodeModeSandbox()
            AikoCodeModeTools.registerAll(toolRegistry, codeSandbox)
            miniAppKv = MiniAppKv(File(appCtx.filesDir, "aiko_kv.db"))
            teamFiles = TeamFiles.under(appCtx.filesDir)
            AikoWorkspaceExtraTools.registerAll(toolRegistry, appCtx, miniAppKv, teamFiles)
            AikoSystemTools.registerAll(toolRegistry, appCtx)
            AikoRuntimeExtraTools.registerAll(toolRegistry, appCtx, workspace)
            AikoLinuxTools.registerAll(toolRegistry, appCtx)
            AikoAdvancedSubsystemTools.registerAll(toolRegistry, appCtx)
            AikoAdvancedTools.registerAll(toolRegistry, appCtx, connectorRepo) { pkg ->
                runBlocking { launchOnVirtualDisplaySync(pkg) }
            }

            approvalPolicy = ApprovalPolicy()
            settings.applyTo(approvalPolicy)

            val capabilities = object : CapabilityProvider {
                override fun state(capability: Capability): CapabilityState = CapabilityState.AVAILABLE
                override fun detail(capability: Capability): String = "ready"
            }

            val approver = Approver { req, timeoutMs, cancel ->
                val deferred = CompletableDeferred<Approver.Outcome>()
                approvalDeferred = deferred
                cancel.onCancel { deferred.complete(Approver.Outcome.DENIED) }
                _state.update { it.copy(pendingApproval = req) }
                val outcome = runBlocking {
                    withTimeoutOrNull(timeoutMs) { deferred.await() } ?: Approver.Outcome.TIMED_OUT
                }
                approvalDeferred = null
                _state.update { it.copy(pendingApproval = null) }
                outcome
            }

            val sink = ToolEvent.Sink { ev ->
                try {
                    auditLog.onEvent(ev)
                } catch (_: Throwable) {
                }
            }

            toolExecutor = ToolExecutor(toolRegistry, capabilities, approvalPolicy, approver, sink)
            initialized = true
            refreshAll()
        }
    }

    fun refreshDeviceStatus() {
        if (!initialized) return
        scope.launch {
            val st = shizuku.state().name
            val id = runCatching { shizuku.identity() }.getOrDefault("")
            val a11y = AgentAccessibilityService.isConnected()
            val files = workspace.root().listFiles()
                ?.sortedBy { it.name.lowercase() }
                ?.map { if (it.isDirectory) "[D] ${it.name}" else "${it.name} (${it.length()} B)" }
                ?: emptyList()
            _state.update {
                it.copy(
                    shizukuState = st,
                    shizukuIdentity = id,
                    accessibilityConnected = a11y,
                    workspaceFiles = files,
                    toolCount = toolRegistry.all().size
                )
            }
        }
    }

    fun workspaceRoot(): File? = if (initialized) workspace.root() else null

    fun requestShizukuPermission(): Boolean {
        if (!initialized) return false
        return shizuku.requestPermission()
    }

    suspend fun runShell(command: String, useShizuku: Boolean): ExecResult = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext ExecResult.backendError("aiko", "Engine not initialized")
        val backend = if (useShizuku) shizuku else localShell
        val res = backend.run(command, null, 20_000L, CancellationToken())
        refreshDeviceStatus()
        res
    }

    suspend fun readLiveScreenTree(): Result<String> = withContext(Dispatchers.IO) {
        val svc = AgentAccessibilityService.get()
            ?: return@withContext Result.failure(IllegalStateException("Accessibility service not enabled"))
        try {
            val snap = ScreenReader.read(svc, appCtx.resources.displayMetrics, 80, false)
            Result.success(snap.json.toString(2))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun refreshAll() {
        if (!initialized) return
        scope.launch {
            val providers = providerRepo.list()
            val activeProv = providerRepo.active()
            val convs = conversationRepo.list(null, 50)
            val currentId = _state.value.activeConversationId.let { id ->
                if (id > 0 && convs.any { it.id == id }) id else convs.firstOrNull()?.id ?: -1L
            }
            val msgs = if (currentId > 0) {
                conversationRepo.messages(currentId, false).map { it.message }
            } else {
                emptyList()
            }
            val tasks = taskRepo.recent(25)
            val mems = memoryStore.all(null, 50)
            val conns = connectorRepo.list()
            _state.update {
                it.copy(
                    providers = providers,
                    activeProvider = activeProv,
                    conversations = convs,
                    activeConversationId = currentId,
                    messages = msgs,
                    recentTasks = tasks,
                    memories = mems,
                    connectors = conns,
                    toolCount = toolRegistry.all().size
                )
            }
            refreshDeviceStatus()
        }
    }

    suspend fun runJs(code: String): String = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext "Engine not initialized"
        val res = codeSandbox.execute(code, CodeModeExecuteOptions(timeoutMs = 10_000L))
        val logs = res.output.mapNotNull { (it as? CodeModeOutputItem.Text)?.text }.joinToString("\n")
        when (res) {
            is CodeModeResult.Success -> buildString {
                if (logs.isNotBlank()) append(logs).append("\n")
                append("=> ").append(res.value?.toString() ?: "undefined")
            }.trim()
            is CodeModeResult.Failure -> buildString {
                if (logs.isNotBlank()) append(logs).append("\n")
                append("Error (").append(res.error.kind.name).append("): ").append(res.error.message)
            }.trim()
        }
    }

    fun startVirtualDisplay() {
        if (!initialized) return
        scope.launch {
            _state.update { it.copy(virtualDisplayStatus = "Preparing Shizuku VirtualDisplay...") }
            val prep = virtualDisplay.prepare()
            if (prep.toString() != "Ready" && !prep.javaClass.simpleName.equals("Ready", ignoreCase = true)) {
                _state.update { it.copy(virtualDisplayStatus = "Prepare: ${prep.javaClass.simpleName}") }
                return@launch
            }
            val reader = ImageReader.newInstance(720, 1280, ImageFormat.YUV_420_888, 2)
            vdReader?.close()
            vdReader = reader
            val id = virtualDisplay.create(reader.surface, 720, 1280, 320)
            if (id > 0) {
                _state.update { it.copy(virtualDisplayId = id, virtualDisplayStatus = "Running (displayId=$id)") }
            } else {
                reader.close()
                vdReader = null
                _state.update { it.copy(virtualDisplayId = -1, virtualDisplayStatus = "Failed to create display") }
            }
        }
    }

    fun stopVirtualDisplay() {
        if (!initialized) return
        scope.launch {
            val id = _state.value.virtualDisplayId
            if (id > 0) virtualDisplay.release(id)
            vdReader?.close()
            vdReader = null
            _state.update { it.copy(virtualDisplayId = -1, virtualDisplayStatus = "Stopped") }
        }
    }

    suspend fun launchOnVirtualDisplaySync(pkg: String): String {
        val id = _state.value.virtualDisplayId
        if (id <= 0) return "VirtualDisplay is not running. Start it in Control hub first."
        val res = virtualDisplay.startApp(id, pkg)
        return "OK: $pkg -> ${res.javaClass.simpleName} (displayId=$id)"
    }

    fun saveEmailConnector(name: String, imapHost: String, smtpHost: String, username: String, password: String) {
        if (!initialized) return
        scope.launch {
            val c = Connector().apply {
                this.id = "email_${System.currentTimeMillis()}"
                this.type = Connector.EMAIL
                this.service = "email"
                this.name = name.trim().ifEmpty { username.trim() }
                this.account = username.trim()
                this.imapHost = imapHost.trim()
                this.smtpHost = smtpHost.trim()
                this.username = username.trim()
                this.password = password
                this.createdAt = System.currentTimeMillis()
            }
            connectorRepo.save(c)
            refreshAll()
        }
    }

    fun deleteConnector(id: String) {
        if (!initialized) return
        scope.launch {
            connectorRepo.delete(id)
            refreshAll()
        }
    }

    suspend fun testEmailConnector(c: Connector): Result<String> = withContext(Dispatchers.IO) {
        try {
            Result.success(EmailClient(c).test())
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun speakMessage(rawText: String) {
        if (!initialized || rawText.isBlank()) return
        scope.launch {
            val clean = SpeakableText.speakable(rawText).ifBlank { rawText }
            val tts = SystemTtsEngine(appCtx, settings)
            try {
                val pcm = tts.synthesize(clean, CancellationToken())
                AudioPlayback().play(pcm, null, CancellationToken(), null)
            } catch (t: Throwable) {
                _state.update { it.copy(lastError = "TTS failed: ${t.message}") }
            } finally {
                tts.close()
            }
        }
    }


    fun dumpSemanticTree(): String {
        if (!initialized) return "Engine not initialized."
        val svc = AgentAccessibilityService.get()
            ?: return "Accessibility service is not connected."
        val root = svc.root() ?: return "No active window root."
        val dm = appCtx.resources.displayMetrics
        val table = DisplayNodeTable()
        val ver = table.mintVersion()
        val pkg = svc.foregroundPackage().orEmpty().ifBlank { "unknown" }
        val extracted = DisplayNodeExtractor.extract(root, dm.widthPixels, dm.heightPixels, pkg, ver)
        return extracted.yaml
    }


    fun listTeams(): List<Team> {
        if (!initialized) return emptyList()
        return teamFiles.listTeams()
    }

    fun createTeam(name: String, purpose: String): Team? {
        if (!initialized || name.isBlank()) return null
        val t = Team(
            id = "team_" + UUID.randomUUID().toString().take(8),
            name = name.trim(),
            purpose = purpose.trim()
        )
        teamFiles.writeTeam(t)
        return t
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    fun resolveApproval(approved: Boolean) {
        approvalDeferred?.complete(if (approved) Approver.Outcome.APPROVED else Approver.Outcome.DENIED)
    }

    fun newConversation() {
        if (!initialized || _state.value.isRunning) return
        scope.launch {
            val id = conversationRepo.create("New chat", "aiko")
            AikoCrashBreadcrumbs.add("chat: new #$id")
            _state.update {
                it.copy(
                    activeConversationId = id,
                    messages = emptyList(),
                    lastError = null
                )
            }
            refreshAll()
        }
    }

    fun selectConversation(id: Long) {
        if (!initialized || _state.value.isRunning) return
        scope.launch {
            val msgs = conversationRepo.messages(id, false).map { it.message }
            _state.update { it.copy(activeConversationId = id, messages = msgs, lastError = null) }
        }
    }

    fun deleteConversation(id: Long) {
        if (!initialized || _state.value.isRunning) return
        scope.launch {
            conversationRepo.delete(id)
            runCatching { AikoConversationDb.get(appCtx).deleteConversation(id.toString()) }
            if (_state.value.activeConversationId == id) {
                _state.update { it.copy(activeConversationId = -1L, messages = emptyList()) }
            }
            refreshAll()
        }
    }

    fun togglePinConversation(id: Long, pinned: Boolean) {
        if (!initialized) return
        scope.launch {
            conversationRepo.setPinned(id, pinned)
            runCatching { AikoConversationDb.get(appCtx).setPinned(id.toString(), pinned) }
            refreshAll()
        }
    }

    fun forkConversationAtTurn(turnIndex: Int, onDone: (Long?) -> Unit = {}) {
        if (!initialized || _state.value.isRunning) {
            onDone(null)
            return
        }
        val sourceId = _state.value.activeConversationId
        if (sourceId <= 0L) {
            onDone(null)
            return
        }
        scope.launch {
            val sourceConv = conversationRepo.get(sourceId)
            val sourceMsgs = conversationRepo.messages(sourceId, false).map { it.message }
            if (sourceConv == null || turnIndex < 0 || turnIndex >= sourceMsgs.size) {
                onDone(null)
                return@launch
            }
            val branchDb = AikoConversationDb.get(appCtx)
            branchDb.syncConversation(
                conversationId = sourceId.toString(),
                title = sourceConv.title.ifBlank { "Chat" },
                messages = sourceMsgs
            )
            val slice = sourceMsgs.subList(0, turnIndex + 1)
            val newTitle = "${sourceConv.title.ifBlank { "Chat" }} (branch)"
            val newId = conversationRepo.create(newTitle, "aiko")
            slice.forEach { msg -> conversationRepo.append(newId, msg, "") }
            branchDb.forkFromTurn(sourceId.toString(), turnIndex, newId.toString())
            val loaded = conversationRepo.messages(newId, false).map { it.message }
            _state.update { it.copy(activeConversationId = newId, messages = loaded, lastError = null) }
            refreshAll()
            onDone(newId)
        }
    }

    fun restoreCheckpoint(checkpointId: String, onDone: (Boolean) -> Unit = {}) {
        if (!initialized || _state.value.isRunning) {
            onDone(false)
            return
        }
        val convId = _state.value.activeConversationId
        if (convId <= 0L) {
            onDone(false)
            return
        }
        scope.launch {
            val turns = AikoConversationDb.get(appCtx).restoreCheckpoint(checkpointId)
            if (turns == null) {
                onDone(false)
                return@launch
            }
            val restored = turns.map { turnToChatMessage(it) }
            conversationRepo.replaceMessages(convId, restored)
            val loaded = conversationRepo.messages(convId, false).map { it.message }
            _state.update { it.copy(messages = loaded, lastError = null) }
            refreshAll()
            onDone(true)
        }
    }

    fun syncFromBackupDb(onDone: (Int) -> Unit = {}) {
        if (!initialized) {
            onDone(0)
            return
        }
        scope.launch {
            val branchDb = AikoConversationDb.get(appCtx)
            val all = branchDb.listAll()
            var imported = 0
            all.forEach { summary ->
                val existingId = summary.id.toLongOrNull()
                if (existingId != null && conversationRepo.get(existingId) != null) {
                    return@forEach
                }
                val turns = branchDb.getTurns(summary.id)
                val newId = conversationRepo.create(summary.title.ifBlank { "Restored chat" }, "aiko")
                if (summary.pinned) conversationRepo.setPinned(newId, true)
                turns.forEach { t -> conversationRepo.append(newId, turnToChatMessage(t), "") }
                imported++
            }
            refreshAll()
            onDone(imported)
        }
    }

    private fun turnToChatMessage(turn: AikoTurnRecord): ChatMessage {
        val msg = when (turn.role.uppercase(Locale.US)) {
            "USER" -> ChatMessage.user(turn.content)
            "SYSTEM" -> ChatMessage.system(turn.content)
            else -> ChatMessage.assistant(turn.content)
        }
        if (turn.reasoning.isNotBlank()) {
            msg.reasoning = turn.reasoning
        }
        return msg
    }

    fun deleteMemory(id: Long) {
        if (!initialized) return
        scope.launch {
            memoryStore.delete(id)
            refreshAll()
        }
    }

    fun saveProvider(cfg: ProviderConfig, setDefault: Boolean) {
        if (!initialized) return
        scope.launch {
            val id = providerRepo.save(cfg)
            if (setDefault || providerRepo.list().size == 1) {
                providerRepo.setDefault(id)
            }
            AikoCrashBreadcrumbs.add("provider: saved ${cfg.name}")
            refreshAll()
        }
    }

    fun setDefaultProvider(id: Long) {
        if (!initialized) return
        scope.launch {
            providerRepo.setDefault(id)
            refreshAll()
        }
    }

    fun deleteProvider(id: Long) {
        if (!initialized) return
        scope.launch {
            providerRepo.delete(id)
            refreshAll()
        }
    }

    suspend fun testProvider(cfg: ProviderConfig): Result<String> = withContext(Dispatchers.IO) {
        val err = cfg.validate()
        if (err != null) return@withContext Result.failure(IllegalArgumentException(err))
        try {
            val reply = OpenAiCompatClient(cfg).testConnection(CancellationToken())
            Result.success(reply)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun fetchModels(cfg: ProviderConfig): Result<List<String>> = withContext(Dispatchers.IO) {
        if (cfg.baseUrl.isBlank()) return@withContext Result.failure(IllegalArgumentException("Base URL is required"))
        try {
            val models = OpenAiCompatClient(cfg).listModels(CancellationToken())
            Result.success(models)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun pauseRun() {
        activeLoop?.pause()
        _state.update { it.copy(isPaused = true) }
    }

    fun resumeRun() {
        activeLoop?.resume()
        _state.update { it.copy(isPaused = false) }
    }

    fun stopRun() {
        activeCancel?.cancel("Cancelled by user")
        approvalDeferred?.complete(Approver.Outcome.DENIED)
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (!initialized || text.isEmpty() || _state.value.isRunning) return

        scope.launch {
            val provider = providerRepo.active()
            if (provider == null) {
                _state.update { it.copy(lastError = "Add an LLM provider in Settings first.") }
                return@launch
            }
            val invalid = provider.validate()
            if (invalid != null) {
                _state.update { it.copy(lastError = "Provider config invalid: $invalid") }
                return@launch
            }

            val convId = if (_state.value.activeConversationId > 0) {
                _state.value.activeConversationId
            } else {
                conversationRepo.create(text.take(42), "aiko")
            }

            val existingConv = conversationRepo.get(convId)
            if (existingConv != null && (existingConv.title == "New chat" || existingConv.title.isBlank())) {
                conversationRepo.rename(convId, text.take(42))
            }

            settings.applyTo(approvalPolicy)
            val llm: LlmClient = OpenAiCompatClient(provider)
            val cancel = CancellationToken()
            activeCancel = cancel

            val task = TaskState(convId, text)
            val userMsg = ChatMessage.user(text)

            _state.update {
                it.copy(
                    activeConversationId = convId,
                    isRunning = true,
                    isPaused = false,
                    streamingText = "",
                    streamingReasoning = "",
                    activeToolStatus = "",
                    lastError = null
                )
            }

            val host = object : AgentHost {
                override fun buildMessages(t: TaskState): List<ChatMessage> {
                    val stored = conversationRepo.messages(convId, false)
                    val history = stored.map { it.message }
                    val summary = conversationRepo.summary(convId) ?: ""
                    val candidates = memoryStore.searchCandidates(t.goal, null, 30)
                    val ranked = MemoryRanker().rank(t.goal, candidates, 6, System.currentTimeMillis())

                    val assembler = PromptAssembler().apply {
                        characterName = "Aiko"
                        nowDescription = SimpleDateFormat("EEEE, MMM d, yyyy HH:mm", Locale.US).format(Date())
                        conversationSummary = summary
                        taskProgress = if (t.steps().isNotEmpty()) t.progressSummary(10) else ""
                        memories = ranked
                        userInstructions = settings.str(Settings.SYSTEM_INSTRUCTIONS, "")
                    }
                    val sysPrompt = assembler.build()
                    val compactor = ContextCompactor().apply {
                        triggerFraction = settings.contextTriggerFraction().toDouble()
                    }
                    val fixedTokens = TokenEstimator.estimate(sysPrompt)
                    val plan = compactor.plan(history, provider.contextWindowTokens, fixedTokens, false)
                    val kept = if (!plan.isEmpty()) {
                        val compacted = compactor.summarize(plan, summary, t.progressSummary(10), llm, cancel)
                        conversationRepo.applyCompaction(convId, compacted.summary, compacted.compactedIds)
                        plan.toKeep
                    } else {
                        history
                    }

                    val out = ArrayList<ChatMessage>(kept.size + 1)
                    out.add(ChatMessage.system(sysPrompt))
                    out.addAll(HistorySanitizer.sanitize(kept))
                    return out
                }

                override fun persist(t: TaskState, message: ChatMessage) {
                    conversationRepo.append(convId, message, t.id)
                    val updated = conversationRepo.messages(convId, false).map { it.message }
                    _state.update { it.copy(messages = updated) }
                }

                override fun saveTask(t: TaskState) {
                    taskRepo.save(t)
                }

                override fun toolDefinitions(): JSONArray {
                    return if (provider.supportsTools && settings.bool(Settings.TOOL_CALLING, true)) {
                        toolRegistry.openAiTools(object : CapabilityProvider {
                            override fun state(capability: Capability): CapabilityState = CapabilityState.AVAILABLE
                            override fun detail(capability: Capability): String = "ready"
                        })
                    } else {
                        JSONArray()
                    }
                }

                override fun compactForOverflow(t: TaskState): Boolean {
                    val stored = conversationRepo.messages(convId, false)
                    val history = stored.map { it.message }
                    val summary = conversationRepo.summary(convId) ?: ""
                    val compactor = ContextCompactor()
                    val plan = compactor.plan(history, provider.contextWindowTokens, 2000, true)
                    if (plan.isEmpty()) return false
                    val result = compactor.summarize(plan, summary, t.progressSummary(10), llm, cancel)
                    conversationRepo.applyCompaction(convId, result.summary, result.compactedIds)
                    return true
                }

                override fun visionEnabled(): Boolean = provider.supportsVision
            }

            val listener = object : AgentListener {
                override fun onTextDelta(t: TaskState, delta: String) {
                    _state.update { it.copy(streamingText = it.streamingText + delta) }
                }

                override fun onReasoningDelta(t: TaskState, delta: String) {
                    _state.update { it.copy(streamingReasoning = it.streamingReasoning + delta) }
                }

                override fun onToolCallPreparing(t: TaskState, toolName: String) {
                    _state.update { it.copy(activeToolStatus = "Preparing $toolName...") }
                }

                override fun onAssistantMessage(t: TaskState, message: ChatMessage) {
                    _state.update { it.copy(streamingText = "", streamingReasoning = "") }
                }

                override fun onToolExecuting(t: TaskState, call: ToolCall) {
                    _state.update { it.copy(activeToolStatus = "Running ${call.name}...") }
                }

                override fun onToolProgress(t: TaskState, call: ToolCall, message: String) {
                    _state.update { it.copy(activeToolStatus = "${call.name}: $message") }
                }

                override fun onToolResult(t: TaskState, call: ToolCall, result: ToolResult) {
                    _state.update { it.copy(activeToolStatus = "") }
                }

                override fun onNotice(t: TaskState, notice: String) {
                    _state.update { it.copy(activeToolStatus = notice) }
                }

                override fun onFinished(t: TaskState) {
                    val err = if (t.status == TaskState.Status.FAILED && t.error.isNotBlank()) t.error else null
                    _state.update {
                        it.copy(
                            isRunning = false,
                            isPaused = false,
                            streamingText = "",
                            streamingReasoning = "",
                            activeToolStatus = "",
                            lastError = err
                        )
                    }
                }
            }

            val loop = AgentLoop(llm, toolExecutor, host, settings.agentConfig(), listener, cancel)
            activeLoop = loop
            try {
                AikoCrashBreadcrumbs.add("agent: start conv=$convId")
                loop.run(task, userMsg)
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        isPaused = false,
                        streamingText = "",
                        streamingReasoning = "",
                        activeToolStatus = "",
                        lastError = t.message ?: t.javaClass.simpleName
                    )
                }
            } finally {
                activeLoop = null
                activeCancel = null
                refreshAll()
            }
        }
    }
}
