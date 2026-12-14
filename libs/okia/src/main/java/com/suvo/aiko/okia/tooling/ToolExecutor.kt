package com.suvo.aiko.okia.tooling

import com.suvo.aiko.okia.message.ToolCallOutcome

interface ToolExecutor {

    // WHY: execute must never throw; report errors as ToolCallOutcome.
    suspend fun execute(call: ToolCallContext): ToolCallOutcome

    // WHY: return Interrupted if never started, or Unknown if remote side effects may have occurred (never retried).
    fun onInterrupt(call: ToolCallContext): ToolCallOutcome
}
