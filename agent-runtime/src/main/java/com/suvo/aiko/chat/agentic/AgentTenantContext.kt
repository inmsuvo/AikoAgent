package com.suvo.aiko.chat.agentic

import com.suvo.aiko.api.AgentControl
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

class AgentTenantContext(
    val tenantId: String,
    val conversationId: String? = null,
    val agentControl: AgentControl? = null,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AgentTenantContext>
}

suspend inline fun currentAgentTenantId(): String? = currentCoroutineContext()[AgentTenantContext]?.tenantId

suspend inline fun currentAgentConversationId(): String? = currentCoroutineContext()[AgentTenantContext]?.conversationId

suspend inline fun currentAgentControl(): AgentControl? =
    currentCoroutineContext()[AgentTenantContext]?.agentControl
