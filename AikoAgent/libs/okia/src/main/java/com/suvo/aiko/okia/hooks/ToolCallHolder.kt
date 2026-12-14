package com.suvo.aiko.okia.hooks

import com.suvo.aiko.okia.message.ToolCallOutcome
import com.suvo.aiko.okia.tooling.ToolDescriptor

class ToolCallHolder(
    val id: String,
    val name: String,
    initialArgumentsJson: String,
    val descriptor: ToolDescriptor
) {

    var argumentsJson: String = initialArgumentsJson
        private set

    // WHY: setting outcome short-circuits tool execution and subsequent beforeToolCall hooks.
    var outcome: ToolCallOutcome? = null
        private set

    var lastWriter: String? = null
        private set

    fun write(argumentsJson: String, signature: String) {
        this.argumentsJson = argumentsJson
        lastWriter = signature
    }

    fun writeOutcome(outcome: ToolCallOutcome, signature: String) {
        this.outcome = outcome
        lastWriter = signature
    }
}
