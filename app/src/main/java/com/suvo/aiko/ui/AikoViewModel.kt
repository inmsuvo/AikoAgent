package com.suvo.aiko.ui

import android.view.MotionEvent
import android.view.Surface
import androidx.lifecycle.ViewModel
import com.suvo.aiko.AikoApplication
import com.suvo.aiko.harness.AgentModel
import com.suvo.aiko.harness.HarnessLoop
import com.suvo.aiko.phoneuse.AikoAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class AikoUiState(
    val selectedTab: Int = 0,
    val activeBotId: String? = null,
    val bots: List<AgentModel.BotProfile> = emptyList(),
    val messages: List<AgentModel.AgentMessage> = emptyList(),
    val pendingApprovals: List<AgentModel.PendingApproval> = emptyList(),
    val routines: List<AgentModel.RoutineTask> = emptyList(),
    val memories: List<AgentModel.MemoryEntry> = emptyList(),
    val skills: List<AgentModel.SkillRecord> = emptyList(),
    val auditEntries: List<AgentModel.AuditEntry> = emptyList(),
    val standingRules: List<AgentModel.StandingRule> = emptyList(),
    val providerConfig: AgentModel.ProviderConfig? = null,
    val shizukuReady: Boolean = false,
    val a11yReady: Boolean = false,
    val virtualDisplayId: Int = -1,
    val userTakeover: Boolean = false,
    val demoRecording: Boolean = false,
    val lastStatusBanner: String = ""
)

class AikoViewModel : ViewModel() {

    private val app = AikoApplication.get()
    private val store = app.memoryStore
    private val policy = app.policyEngine
    private val vd = app.virtualDisplayController
    private val harness = app.harnessLoop

    private val _state = MutableStateFlow(AikoUiState())
    val state: StateFlow<AikoUiState> = _state.asStateFlow()

    init {
        harness.setListener(object : HarnessLoop.Listener {
            override fun onStateChanged() {
                refresh()
            }

            override fun onPendingApprovalsChanged(pending: MutableList<AgentModel.PendingApproval>) {
                _state.update { it.copy(pendingApprovals = pending.toList()) }
            }
        })
        refresh()
    }

    fun refresh() {
        val currentBot = _state.value.activeBotId
        _state.update {
            it.copy(
                bots = store.bots,
                messages = if (currentBot != null) store.getMessages(currentBot) else emptyList(),
                pendingApprovals = harness.pendingApprovals,
                routines = store.routines,
                memories = store.allMemories,
                skills = store.skills,
                auditEntries = store.auditEntries,
                standingRules = policy.standingRules,
                providerConfig = store.providerConfig,
                shizukuReady = vd.isShizukuReady(),
                a11yReady = AikoAccessibilityService.isConnected(),
                virtualDisplayId = vd.activeDisplayId,
                userTakeover = vd.isUserTakeoverActive(),
                demoRecording = AikoAccessibilityService.isDemoRecording()
            )
        }
    }

    fun selectTab(index: Int) {
        _state.update { it.copy(selectedTab = index, activeBotId = null) }
        refresh()
    }

    fun openBotChat(botId: String) {
        _state.update { it.copy(activeBotId = botId, messages = store.getMessages(botId)) }
    }

    fun closeBotChat() {
        _state.update { it.copy(activeBotId = null) }
        refresh()
    }

    fun sendMessage(text: String, useFastModel: Boolean = false) {
        val botId = _state.value.activeBotId ?: "aiko_main"
        val clean = text.trim()
        if (clean.isEmpty()) return
        harness.sendUserMessageAsync(botId, clean, useFastModel)
    }

    fun resolveApproval(approvalId: String, choice: AgentModel.ApprovalChoice) {
        harness.resolveApproval(approvalId, choice)
        refresh()
    }

    fun createRoutine(title: String, prompt: String, intervalMinutes: Int) {
        if (title.isBlank() || prompt.isBlank()) return
        store.upsertRoutine(
            AgentModel.RoutineTask(
                UUID.randomUUID().toString(),
                title.trim(),
                "aiko_main",
                prompt.trim(),
                intervalMinutes.coerceAtLeast(15),
                true,
                false,
                "Scheduled every ${intervalMinutes}m",
                0L
            )
        )
        refresh()
    }

    fun toggleRoutineComplete(taskId: String, done: Boolean) {
        store.markRoutineCompletedByUser(taskId, done)
        refresh()
    }

    fun toggleTeachByDemo(skillName: String) {
        if (AikoAccessibilityService.isDemoRecording()) {
            val md = AikoAccessibilityService.stopDemoRecordingAsMarkdown()
            val name = skillName.ifBlank { "Recorded Demo ${System.currentTimeMillis() % 1000}" }
            store.saveSkill(name, md, true)
            _state.update { it.copy(demoRecording = false, lastStatusBanner = "Saved Teach-by-Demo skill: $name") }
        } else {
            AikoAccessibilityService.startDemoRecording()
            _state.update { it.copy(demoRecording = true, lastStatusBanner = "Recording taps for Teach-by-Demo...") }
        }
        refresh()
    }

    fun requestShizuku() {
        vd.requestShizukuPermission(1001)
        refresh()
    }

    fun attachVirtualDisplaySurface(surface: Surface, width: Int, height: Int, dpi: Int) {
        Thread {
            val id = vd.createDisplay(surface, width, height, dpi)
            _state.update {
                it.copy(
                    virtualDisplayId = id,
                    lastStatusBanner = if (id > 0) "Virtual Display #$id active" else "Shizuku display bind failed"
                )
            }
            refresh()
        }.start()
    }

    fun releaseVirtualDisplay() {
        vd.releaseActiveDisplay()
        refresh()
    }

    fun launchOnVirtualDisplay(packageName: String) {
        val id = vd.activeDisplayId
        if (id <= 0) {
            _state.update { it.copy(lastStatusBanner = "Start Virtual Display first") }
            return
        }
        Thread {
            val res = vd.startApp(id, packageName)
            store.recordAudit("bot_social", "phone_launch_app", packageName, res.name)
            _state.update { it.copy(lastStatusBanner = "$packageName -> ${res.name}") }
            refresh()
        }.start()
    }

    fun toggleTakeover() {
        val next = !vd.isUserTakeoverActive()
        vd.setUserTakeoverActive(next)
        _state.update { it.copy(userTakeover = next) }
    }

    fun dispatchTakeoverTouch(event: MotionEvent) {
        if (vd.isUserTakeoverActive()) {
            vd.injectTouch(event)
        }
    }

    fun saveProviderConfig(
        type: AgentModel.ProviderType,
        baseUrl: String,
        apiKey: String,
        fastModel: String,
        reasoningModel: String
    ) {
        store.updateProviderConfig(
            AgentModel.ProviderConfig(
                type,
                baseUrl.trim(),
                apiKey.trim(),
                fastModel.trim(),
                reasoningModel.trim(),
                128000
            )
        )
        _state.update { it.copy(lastStatusBanner = "Saved ${type.name} BYOK config") }
        refresh()
    }

    fun removeStandingRule(ruleId: String) {
        policy.removeStandingRule(ruleId)
        refresh()
    }
}
