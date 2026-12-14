package com.suvo.aiko.api

import com.suvo.aiko.api.model.AgentState
import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest
import kotlinx.coroutines.flow.StateFlow

interface AgentControl {

    // WHY: terminal transitions publish final Agent.conversation before AgentState.Idle so host render bridges receive the last frame before stopping.
    val status: StateFlow<AgentState>

    // WHY: returns on request acceptance without awaiting tool cleanup; completion is observed via status becoming Idle.
    fun stop()

    // WHY: concurrent fan-out where the first non-Abstain decision wins regardless of registration order and cancels remaining approvers.
    fun addApprover(approver: Approver)

    fun removeApprover(approver: Approver)

    suspend fun decideApproval(request: ApprovalRequest): ApprovalDecision
}
