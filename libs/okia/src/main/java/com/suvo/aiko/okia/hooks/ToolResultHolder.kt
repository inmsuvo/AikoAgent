package com.suvo.aiko.okia.hooks

import com.suvo.aiko.okia.message.ToolCallOutcome

class ToolResultHolder(
    initialOutcome: ToolCallOutcome
) {

    var outcome: ToolCallOutcome = initialOutcome
        private set

    var lastWriter: String? = null
        private set

    fun write(outcome: ToolCallOutcome, signature: String) {
        this.outcome = outcome
        lastWriter = signature
    }
}
