package com.suvo.aiko.okia

import com.suvo.aiko.okia.conversation.Conversation
import com.suvo.aiko.okia.conversation.ConversationEntry
import com.suvo.aiko.okia.conversation.SessionSnapshot
import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.event.TurnEvent
import com.suvo.aiko.okia.loop.AgentLoop
import com.suvo.aiko.okia.loop.RealAgentLoop
import com.suvo.aiko.okia.loop.TurnResult
import com.suvo.aiko.okia.mcp.AutoDetectMcpClient
import com.suvo.aiko.okia.mcp.DiscoveryStreamableHttpMcpClient
import com.suvo.aiko.okia.mcp.LegacyStreamableHttpMcpClient
import com.suvo.aiko.okia.mcp.McpClient
import com.suvo.aiko.okia.mcp.McpDiscoverySnapshot
import com.suvo.aiko.okia.mcp.McpRefreshResult
import com.suvo.aiko.okia.message.ContentBlock
import com.suvo.aiko.okia.protocol.ChatProtocol
import com.suvo.aiko.okia.protocol.OpenAIChatCompletionProtocol
import com.suvo.aiko.okia.protocol.ProtocolCompatMapper
import com.suvo.aiko.okia.transport.HttpEngine
import com.suvo.aiko.okia.transport.OkHttpEngine
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface Okia {

    val conversation: StateFlow<Conversation>

    val events: SharedFlow<TurnEvent>

    suspend fun send(
        text: String,
        images: List<ContentBlock.Image> = emptyList(),
        options: TurnOptions? = null,
        onEvent: suspend (TurnEvent) -> Unit
    ): TurnResult

    suspend fun append(message: Message): ConversationEntry

    suspend fun stop(): Unit

    suspend fun rewind(entryId: String): Unit

    suspend fun export(): SessionSnapshot

    suspend fun update(block: OkiaConfig.Builder.() -> Unit): Unit

    suspend fun config(): OkiaConfig

    suspend fun refreshMcpTools(): McpRefreshResult

    suspend fun getMcpDiscoverySnapshot(): McpDiscoverySnapshot

    suspend fun close(): Unit

    companion object {

        suspend fun <P : ChatProtocol> open(
            protocol: P,
            restore: SessionSnapshot? = null,
            builder: OkiaConfig.Builder.() -> Unit
        ): Okia = assemble(protocol, restore, builder, fillDefaults = false)

        suspend fun open(
            restore: SessionSnapshot? = null,
            builder: OkiaConfig.Builder.() -> Unit
        ): Okia = assemble(OpenAIChatCompletionProtocol(), restore, builder, fillDefaults = true)

        suspend fun open(
            dependencies: OkiaDependencies,
            restore: SessionSnapshot? = null,
            builder: OkiaConfig.Builder.() -> Unit
        ): Okia {
            val config = OkiaConfig.Builder().apply(builder).build()
            return RealOkia(dependencies, restore, config)
        }

        private fun <P : ChatProtocol> assemble(
            protocol: P,
            restore: SessionSnapshot?,
            builder: OkiaConfig.Builder.() -> Unit,
            fillDefaults: Boolean
        ): Okia {
            val config = OkiaConfig.Builder().apply(builder).let { b ->
                if (fillDefaults && b.model.isBlank()) b.model = DEFAULT_MODEL
                if (b.endpoint.isBlank()) {
                    b.endpoint = protocol.defaultEndpoint ?: throw IllegalArgumentException(
                        "endpoint is required: protocol '${protocol.id}' declares no defaultEndpoint " +
                                "and builder.endpoint is empty"
                    )
                }
                b.build()
            }
            val dependencies = DefaultDependencies(
                agentLoop = RealAgentLoop(),
                protocolMapper = ProtocolCompatMapper.from(protocol),
                mcpClient = buildDefaultMcpClient(config.httpEngine ?: OkHttpEngine())
            )
            return RealOkia(dependencies, restore, config)
        }

        private const val DEFAULT_MODEL = "deepseek-v4-flash"
    }
}

internal class DefaultDependencies(
    override val agentLoop: AgentLoop,
    override val protocolMapper: ProtocolCompatMapper,
    override val mcpClient: McpClient
) : OkiaDependencies

private fun buildDefaultMcpClient(engine: HttpEngine): McpClient {
    val legacy = LegacyStreamableHttpMcpClient(engine)
    val discovery = DiscoveryStreamableHttpMcpClient(engine)
    return AutoDetectMcpClient(legacy, discovery)
}