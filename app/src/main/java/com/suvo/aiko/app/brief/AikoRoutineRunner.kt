package com.suvo.aiko.app.brief

import com.suvo.aiko.api.AgentManager
import com.suvo.aiko.api.TurnStart
import com.suvo.aiko.api.model.AgentState
import com.suvo.aiko.api.model.TurnBlock
import com.suvo.aiko.api.model.TurnOutcome
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AikoRoutineRunner {

    private const val LOG_TAG = "suvo_aiko_RoutineRunner"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _briefState = MutableStateFlow(MorningBriefState())
    val briefState: StateFlow<MorningBriefState> = _briefState.asStateFlow()

    private val _runningRoutineId = MutableStateFlow<String?>(null)
    val runningRoutineId: StateFlow<String?> = _runningRoutineId.asStateFlow()

    @Volatile
    private var heartbeatStarted = false

    fun startHeartbeatIfNeeded() {
        if (heartbeatStarted) return
        heartbeatStarted = true
        scope.launch {
            while (isActive) {
                delay(60_000L)
                runDueRoutines()
            }
        }
    }

    fun generateMorningBrief() {
        if (_briefState.value.isGenerating) return
        AikoMemoryRepository.ensureLoaded()
        _briefState.update { it.copy(isGenerating = true, lastError = null) }

        scope.launch {
            val dateStr = SimpleDateFormat("EEEE, MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date())
            val routines = AikoMemoryRepository.routines.value
            val activeRoutinesSummary = routines.filter { !it.isCompleted }.joinToString("\n") {
                "- ${it.title} (${if (it.enabled) "Active" else "Paused"}, every ${it.intervalMinutes}m)"
            }.ifBlank { "- No active routines yet." }

            val contextBlock = AikoMemoryRepository.buildInjectedSystemContext()
            val prompt = buildString {
                appendLine("Generate a concise, actionable Morning Brief for the user.")
                appendLine("Current date & time: $dateStr")
                appendLine()
                appendLine("Active Scheduled Routines & Check-Ins:")
                appendLine(activeRoutinesSummary)
                if (contextBlock.isNotBlank()) {
                    appendLine()
                    appendLine(contextBlock)
                }
                appendLine()
                appendLine("Deliver a crisp Markdown brief with: 1) Today's Focus, 2) Active Routines, and 3) Recommended Next Action.")
            }

            val result = executeTaskPrompt(prompt = prompt, sourceTag = "morning_brief")
            result.onSuccess { text ->
                val now = System.currentTimeMillis()
                AikoMemoryRepository.saveArtifact(
                    title = "Morning Brief · ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(now))}",
                    kind = ArtifactKind.MORNING_BRIEF,
                    contentMarkdown = text,
                    sourceBotName = "Aiko",
                )
                _briefState.value = MorningBriefState(
                    generatedAtMs = now,
                    headline = "Morning Brief · ${SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))}",
                    contentMarkdown = text,
                    isGenerating = false,
                    lastError = null,
                )
            }.onFailure { err ->
                _briefState.update {
                    it.copy(
                        isGenerating = false,
                        lastError = err.message ?: "Failed to generate Morning Brief",
                    )
                }
            }
        }
    }

    fun runRoutineNow(routineId: String, onDone: ((Boolean, String) -> Unit)? = null) {
        if (_runningRoutineId.value != null) {
            onDone?.invoke(false, "Another routine is already running")
            return
        }
        AikoMemoryRepository.ensureLoaded()
        val routine = AikoMemoryRepository.routines.value.firstOrNull { it.id == routineId } ?: return
        _runningRoutineId.value = routineId

        scope.launch {
            try {
                val bot = AikoBotRepository.getBot(routine.botId) ?: AikoBotRepository.getActiveBot()
                val contextBlock = AikoMemoryRepository.buildInjectedSystemContext()
                val prompt = buildString {
                    appendLine("[SCHEDULED ROUTINE: ${routine.title}]")
                    appendLine("Act as ${bot.name} (${bot.handle}): ${bot.systemPrompt}")
                    if (contextBlock.isNotBlank()) {
                        appendLine()
                        appendLine(contextBlock)
                    }
                    appendLine()
                    appendLine("Task: ${routine.prompt}")
                }
                val result = executeTaskPrompt(prompt = prompt, sourceTag = "routine:${routine.id}")
                result.onSuccess { output ->
                    AikoMemoryRepository.markRoutineRan(routine.id, output.lines().firstOrNull().orEmpty().ifBlank { "Completed" })
                    AikoMemoryRepository.saveArtifact(
                        title = "${routine.title} · Output",
                        kind = ArtifactKind.REPORT,
                        contentMarkdown = output,
                        sourceBotName = bot.name,
                    )
                    onDone?.invoke(true, "Completed")
                }.onFailure { err ->
                    val msg = err.message ?: "Routine failed"
                    AikoMemoryRepository.markRoutineRan(routine.id, "Error: $msg")
                    onDone?.invoke(false, msg)
                }
            } finally {
                _runningRoutineId.value = null
            }
        }
    }

    private suspend fun runDueRoutines() {
        AikoMemoryRepository.ensureLoaded()
        if (_runningRoutineId.value != null) return
        val now = System.currentTimeMillis()
        val due = AikoMemoryRepository.routines.value.firstOrNull { rt ->
            rt.enabled && !rt.isCompleted && rt.lastRunMs > 0L &&
                (now - rt.lastRunMs) >= rt.intervalMinutes.coerceAtLeast(15) * 60_000L
        } ?: return
        runRoutineNow(due.id)
    }

    private suspend fun executeTaskPrompt(prompt: String, sourceTag: String): Result<String> {
        return runCatching {
            val agent = requireService<AgentManager>().createTaskAgent(isPersistent = false)
            try {
                agent.updateDraft { it.copy(text = prompt) }
                val start = agent.stream(sourceTag)
                if (start != TurnStart.Started) {
                    error("Agent could not start ($start). Configure an LLM provider in Settings.")
                }
                val finalState = agent.status.first { st ->
                    st is AgentState.Idle && st.lastOutcome != null
                } as AgentState.Idle

                val lastTurn = agent.conversation.value.turns.lastOrNull()
                val text = lastTurn?.blocks
                    ?.filterIsInstance<TurnBlock.Text>()
                    ?.joinToString("\n\n") { it.text }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: finalState.lastText?.trim()
                    ?: lastTurn?.blocks
                        ?.filterIsInstance<TurnBlock.Failure>()
                        ?.firstOrNull()
                        ?.message
                    ?: error("No output returned from model")

                if (finalState.lastOutcome == TurnOutcome.Failed) {
                    error(text)
                }
                text
            } finally {
                agent.release()
            }
        }.onFailure {
            Logger.w(LOG_TAG, "executeTaskPrompt($sourceTag) failed: ${it.message}")
        }
    }
}
