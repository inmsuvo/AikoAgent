package com.suvo.aiko.app.duet

import kotlinx.serialization.Serializable

@Serializable
enum class MemoryCategory {
    PREFERENCE,
    FACT,
    WORKFLOW,
    LEARNING,
    PERSON,
}

@Serializable
data class HermesMemoryEntry(
    val id: String,
    val category: MemoryCategory,
    val title: String,
    val content: String,
    val pinned: Boolean = false,
    val sourceTag: String = "manual",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
enum class RuleScope {
    ALL_BOTS,
    PHONE_USE,
    CODING,
    MORNING_BRIEF,
}

@Serializable
data class StandingRule(
    val id: String,
    val title: String,
    val triggerCondition: String,
    val instruction: String,
    val scope: RuleScope = RuleScope.ALL_BOTS,
    val enabled: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class ScheduledRoutine(
    val id: String,
    val title: String,
    val botId: String = "aiko_core",
    val prompt: String,
    val intervalMinutes: Int = 1440,
    val enabled: Boolean = true,
    val isCompleted: Boolean = false,
    val lastRunMs: Long = 0L,
    val lastResultSummary: String = "",
)

@Serializable
enum class ArtifactKind {
    MORNING_BRIEF,
    REPORT,
    CODE,
    CHECKLIST,
    PLAN,
}

@Serializable
data class AikoArtifact(
    val id: String,
    val title: String,
    val kind: ArtifactKind,
    val contentMarkdown: String,
    val sourceBotName: String = "Aiko",
    val pinned: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class MorningBriefState(
    val generatedAtMs: Long = 0L,
    val headline: String = "Morning Brief",
    val contentMarkdown: String = "",
    val isGenerating: Boolean = false,
    val lastError: String? = null,
)

@Serializable
internal data class MemoriesEnvelope(val items: List<HermesMemoryEntry> = emptyList())

@Serializable
internal data class RulesEnvelope(val items: List<StandingRule> = emptyList())

@Serializable
internal data class RoutinesEnvelope(val items: List<ScheduledRoutine> = emptyList())

@Serializable
internal data class ArtifactsEnvelope(val items: List<AikoArtifact> = emptyList())
