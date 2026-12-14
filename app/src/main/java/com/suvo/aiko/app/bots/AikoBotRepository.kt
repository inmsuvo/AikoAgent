package com.suvo.aiko.app.bots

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

object AikoBotRepository {

    private const val LOG_TAG = "suvo_aiko_BotRepo"
    private const val BOTS_FILE = "aiko_bots_v1.json"
    private const val GROUPS_FILE = "aiko_groups_v1.json"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun appFilesDir(): File = requireService<ApplicationService>().getApplication().filesDir

    private val defaultBots = listOf(
        AikoBotProfile(
            id = "aiko_core",
            name = "Aiko",
            handle = "@aiko",
            tagline = "Primary OS agent — phone control, planning & daily execution",
            systemPrompt = "You are Aiko, a decisive, personal Android Agent OS running natively on the user's phone. " +
                "You can inspect screens, operate apps on the Shizuku Virtual Display, run shell/Python tools, and coordinate tasks. " +
                "Be concise, grounded, and action-oriented.",
            accentHex = 0xFF7C4DFF,
            badgeLetter = "A",
            isPinned = true,
            isBuiltIn = true,
        ),
        AikoBotProfile(
            id = "aiko_operator",
            name = "Operator",
            handle = "@operator",
            tagline = "Shizuku Virtual Display & cross-app Phone-Use specialist",
            systemPrompt = "You are Aiko Operator (@operator), specialized in Android Phone-Use automation on the background Virtual Display. " +
                "Prefer minimal, deterministic UI actions (launch app, read accessibility tree, tap, type, verify state) and report exact outcomes.",
            accentHex = 0xFF00BFA5,
            badgeLetter = "O",
            isPinned = true,
            isBuiltIn = true,
        ),
        AikoBotProfile(
            id = "aiko_coder",
            name = "Coder",
            handle = "@coder",
            tagline = "Android, Kotlin, Python & Shell engineering specialist",
            systemPrompt = "You are Aiko Coder (@coder), an expert systems and Android engineer. " +
                "Write clean, production-grade Kotlin, Java, Python, and shell solutions with zero stubs. Verify edge cases and build configs.",
            accentHex = 0xFF2979FF,
            badgeLetter = "C",
            isPinned = true,
            isBuiltIn = true,
        ),
        AikoBotProfile(
            id = "aiko_researcher",
            name = "Researcher",
            handle = "@researcher",
            tagline = "Deep web synthesis, verification & structured briefs",
            systemPrompt = "You are Aiko Researcher (@researcher). Gather facts methodically, compare options with concrete metrics, " +
                "and surface trade-offs clearly without filler.",
            accentHex = 0xFFFF9100,
            badgeLetter = "R",
            isPinned = false,
            isBuiltIn = true,
        ),
        AikoBotProfile(
            id = "aiko_guardian",
            name = "Guardian",
            handle = "@guardian",
            tagline = "Safety review, permission checks & risk assessment",
            systemPrompt = "You are Aiko Guardian (@guardian), focused on Android privacy, permission hygiene, and safe command execution. " +
                "Flag destructive commands, credential leaks, or risky app actions before execution.",
            accentHex = 0xFFE91E63,
            badgeLetter = "G",
            isPinned = false,
            isBuiltIn = true,
        ),
    )

    private val defaultGroups = listOf(
        AikoGroupThread(
            id = "group_war_room",
            title = "Aiko War Room",
            description = "Collaborate with @aiko, @operator, and @coder in one thread",
            memberBotIds = listOf("aiko_core", "aiko_operator", "aiko_coder"),
            messages = listOf(
                AikoGroupMessage(
                    id = "welcome_war_room",
                    senderId = "aiko_core",
                    senderName = "Aiko",
                    senderHandle = "@aiko",
                    isUser = false,
                    content = "War Room ready. Mention @operator for Virtual Display phone tasks, @coder for code/shell, or post without a mention so the whole team collaborates.",
                    accentHex = 0xFF7C4DFF,
                ),
            ),
        ),
        AikoGroupThread(
            id = "group_research_ops",
            title = "Research & Safety Desk",
            description = "@researcher + @guardian verify sources and review risks",
            memberBotIds = listOf("aiko_researcher", "aiko_guardian"),
        ),
    )

    private val _bots = MutableStateFlow<List<AikoBotProfile>>(defaultBots)
    val bots: StateFlow<List<AikoBotProfile>> = _bots.asStateFlow()

    private val _activeBotId = MutableStateFlow("aiko_core")
    val activeBotId: StateFlow<String> = _activeBotId.asStateFlow()

    private val _groups = MutableStateFlow<List<AikoGroupThread>>(defaultGroups)
    val groups: StateFlow<List<AikoGroupThread>> = _groups.asStateFlow()

    @Volatile
    private var hydrated = false

    fun ensureLoaded() {
        if (hydrated) return
        synchronized(lock) {
            if (hydrated) return
            runCatching {
                val dir = appFilesDir()
                val botsFile = File(dir, BOTS_FILE)
                if (botsFile.exists()) {
                    val env = json.decodeFromString<BotsStorageEnvelope>(botsFile.readText())
                    if (env.bots.isNotEmpty()) {
                        _bots.value = env.bots
                        _activeBotId.value = env.activeBotId
                    }
                }
                val groupsFile = File(dir, GROUPS_FILE)
                if (groupsFile.exists()) {
                    val env = json.decodeFromString<GroupsStorageEnvelope>(groupsFile.readText())
                    if (env.groups.isNotEmpty()) {
                        _groups.value = env.groups
                    }
                }
            }.onFailure {
                Logger.w(LOG_TAG, "hydrate failed: ${it.message}")
            }
            hydrated = true
        }
    }

    fun getBot(botId: String): AikoBotProfile? {
        ensureLoaded()
        return _bots.value.firstOrNull { it.id == botId }
    }

    fun getActiveBot(): AikoBotProfile {
        ensureLoaded()
        return _bots.value.firstOrNull { it.id == _activeBotId.value } ?: _bots.value.first()
    }

    fun selectActiveBotForDm(botId: String): AikoBotProfile? {
        ensureLoaded()
        val bot = _bots.value.firstOrNull { it.id == botId } ?: return null
        synchronized(lock) {
            _activeBotId.value = bot.id
            persistBotsLocked()
        }
        ioScope.launch {
            runCatching {
                XRepo.llmConfigs.savePrompt(bot.systemPrompt)
            }.onFailure {
                Logger.w(LOG_TAG, "Failed to sync bot prompt to XRepo: ${it.message}")
            }
        }
        return bot
    }

    fun upsertBot(
        name: String,
        handle: String,
        tagline: String,
        systemPrompt: String,
        accentHex: Long,
        existingId: String? = null,
    ): AikoBotProfile {
        ensureLoaded()
        val cleanName = name.trim().ifEmpty { "Custom Bot" }
        val normalizedHandle = handle.trim()
            .removePrefix("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "")
            .ifEmpty { cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "bot" } }
        val finalHandle = "@$normalizedHandle"
        val profile = AikoBotProfile(
            id = existingId ?: "bot_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            handle = finalHandle,
            tagline = tagline.trim().ifEmpty { "Custom Aiko specialist bot" },
            systemPrompt = systemPrompt.trim().ifEmpty {
                "You are $cleanName ($finalHandle), a helpful specialist inside Aiko Agent OS."
            },
            accentHex = accentHex,
            badgeLetter = cleanName.first().uppercaseChar().toString(),
            isPinned = false,
            isBuiltIn = false,
        )
        synchronized(lock) {
            val current = _bots.value.toMutableList()
            val idx = current.indexOfFirst { it.id == profile.id }
            if (idx >= 0) current[idx] = profile else current.add(profile)
            _bots.value = current
            persistBotsLocked()
        }
        return profile
    }

    fun togglePinBot(botId: String) {
        ensureLoaded()
        synchronized(lock) {
            _bots.value = _bots.value.map {
                if (it.id == botId) it.copy(isPinned = !it.isPinned) else it
            }
            persistBotsLocked()
        }
    }

    fun deleteBot(botId: String) {
        ensureLoaded()
        synchronized(lock) {
            val target = _bots.value.firstOrNull { it.id == botId } ?: return
            if (target.isBuiltIn) return
            _bots.value = _bots.value.filterNot { it.id == botId }
            if (_activeBotId.value == botId) {
                _activeBotId.value = "aiko_core"
            }
            persistBotsLocked()
        }
    }

    fun getGroup(groupId: String): AikoGroupThread? {
        ensureLoaded()
        return _groups.value.firstOrNull { it.id == groupId }
    }

    fun createGroup(title: String, description: String, memberBotIds: List<String>): AikoGroupThread {
        ensureLoaded()
        val members = memberBotIds.distinct().ifEmpty { listOf("aiko_core", "aiko_operator") }
        val group = AikoGroupThread(
            id = "grp_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Aiko Squad" },
            description = description.trim().ifEmpty { "Multi-bot collaborative thread" },
            memberBotIds = members,
            updatedAtMs = System.currentTimeMillis(),
        )
        synchronized(lock) {
            _groups.value = listOf(group) + _groups.value
            persistGroupsLocked()
        }
        return group
    }

    fun appendGroupMessage(groupId: String, message: AikoGroupMessage) {
        ensureLoaded()
        synchronized(lock) {
            _groups.value = _groups.value.map { grp ->
                if (grp.id == groupId) {
                    grp.copy(
                        messages = grp.messages + message,
                        updatedAtMs = message.timestampMs,
                    )
                } else {
                    grp
                }
            }
            persistGroupsLocked()
        }
    }

    fun clearGroupMessages(groupId: String) {
        ensureLoaded()
        synchronized(lock) {
            _groups.value = _groups.value.map { grp ->
                if (grp.id == groupId) {
                    grp.copy(messages = emptyList(), updatedAtMs = System.currentTimeMillis())
                } else {
                    grp
                }
            }
            persistGroupsLocked()
        }
    }

    fun deleteGroup(groupId: String) {
        ensureLoaded()
        synchronized(lock) {
            _groups.value = _groups.value.filterNot { it.id == groupId }
            persistGroupsLocked()
        }
    }

    /**
     * Resolves which member bots should respond to [inputText].
     * If one or more `@handle` mentions match members in the group, only those bots respond in mention order.
     * Otherwise, all bots in the group respond sequentially.
     */
    fun resolveTargetBots(group: AikoGroupThread, inputText: String): List<AikoBotProfile> {
        ensureLoaded()
        val members = group.memberBotIds.mapNotNull { id -> _bots.value.firstOrNull { it.id == id } }
        if (members.isEmpty()) return listOf(getActiveBot())

        val lower = inputText.lowercase()
        val mentioned = members.filter { bot ->
            lower.contains(bot.handle.lowercase())
        }
        return mentioned.ifEmpty { members }
    }

    private fun persistBotsLocked() {
        runCatching {
            val file = File(appFilesDir(), BOTS_FILE)
            file.writeText(
                json.encodeToString(
                    BotsStorageEnvelope(
                        activeBotId = _activeBotId.value,
                        bots = _bots.value,
                    )
                )
            )
        }.onFailure {
            Logger.w(LOG_TAG, "persistBots failed: ${it.message}")
        }
    }

    private fun persistGroupsLocked() {
        runCatching {
            val file = File(appFilesDir(), GROUPS_FILE)
            file.writeText(json.encodeToString(GroupsStorageEnvelope(groups = _groups.value)))
        }.onFailure {
            Logger.w(LOG_TAG, "persistGroups failed: ${it.message}")
        }
    }
}
