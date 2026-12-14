package com.suvo.aiko.app.duet

import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.business.application.ApplicationService
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

object DuetHermesRepository {

    private const val LOG_TAG = "suvo_aiko_DuetRepo"
    private const val MEMORIES_FILE = "aiko_hermes_memories_v1.json"
    private const val RULES_FILE = "aiko_standing_rules_v1.json"
    private const val ROUTINES_FILE = "aiko_routines_v1.json"
    private const val ARTIFACTS_FILE = "aiko_artifacts_v1.json"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun appFilesDir(): File = requireService<ApplicationService>().getApplication().filesDir

    private val starterMemories = listOf(
        HermesMemoryEntry(
            id = "mem_starter_1",
            category = MemoryCategory.PREFERENCE,
            title = "Direct & Zero-Stub Execution",
            content = "Prefer concise, concrete answers and complete working code without placeholder stubs.",
            pinned = true,
            sourceTag = "hermes_seed",
        ),
    )

    private val starterRules = listOf(
        StandingRule(
            id = "rule_starter_safety",
            title = "Confirm Destructive Actions",
            triggerCondition = "Before deleting files, sending external messages, or running destructive shell commands",
            instruction = "Pause and request explicit user confirmation with the exact target and command.",
            scope = RuleScope.ALL_BOTS,
            enabled = true,
        ),
        StandingRule(
            id = "rule_starter_brief",
            title = "Crisp Morning Brief Format",
            triggerCondition = "When generating the daily Morning Brief",
            instruction = "Structure into Top Priorities, Scheduled Routines Due, and Quick Action Suggestions in under 8 bullets.",
            scope = RuleScope.MORNING_BRIEF,
            enabled = true,
        ),
        StandingRule(
            id = "rule_starter_phone",
            title = "Verify Screen Before Tap",
            triggerCondition = "When automating apps on the Shizuku Virtual Display",
            instruction = "Confirm the active window and target element bounds before dispatching taps or text input.",
            scope = RuleScope.PHONE_USE,
            enabled = true,
        ),
    )

    private val starterRoutines = listOf(
        ScheduledRoutine(
            id = "routine_morning_brief",
            title = "Daily Morning Brief",
            botId = "aiko_core",
            prompt = "Compile my daily Morning Brief summarizing active priorities, due routines, and key focus areas.",
            intervalMinutes = 1440,
            enabled = true,
        ),
        ScheduledRoutine(
            id = "routine_evening_review",
            title = "Evening Progress Check-In",
            botId = "aiko_core",
            prompt = "Review completed tasks and suggest the top 3 priorities for tomorrow.",
            intervalMinutes = 1440,
            enabled = false,
        ),
    )

    private val _memories = MutableStateFlow<List<HermesMemoryEntry>>(starterMemories)
    val memories: StateFlow<List<HermesMemoryEntry>> = _memories.asStateFlow()

    private val _rules = MutableStateFlow<List<StandingRule>>(starterRules)
    val rules: StateFlow<List<StandingRule>> = _rules.asStateFlow()

    private val _routines = MutableStateFlow<List<ScheduledRoutine>>(starterRoutines)
    val routines: StateFlow<List<ScheduledRoutine>> = _routines.asStateFlow()

    private val _artifacts = MutableStateFlow<List<AikoArtifact>>(emptyList())
    val artifacts: StateFlow<List<AikoArtifact>> = _artifacts.asStateFlow()

    @Volatile
    private var hydrated = false

    fun ensureLoaded() {
        if (hydrated) return
        synchronized(lock) {
            if (hydrated) return
            val dir = runCatching { appFilesDir() }.getOrNull() ?: return
            runCatching {
                File(dir, MEMORIES_FILE).takeIf { it.exists() }?.let { f ->
                    val env = json.decodeFromString<MemoriesEnvelope>(f.readText())
                    if (env.items.isNotEmpty()) _memories.value = env.items
                }
            }.onFailure { Logger.w(LOG_TAG, "load memories failed: ${it.message}") }

            runCatching {
                File(dir, RULES_FILE).takeIf { it.exists() }?.let { f ->
                    val env = json.decodeFromString<RulesEnvelope>(f.readText())
                    if (env.items.isNotEmpty()) _rules.value = env.items
                }
            }.onFailure { Logger.w(LOG_TAG, "load rules failed: ${it.message}") }

            runCatching {
                File(dir, ROUTINES_FILE).takeIf { it.exists() }?.let { f ->
                    val env = json.decodeFromString<RoutinesEnvelope>(f.readText())
                    if (env.items.isNotEmpty()) _routines.value = env.items
                }
            }.onFailure { Logger.w(LOG_TAG, "load routines failed: ${it.message}") }

            runCatching {
                File(dir, ARTIFACTS_FILE).takeIf { it.exists() }?.let { f ->
                    val env = json.decodeFromString<ArtifactsEnvelope>(f.readText())
                    _artifacts.value = env.items
                }
            }.onFailure { Logger.w(LOG_TAG, "load artifacts failed: ${it.message}") }

            hydrated = true
        }
    }

    // --- Hermes Memories ---
    fun addMemory(
        category: MemoryCategory,
        title: String,
        content: String,
        pinned: Boolean = false,
        sourceTag: String = "manual",
    ): HermesMemoryEntry {
        ensureLoaded()
        val entry = HermesMemoryEntry(
            id = "mem_${UUID.randomUUID().toString().take(8)}",
            category = category,
            title = title.trim().ifEmpty { "Saved Fact" },
            content = content.trim(),
            pinned = pinned,
            sourceTag = sourceTag,
            updatedAtMs = System.currentTimeMillis(),
        )
        synchronized(lock) {
            _memories.value = listOf(entry) + _memories.value
            persistLocked(MEMORIES_FILE, json.encodeToString(MemoriesEnvelope(_memories.value)))
        }
        return entry
    }

    fun togglePinMemory(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _memories.value = _memories.value.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
            persistLocked(MEMORIES_FILE, json.encodeToString(MemoriesEnvelope(_memories.value)))
        }
    }

    fun deleteMemory(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _memories.value = _memories.value.filterNot { it.id == id }
            persistLocked(MEMORIES_FILE, json.encodeToString(MemoriesEnvelope(_memories.value)))
        }
    }

    // --- Standing Rules ---
    fun addStandingRule(
        title: String,
        triggerCondition: String,
        instruction: String,
        scope: RuleScope,
    ): StandingRule {
        ensureLoaded()
        val rule = StandingRule(
            id = "rule_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Standing Rule" },
            triggerCondition = triggerCondition.trim().ifEmpty { "Always" },
            instruction = instruction.trim(),
            scope = scope,
            enabled = true,
            updatedAtMs = System.currentTimeMillis(),
        )
        synchronized(lock) {
            _rules.value = listOf(rule) + _rules.value
            persistLocked(RULES_FILE, json.encodeToString(RulesEnvelope(_rules.value)))
        }
        return rule
    }

    fun toggleRuleEnabled(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _rules.value = _rules.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
            persistLocked(RULES_FILE, json.encodeToString(RulesEnvelope(_rules.value)))
        }
    }

    fun deleteRule(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _rules.value = _rules.value.filterNot { it.id == id }
            persistLocked(RULES_FILE, json.encodeToString(RulesEnvelope(_rules.value)))
        }
    }

    // --- Scheduled Routines ---
    fun addRoutine(
        title: String,
        prompt: String,
        intervalMinutes: Int,
        botId: String = "aiko_core",
    ): ScheduledRoutine {
        ensureLoaded()
        val routine = ScheduledRoutine(
            id = "rt_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Scheduled Check-In" },
            botId = botId,
            prompt = prompt.trim(),
            intervalMinutes = intervalMinutes.coerceAtLeast(15),
            enabled = true,
        )
        synchronized(lock) {
            _routines.value = listOf(routine) + _routines.value
            persistLocked(ROUTINES_FILE, json.encodeToString(RoutinesEnvelope(_routines.value)))
        }
        return routine
    }

    fun toggleRoutineEnabled(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _routines.value = _routines.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
            persistLocked(ROUTINES_FILE, json.encodeToString(RoutinesEnvelope(_routines.value)))
        }
    }

    fun toggleRoutineCompleted(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _routines.value = _routines.value.map { if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it }
            persistLocked(ROUTINES_FILE, json.encodeToString(RoutinesEnvelope(_routines.value)))
        }
    }

    fun markRoutineRan(id: String, summary: String) {
        ensureLoaded()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            _routines.value = _routines.value.map {
                if (it.id == id) it.copy(lastRunMs = now, lastResultSummary = summary.take(200)) else it
            }
            persistLocked(ROUTINES_FILE, json.encodeToString(RoutinesEnvelope(_routines.value)))
        }
    }

    fun deleteRoutine(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _routines.value = _routines.value.filterNot { it.id == id }
            persistLocked(ROUTINES_FILE, json.encodeToString(RoutinesEnvelope(_routines.value)))
        }
    }

    // --- Artifacts ---
    fun saveArtifact(
        title: String,
        kind: ArtifactKind,
        contentMarkdown: String,
        sourceBotName: String = "Aiko",
    ): AikoArtifact {
        ensureLoaded()
        val artifact = AikoArtifact(
            id = "art_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Untitled Artifact" },
            kind = kind,
            contentMarkdown = contentMarkdown.trim(),
            sourceBotName = sourceBotName,
            createdAtMs = System.currentTimeMillis(),
        )
        synchronized(lock) {
            _artifacts.value = listOf(artifact) + _artifacts.value
            persistLocked(ARTIFACTS_FILE, json.encodeToString(ArtifactsEnvelope(_artifacts.value)))
        }
        return artifact
    }

    fun togglePinArtifact(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _artifacts.value = _artifacts.value.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
            persistLocked(ARTIFACTS_FILE, json.encodeToString(ArtifactsEnvelope(_artifacts.value)))
        }
    }

    fun deleteArtifact(id: String) {
        ensureLoaded()
        synchronized(lock) {
            _artifacts.value = _artifacts.value.filterNot { it.id == id }
            persistLocked(ARTIFACTS_FILE, json.encodeToString(ArtifactsEnvelope(_artifacts.value)))
        }
    }

    /**
     * Compiles active Hermes memories + enabled Standing Rules into a system context block
     * and syncs it with the active Aiko bot persona in [XRepo].
     */
    fun buildInjectedSystemContext(): String {
        ensureLoaded()
        val activeRules = _rules.value.filter { it.enabled }
        val activeMemories = _memories.value.sortedByDescending { it.pinned }.take(15)
        return buildString {
            if (activeRules.isNotEmpty()) {
                appendLine("## Standing Rules")
                activeRules.forEach { r ->
                    appendLine("- [${r.scope.name}] **${r.title}** (When: ${r.triggerCondition}): ${r.instruction}")
                }
                appendLine()
            }
            if (activeMemories.isNotEmpty()) {
                appendLine("## Persistent Hermes Memory")
                activeMemories.forEach { m ->
                    val pin = if (m.pinned) "[PINNED] " else ""
                    appendLine("- $pin[${m.category.name}] **${m.title}**: ${m.content}")
                }
            }
        }.trim()
    }

    fun syncPromptToActiveAgent() {
        ensureLoaded()
        AikoBotRepository.ensureLoaded()
        val activeBot = AikoBotRepository.getActiveBot()
        val injected = buildInjectedSystemContext()
        val merged = buildString {
            appendLine(activeBot.systemPrompt.trim())
            if (injected.isNotBlank()) {
                appendLine()
                appendLine(injected)
            }
        }.trim()
        ioScope.launch {
            runCatching {
                XRepo.llmConfigs.savePrompt(merged)
            }.onFailure {
                Logger.w(LOG_TAG, "syncPromptToActiveAgent failed: ${it.message}")
            }
        }
    }

    private fun persistLocked(filename: String, payload: String) {
        runCatching {
            val file = File(appFilesDir(), filename)
            file.writeText(payload)
        }.onFailure {
            Logger.w(LOG_TAG, "persist $filename failed: ${it.message}")
        }
    }
}
