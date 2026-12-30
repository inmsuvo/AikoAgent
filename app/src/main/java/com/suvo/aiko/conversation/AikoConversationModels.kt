package com.suvo.aiko.conversation

import kotlinx.serialization.Serializable

@Serializable
data class AikoConversationSummary(
    val id: String,
    val title: String,
    val titleEdited: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessagePreview: String = "",
    val turnCount: Int = 0,
    val pinned: Boolean = false,
    val rootId: String = id,
    val parentId: String? = null,
    val forkTurn: Int? = null
)

@Serializable
data class AikoTurnRecord(
    val conversationId: String,
    val turnIndex: Int,
    val role: String,
    val content: String,
    val reasoning: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class AikoCheckpoint(
    val id: String,
    val conversationId: String,
    val label: String,
    val turnCount: Int,
    val createdAt: Long,
    val turnsJson: String
)

data class AikoTurnBranchState(
    val current: Int,
    val total: Int,
    val variantConversationIds: List<String>
)

data class AikoConversationSearchResult(
    val summary: AikoConversationSummary,
    val matchedSnippet: String? = null,
    val matchedInTitle: Boolean = false,
    val matchedInBody: Boolean = false
)
