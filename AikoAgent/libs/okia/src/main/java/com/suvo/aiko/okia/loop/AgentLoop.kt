package com.suvo.aiko.okia.loop

import com.suvo.aiko.okia.error.LLMError
import com.suvo.aiko.okia.error.RetryPolicy
import com.suvo.aiko.okia.event.StopCause
import com.suvo.aiko.okia.event.TurnEvent
import com.suvo.aiko.okia.hooks.Hooks
import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.protocol.ProtocolCompatMapper
import com.suvo.aiko.okia.protocol.RequestSnapshot
import com.suvo.aiko.okia.tooling.ToolRegistry
import com.suvo.aiko.okia.transport.HttpEngine

interface AgentLoop {

    // WHY: external cancellation propagates as CancellationException; Okia.send synthesizes TurnResult.Aborted from StopCause.
    suspend fun run(
        request: LoopRequest,
        onEvent: suspend (TurnEvent) -> Unit
    ): TurnResult
}

sealed interface TurnResult {

    data class Completed(val reason: CompletionReason) : TurnResult

    data class Failed(val error: LLMError) : TurnResult

    data class Aborted(val cause: StopCause) : TurnResult

    object IdleTimeout : TurnResult
}

enum class CompletionReason {
    Stop,
    Length
}

data class LoopRequest(
    val snapshot: RequestSnapshot,
    val history: List<Message>,
    val input: String,
    val options: LoopOptions,
    val idleTimeoutSeconds: Long?,
    val toolRegistry: ToolRegistry,
    val protocolMapper: ProtocolCompatMapper,
    val hooks: List<Hooks>,
    val httpEngine: HttpEngine,
    val retryPolicy: RetryPolicy,
    val repetitionConfig: RepetitionConfig? = null,
    val requestLogger: RequestLogger? = null,
    val onCommit: suspend (List<Message>) -> Unit
)
