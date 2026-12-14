package com.suvo.aiko.api

import com.suvo.aiko.api.model.AgentState
import kotlinx.coroutines.flow.StateFlow

interface AgentManager {
    val main: Agent

    val mainFlow: StateFlow<Agent>

    suspend fun switchTo(conversationId: String): Agent

    // WHY: leaves any currently running session executing in the background without interruption.
    fun startNewConversation(): Agent

    val activeStates: StateFlow<Map<String, AgentState>>

    fun createTaskAgent(isPersistent: Boolean = false): Agent

    fun destroy(conversationId: String)

    val control: AgentControl
}
