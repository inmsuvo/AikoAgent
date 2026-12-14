package com.suvo.aiko.app.demo

import android.content.Context
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.business.application.ApplicationService
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
enum class DemoStepKind {
    OPEN_APP,
    CLICK,
    TEXT_INPUT,
    SCROLL,
}

@Serializable
data class DemoStep(
    val index: Int,
    val kind: DemoStepKind,
    val packageName: String,
    val appLabel: String,
    val targetText: String = "",
    val viewId: String = "",
    val bounds: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

@Serializable
data class RecordedDemo(
    val id: String,
    val title: String,
    val steps: List<DemoStep>,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
internal data class DemosStorageEnvelope(
    val demos: List<RecordedDemo> = emptyList(),
)

object TeachByDemoRecorder {

    private const val LOG_TAG = "suvo_aiko_DemoRec"
    private const val DEMOS_FILE = "aiko_demos_v1.json"
    private const val MAX_STEPS_PER_DEMO = 80

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val lock = Any()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _liveSteps = MutableStateFlow<List<DemoStep>>(emptyList())
    val liveSteps: StateFlow<List<DemoStep>> = _liveSteps.asStateFlow()

    private val _savedDemos = MutableStateFlow<List<RecordedDemo>>(emptyList())
    val savedDemos: StateFlow<List<RecordedDemo>> = _savedDemos.asStateFlow()

    @Volatile
    private var hydrated = false
    private var lastPackage: String = ""
    private var lastStepSignature: String = ""
    private var lastStepTimeMs: Long = 0L

    fun ensureLoaded() {
        if (hydrated) return
        synchronized(lock) {
            if (hydrated) return
            runCatching {
                val file = File(requireService<ApplicationService>().getApplication().filesDir, DEMOS_FILE)
                if (file.exists()) {
                    val env = json.decodeFromString<DemosStorageEnvelope>(file.readText())
                    _savedDemos.value = env.demos
                }
            }.onFailure {
                Logger.w(LOG_TAG, "hydrate demos failed: ${it.message}")
            }
            hydrated = true
        }
    }

    fun startRecording() {
        ensureLoaded()
        synchronized(lock) {
            _liveSteps.value = emptyList()
            lastPackage = ""
            lastStepSignature = ""
            lastStepTimeMs = 0L
            _isRecording.value = true
        }
    }

    fun stopAndSave(title: String): RecordedDemo? {
        ensureLoaded()
        synchronized(lock) {
            _isRecording.value = false
            val captured = _liveSteps.value
            if (captured.isEmpty()) return null
            val demo = RecordedDemo(
                id = "demo_${UUID.randomUUID().toString().take(8)}",
                title = title.trim().ifEmpty { "Demo Workflow (${captured.size} steps)" },
                steps = captured,
                createdAtMs = System.currentTimeMillis(),
            )
            _savedDemos.value = listOf(demo) + _savedDemos.value
            _liveSteps.value = emptyList()
            persistLocked()
            return demo
        }
    }

    fun cancelRecording() {
        synchronized(lock) {
            _isRecording.value = false
            _liveSteps.value = emptyList()
        }
    }

    fun deleteDemo(demoId: String) {
        ensureLoaded()
        synchronized(lock) {
            _savedDemos.value = _savedDemos.value.filterNot { it.id == demoId }
            persistLocked()
        }
    }

    fun onAccessibilityEvent(context: Context, event: AccessibilityEvent) {
        if (!_isRecording.value) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        // Ignore Aiko's own UI while recording external app demonstrations
        if (pkg == context.packageName) return

        val kind = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg == lastPackage) return
                DemoStepKind.OPEN_APP
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> DemoStepKind.CLICK
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> DemoStepKind.TEXT_INPUT
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> DemoStepKind.SCROLL
            else -> return
        }

        val source = event.source
        val viewId = runCatching { source?.viewIdResourceName.orEmpty() }.getOrDefault("")
        val boundsStr = runCatching {
            if (source != null) {
                val rect = Rect()
                source.getBoundsInScreen(rect)
                "[${rect.left},${rect.top},${rect.right},${rect.bottom}]"
            } else {
                ""
            }
        }.getOrDefault("")

        val targetText = buildString {
            val eventText = event.text?.joinToString(" ") { it.toString() }.orEmpty().trim()
            val contentDesc = event.contentDescription?.toString().orEmpty().trim()
            val nodeText = runCatching { source?.text?.toString().orEmpty().trim() }.getOrDefault("")
            val chosen = eventText.ifEmpty { contentDesc.ifEmpty { nodeText } }
            append(chosen.take(120))
        }

        val now = System.currentTimeMillis()
        val sig = "$kind|$pkg|$viewId|$targetText"
        synchronized(lock) {
            if (!_isRecording.value) return
            if (_liveSteps.value.size >= MAX_STEPS_PER_DEMO) return
            // Debounce rapid duplicate scroll/text events within 600ms
            if (sig == lastStepSignature && (now - lastStepTimeMs) < 600L) return
            lastStepSignature = sig
            lastStepTimeMs = now
            lastPackage = pkg

            val appLabel = resolveAppLabel(context, pkg)
            val nextIdx = _liveSteps.value.size + 1
            val step = DemoStep(
                index = nextIdx,
                kind = kind,
                packageName = pkg,
                appLabel = appLabel,
                targetText = targetText,
                viewId = viewId,
                bounds = boundsStr,
                timestampMs = now,
            )
            _liveSteps.value = _liveSteps.value + step
        }
    }

    fun compileToPlaybookPrompt(demo: RecordedDemo): String = buildString {
        appendLine("Execute this learned Teach-by-Demo workflow on the Virtual Display step-by-step:")
        appendLine("Workflow: ${demo.title}")
        appendLine()
        demo.steps.forEach { step ->
            val targetDesc = buildString {
                if (step.targetText.isNotBlank()) append(" text=\"${step.targetText}\"")
                if (step.viewId.isNotBlank()) append(" id=${step.viewId}")
                if (step.bounds.isNotBlank()) append(" bounds=${step.bounds}")
            }
            when (step.kind) {
                DemoStepKind.OPEN_APP -> appendLine("${step.index}. Open app ${step.appLabel} (${step.packageName})")
                DemoStepKind.CLICK -> appendLine("${step.index}. Tap element in ${step.appLabel}:$targetDesc")
                DemoStepKind.TEXT_INPUT -> appendLine("${step.index}. Type into ${step.appLabel}:$targetDesc")
                DemoStepKind.SCROLL -> appendLine("${step.index}. Scroll in ${step.appLabel} (${step.packageName})$targetDesc")
            }
        }
        appendLine()
        appendLine("Verify each screen transition before proceeding to the next step and report the final result.")
    }

    private fun resolveAppLabel(context: Context, packageName: String): String = runCatching {
        val pm = context.packageManager
        val appInfo = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(appInfo).toString()
    }.getOrDefault(packageName)

    private fun persistLocked() {
        runCatching {
            val file = File(requireService<ApplicationService>().getApplication().filesDir, DEMOS_FILE)
            file.writeText(json.encodeToString(DemosStorageEnvelope(demos = _savedDemos.value)))
        }.onFailure {
            Logger.w(LOG_TAG, "persist demos failed: ${it.message}")
        }
    }
}
