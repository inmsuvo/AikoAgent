package com.suvo.aiko.okia

import com.suvo.aiko.okia.loop.LoopOptions

data class TurnOptions(
    val systemPrompt: String? = null,
    val model: String? = null,
    val temperature: Float? = null,
    val maxTokens: Int? = null,
    val loopOptions: LoopOptions? = null
)
