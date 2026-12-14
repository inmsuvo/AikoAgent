package com.suvo.aiko.api

import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest

// WHY: suspends without timeout until settled; cancellation means the request is voided (stopped or settled elsewhere) so implementations must dismiss UI on cancel.
interface Approver {
    suspend fun decide(request: ApprovalRequest): ApprovalDecision
}
