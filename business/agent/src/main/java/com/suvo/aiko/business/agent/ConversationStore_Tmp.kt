package com.suvo.aiko.business.agent

import com.suvo.aiko.okia.conversation.SessionSnapshot
import com.suvo.aiko.api.model.AgentState
import com.suvo.aiko.api.model.Conversation
import com.suvo.aiko.api.model.ConversationId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import com.suvo.aiko.okia.conversation.Conversation as OkiaConversation

interface ConversationStore_Tmp {

    suspend fun load(id: ConversationId): StoredConversation_Tmp?

    suspend fun exists(id: ConversationId): Boolean

    suspend fun create(id: ConversationId, firstUserInput: String, configId: String = "")

    @Deprecated("Dead method: draft has migrated to XRepo global storage.")
    suspend fun saveDraft(id: ConversationId, draftText: String) {
    }

    suspend fun setLastOpened(id: ConversationId?)

    fun track(
        agentScope: CoroutineScope,
        source: Flow<OkiaConversation?>,
        status: Flow<AgentState>,
        conversationId: () -> String?,
    ) {
    }
}

data class StoredConversation_Tmp(
    val snapshot: SessionSnapshot,
    val conversation: Conversation,
    val draftText: String = "",
    val configId: String = "",
)
