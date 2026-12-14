package com.suvo.aiko.okia.protocol

import com.suvo.aiko.okia.ImageLoader
import com.suvo.aiko.okia.message.ThinkingLevel
import com.suvo.aiko.okia.tooling.ToolDescriptor
import com.suvo.aiko.okia.transport.HttpTimeouts
import com.suvo.aiko.okia.transport.redactHeaders

data class RequestSnapshot(
    val endpoint: String,
    val apiKey: String,
    val model: String,
    val systemPrompt: String?,
    val temperature: Float,
    val maxTokens: Int,
    val headers: Map<String, String>,
    val timeouts: HttpTimeouts,
    val tools: List<ToolDescriptor>,
    val supportsImages: Boolean = false,
    val imageLoader: ImageLoader? = null,
    // WHY: null omits thinking parameters from the request, keeping provider defaults.
    val thinkingLevel: ThinkingLevel? = null
) {

    override fun toString(): String =
        "RequestSnapshot(endpoint=$endpoint, apiKey=██, model=$model, " +
                "systemPrompt=$systemPrompt, temperature=$temperature, maxTokens=$maxTokens, " +
                "thinkingLevel=$thinkingLevel, " +
                "headers=${redactHeaders(headers)}, timeouts=$timeouts, tools=$tools)"
}
