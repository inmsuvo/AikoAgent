package com.suvo.aiko.app.safety

import com.suvo.aiko.business.application.ApplicationService
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.UUID

@Serializable
enum class AppPermissionMode {
    ALLOW,
    ASK,
    BLOCK,
}

sealed interface SafetyPolicyVerdict {
    data object AutoAllow : SafetyPolicyVerdict
    data object RequireApproval : SafetyPolicyVerdict
    data class AutoBlock(val reason: String) : SafetyPolicyVerdict
}

@Serializable
data class AikoGuardrail(
    val id: String,
    val title: String,
    val description: String,
    val enabled: Boolean = true,
)

@Serializable
data class AikoAuditEvent(
    val id: String,
    val actor: String,
    val action: String,
    val target: String,
    val verdict: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Serializable
internal data class AikoSafetyEnvelope(
    val guardrails: List<AikoGuardrail> = emptyList(),
    val appPermissions: Map<String, AppPermissionMode> = emptyMap(),
    val auditLog: List<AikoAuditEvent> = emptyList(),
)

object AikoSafetyRepository {

    private const val LOG_TAG = "suvo_aiko_Safety"
    private const val SAFETY_FILE = "aiko_safety_v1.json"
    private const val MAX_AUDIT_ENTRIES = 200

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val lock = Any()

    private val defaultGuardrails = listOf(
        AikoGuardrail(
            id = "guard_credentials",
            title = "Sensitive Data & Credential Shield",
            description = "Prevent bots from reading or exfiltrating OTPs, passwords, or private keys.",
            enabled = true,
        ),
        AikoGuardrail(
            id = "guard_banking",
            title = "Banking & Payment App Lock",
            description = "Require explicit inline approval before any tap or input inside banking/UPI apps.",
            enabled = true,
        ),
        AikoGuardrail(
            id = "guard_shell",
            title = "Destructive Shell Guard",
            description = "Block rm -rf, package uninstall, and system settings mutations.",
            enabled = true,
        ),
        AikoGuardrail(
            id = "guard_vd_sandbox",
            title = "Virtual Display Isolation",
            description = "Prefer running background phone-use tasks inside the Shizuku Virtual Display instead of the main screen.",
            enabled = true,
        ),
    )

    private val _guardrails = MutableStateFlow(defaultGuardrails)
    val guardrails: StateFlow<List<AikoGuardrail>> = _guardrails.asStateFlow()

    private val _appPermissions = MutableStateFlow<Map<String, AppPermissionMode>>(emptyMap())
    val appPermissions: StateFlow<Map<String, AppPermissionMode>> = _appPermissions.asStateFlow()

    private val _auditLog = MutableStateFlow<List<AikoAuditEvent>>(
        listOf(
            AikoAuditEvent(
                id = "audit_init",
                actor = "Aiko Guard",
                action = "POLICY_LOADED",
                target = "Aiko Safety Engine",
                verdict = "ACTIVE",
            )
        )
    )
    val auditLog: StateFlow<List<AikoAuditEvent>> = _auditLog.asStateFlow()

    @Volatile
    private var hydrated = false

    private fun appFilesDir(): File = requireService<ApplicationService>().getApplication().filesDir

    fun ensureLoaded() {
        if (hydrated) return
        synchronized(lock) {
            if (hydrated) return
            runCatching {
                val file = File(appFilesDir(), SAFETY_FILE)
                if (file.exists()) {
                    val env = json.decodeFromString<AikoSafetyEnvelope>(file.readText())
                    if (env.guardrails.isNotEmpty()) _guardrails.value = env.guardrails
                    _appPermissions.value = env.appPermissions
                    if (env.auditLog.isNotEmpty()) _auditLog.value = env.auditLog
                }
            }.onFailure {
                Logger.w(LOG_TAG, "hydrate safety failed: ${it.message}")
            }
            hydrated = true
        }
    }

    fun evaluateToolPolicy(toolName: String, command: String): SafetyPolicyVerdict {
        ensureLoaded()
        val combined = "$toolName $command".lowercase(Locale.ROOT)
        val activeRules = _guardrails.value.filter { it.enabled }.map { it.id }.toSet()

        if ("guard_shell" in activeRules) {
            val destructivePatterns = listOf("rm -rf", "pm uninstall", "pm clear", "reboot", "format", "mkfs")
            if (destructivePatterns.any { combined.contains(it) }) {
                return SafetyPolicyVerdict.AutoBlock("Blocked by Destructive Shell Guard")
            }
        }

        if ("guard_credentials" in activeRules) {
            val credPatterns = listOf("password", "otp", "private_key", "id_rsa", "keystore", "seed phrase")
            if (credPatterns.any { combined.contains(it) }) {
                return SafetyPolicyVerdict.RequireApproval
            }
        }

        val perms = _appPermissions.value
        for ((pkg, mode) in perms) {
            if (combined.contains(pkg.lowercase(Locale.ROOT))) {
                return when (mode) {
                    AppPermissionMode.BLOCK -> SafetyPolicyVerdict.AutoBlock("Blocked by Per-App policy ($pkg)")
                    AppPermissionMode.ALLOW -> SafetyPolicyVerdict.AutoAllow
                    AppPermissionMode.ASK -> SafetyPolicyVerdict.RequireApproval
                }
            }
        }

        return SafetyPolicyVerdict.RequireApproval
    }

    fun toggleGuardrail(id: String) {
        ensureLoaded()
        synchronized(lock) {
            var toggledName = id
            var newState = true
            _guardrails.value = _guardrails.value.map { g ->
                if (g.id == id) {
                    toggledName = g.title
                    newState = !g.enabled
                    g.copy(enabled = newState)
                } else {
                    g
                }
            }
            appendAuditLocked(
                actor = "User",
                action = "GUARDRAIL_TOGGLE",
                target = toggledName,
                verdict = if (newState) "ENABLED" else "DISABLED",
            )
            persistLocked()
        }
    }

    fun setAppPermission(packageName: String, mode: AppPermissionMode) {
        ensureLoaded()
        synchronized(lock) {
            val updated = _appPermissions.value.toMutableMap()
            updated[packageName] = mode
            _appPermissions.value = updated
            appendAuditLocked(
                actor = "User",
                action = "APP_PERMISSION",
                target = packageName,
                verdict = mode.name,
            )
            persistLocked()
        }
    }

    fun getAppPermission(packageName: String): AppPermissionMode {
        ensureLoaded()
        return _appPermissions.value[packageName] ?: AppPermissionMode.ASK
    }

    fun recordAudit(actor: String, action: String, target: String, verdict: String) {
        ensureLoaded()
        synchronized(lock) {
            appendAuditLocked(actor, action, target, verdict)
            persistLocked()
        }
    }

    fun clearAuditLog() {
        ensureLoaded()
        synchronized(lock) {
            _auditLog.value = emptyList()
            persistLocked()
        }
    }

    private fun appendAuditLocked(actor: String, action: String, target: String, verdict: String) {
        val ev = AikoAuditEvent(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            actor = actor,
            action = action,
            target = target,
            verdict = verdict,
            timestampMs = System.currentTimeMillis(),
        )
        _auditLog.value = (listOf(ev) + _auditLog.value).take(MAX_AUDIT_ENTRIES)
    }

    private fun persistLocked() {
        runCatching {
            val file = File(appFilesDir(), SAFETY_FILE)
            file.writeText(
                json.encodeToString(
                    AikoSafetyEnvelope(
                        guardrails = _guardrails.value,
                        appPermissions = _appPermissions.value,
                        auditLog = _auditLog.value,
                    )
                )
            )
        }.onFailure {
            Logger.w(LOG_TAG, "persist safety failed: ${it.message}")
        }
    }
}
