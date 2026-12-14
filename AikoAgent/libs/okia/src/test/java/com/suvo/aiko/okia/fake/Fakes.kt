package com.suvo.aiko.okia.fake

import com.suvo.aiko.okia.event.TurnEvent
import com.suvo.aiko.okia.loop.AgentLoop
import com.suvo.aiko.okia.loop.CompletionReason
import com.suvo.aiko.okia.loop.LoopRequest
import com.suvo.aiko.okia.loop.TurnResult
import com.suvo.aiko.okia.mcp.McpCallResult
import com.suvo.aiko.okia.mcp.McpClient
import com.suvo.aiko.okia.mcp.McpDiscoveredTool
import com.suvo.aiko.okia.mcp.McpServer
import com.suvo.aiko.okia.message.ContentBlock
import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.message.ToolCallOutcome
import com.suvo.aiko.okia.protocol.Compat
import com.suvo.aiko.okia.protocol.DeepSeekCompat
import com.suvo.aiko.okia.protocol.ProtocolCompatMapper
import com.suvo.aiko.okia.protocol.ProtocolEvent
import com.suvo.aiko.okia.protocol.RequestSnapshot
import com.suvo.aiko.okia.tooling.ToolCallContext
import com.suvo.aiko.okia.tooling.ToolDescriptor
import com.suvo.aiko.okia.tooling.ToolExecutor
import com.suvo.aiko.okia.tooling.ToolKind
import com.suvo.aiko.okia.transport.HttpEngine
import com.suvo.aiko.okia.transport.HttpRequest
import com.suvo.aiko.okia.transport.HttpResponse
import com.suvo.aiko.okia.transport.SseLine
import com.suvo.aiko.okia.transport.StreamResponse
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

// WHY: parseStream advances roundIndex per call (clamping at rounds.lastIndex); single-list ctor is 1-round, Flow ctor replays sharedFlow.
class FakeProtocolMapper(
    private val rounds: List<List<ProtocolEvent>>,
    private val sharedFlow: Flow<ProtocolEvent>? = null
) : ProtocolCompatMapper {
    constructor(events: List<ProtocolEvent>) : this(listOf(events))

    constructor(events: Flow<ProtocolEvent>) : this(emptyList(), events)

    val builtRequests = mutableListOf<HttpRequest>()
    val builtHistories = mutableListOf<List<Message>>()

    val builtSnapshots = mutableListOf<RequestSnapshot>()

    var beforeBuild: (suspend () -> Unit)? = null
    var buildRequestError: Throwable? = null

    // WHY: interruptRound simulates a mid-stream transport failure that never succeeds even if all events in that round are emitted.
    var interruptRound: Int? = null
    var interruptAfterEvents: Int = Int.MAX_VALUE
    var interruptError: Throwable = java.io.IOException("stream interrupted")

    var parseStreamCalls = 0
    private var roundIndex = 0

    override suspend fun buildRequest(
        snapshot: RequestSnapshot,
        history: List<Message>
    ): HttpRequest {
        beforeBuild?.invoke()
        builtRequests += requestOf(snapshot)
        builtHistories += history
        builtSnapshots += snapshot
        buildRequestError?.let { throw it }
        return requestOf(snapshot)
    }

    override suspend fun encodeToolResult(
        call: ContentBlock.ToolCall,
        outcome: ToolCallOutcome
    ): Message =
        Message.ToolResult(call.id, call.name, outcome)

    override fun parseStream(rawSseLines: Flow<SseLine>): Flow<ProtocolEvent> {
        parseStreamCalls++
        sharedFlow?.let { return it }
        val index = roundIndex.coerceAtMost(rounds.lastIndex)
        roundIndex++
        if (index == interruptRound) {
            return flow {
                var emitted = 0
                for (event in rounds[index]) {
                    if (emitted >= interruptAfterEvents) throw interruptError
                    emit(event)
                    emitted++
                }
                throw interruptError
            }
        }
        return rounds[index].asFlow()
    }

    override fun useApiKey(apiKey: String): Map<String, String> =
        if (apiKey.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $apiKey")

    override val compat: Compat get() = DeepSeekCompat()

    private fun requestOf(snapshot: RequestSnapshot): HttpRequest = HttpRequest(
        url = snapshot.endpoint,
        method = "POST",
        headers = useApiKey(snapshot.apiKey),
        body = null,
        timeouts = snapshot.timeouts
    )
}

class FakeHttpEngine : HttpEngine {
    var streamError: Throwable? = null
    var streamResult: () -> StreamResponse = { StreamResponse.Ok(200, emptyMap(), emptyFlow()) }
    val streamedRequests = mutableListOf<HttpRequest>()

    override suspend fun stream(request: HttpRequest): StreamResponse {
        streamedRequests += request
        streamError?.let { throw it }
        return streamResult()
    }

    override suspend fun unary(request: HttpRequest): HttpResponse =
        TODO("MCP transport lands in T8")

    override fun close(): Unit = Unit
}

class FakeAgentLoop(
    var behavior: suspend (LoopRequest, suspend (TurnEvent) -> Unit) -> TurnResult =
        { _, _ -> TurnResult.Completed(CompletionReason.Stop) }
) : AgentLoop {
    override suspend fun run(
        request: LoopRequest,
        onEvent: suspend (TurnEvent) -> Unit
    ): TurnResult =
        behavior(request, onEvent)
}

object StubMcpClient : McpClient {
    override suspend fun discoverTools(server: McpServer): List<McpDiscoveredTool> = emptyList()
    override suspend fun callTool(
        server: McpServer,
        toolName: String,
        argumentsJson: String,
        inputSchemaJson: String?
    ): McpCallResult =
        McpCallResult(false, emptyList())
}

class RecordingToolExecutor : ToolExecutor {
    val calls = mutableListOf<ToolCallContext>()
    var outcome: ToolCallOutcome = ToolCallOutcome.Success("ok")
    var executeError: Throwable? = null
    var executeDelayMs: Long = 0
    var onExecute: (suspend (ToolCallContext) -> Unit)? = null

    override suspend fun execute(call: ToolCallContext): ToolCallOutcome {
        calls += call
        onExecute?.invoke(call)
        if (executeDelayMs > 0) delay(executeDelayMs)
        executeError?.let { throw it }
        return outcome
    }

    override fun onInterrupt(call: ToolCallContext): ToolCallOutcome = ToolCallOutcome.Interrupted()
}

fun localTool(name: String = "tool", description: String = "desc"): ToolDescriptor =
    ToolDescriptor(name, description, null, ToolKind.Local)
