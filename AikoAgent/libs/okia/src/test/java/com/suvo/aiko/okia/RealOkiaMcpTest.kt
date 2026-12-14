package com.suvo.aiko.okia

import com.suvo.aiko.okia.fake.FakeAgentLoop
import com.suvo.aiko.okia.fake.FakeProtocolMapper
import com.suvo.aiko.okia.loop.TurnResult
import com.suvo.aiko.okia.mcp.McpCallResult
import com.suvo.aiko.okia.mcp.McpClient
import com.suvo.aiko.okia.mcp.McpDiscoveredTool
import com.suvo.aiko.okia.mcp.McpDiscoveryState
import com.suvo.aiko.okia.mcp.McpServer
import com.suvo.aiko.okia.mcp.McpTransport
import com.suvo.aiko.okia.tooling.DefaultToolRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealOkiaMcpTest {

    private class FakeClient : McpClient {
        var tools: List<McpDiscoveredTool> = listOf(McpDiscoveredTool("search", "find", "{}"))
        var error: Throwable? = null
        override suspend fun discoverTools(server: McpServer): List<McpDiscoveredTool> {
            error?.let { throw it }
            return tools
        }

        override suspend fun callTool(
            server: McpServer,
            toolName: String,
            argumentsJson: String,
            inputSchemaJson: String?
        ): McpCallResult = McpCallResult(false, emptyList())
    }

    private fun deps(client: McpClient, agentLoop: FakeAgentLoop): OkiaDependencies =
        object : OkiaDependencies {
            override val agentLoop = agentLoop
            override val protocolMapper =
                FakeProtocolMapper(emptyList<com.suvo.aiko.okia.protocol.ProtocolEvent>())
            override val mcpClient = client
        }

    private fun server(name: String, enabled: Boolean = true) = McpServer(
        name = name,
        transport = McpTransport.Http("http://localhost/$name"),
        headers = emptyMap(),
        enabled = enabled
    )

    @Test
    fun refreshRegistersToolsIntoDefaultRegistryVisibleToLoop() = runTest {
        val client = FakeClient()
        var seenRegistry: com.suvo.aiko.okia.tooling.ToolRegistry? = null
        val agentLoop = FakeAgentLoop { request, _ ->
            seenRegistry = request.toolRegistry
            TurnResult.Completed(com.suvo.aiko.okia.loop.CompletionReason.Stop)
        }
        val okia = Okia.open(
            dependencies = deps(client, agentLoop),
            builder = { mcpServers = listOf(server("docs")) }
        )

        val result = okia.refreshMcpTools()

        assertEquals(listOf("docs"), result.refreshedServers)
        assertTrue(okia.config().toolRegistry == null)
        okia.send("hi") {}
        assertNotNull(seenRegistry!!.find("mcp__docs__search"))
        assertEquals(
            com.suvo.aiko.okia.tooling.ToolKind.Mcp("docs"),
            seenRegistry!!.find("mcp__docs__search")!!.descriptor.kind
        )
        okia.close()
    }

    @Test
    fun injectedRegistryReceivesMcpTools() = runTest {
        val client = FakeClient()
        val injected = DefaultToolRegistry()
        val agentLoop = FakeAgentLoop()
        val okia = Okia.open(
            dependencies = deps(client, agentLoop),
            builder = {
                mcpServers = listOf(server("docs"))
                toolRegistry = injected
            }
        )

        okia.refreshMcpTools()

        assertNotNull(injected.find("mcp__docs__search"))
        okia.close()
    }

    @Test
    fun refreshDuringActiveTurnSucceeds() = runTest {
        val gate = CompletableDeferred<Unit>()
        val agentLoop = FakeAgentLoop { _, _ ->
            gate.await()
            TurnResult.Completed(com.suvo.aiko.okia.loop.CompletionReason.Stop)
        }
        val okia = Okia.open(
            dependencies = deps(FakeClient(), agentLoop),
            builder = { mcpServers = listOf(server("docs")) }
        )
        val sendJob = launch { okia.send("hi") {} }
        runCurrent()

        okia.refreshMcpTools()

        gate.complete(Unit)
        sendJob.join()
        okia.close()
    }

    @Test
    fun snapshotIsReadableDuringActiveTurn() = runTest {
        val gate = CompletableDeferred<Unit>()
        val agentLoop = FakeAgentLoop { _, _ ->
            gate.await()
            TurnResult.Completed(com.suvo.aiko.okia.loop.CompletionReason.Stop)
        }
        val okia = Okia.open(
            dependencies = deps(FakeClient(), agentLoop),
            builder = { mcpServers = listOf(server("docs")) }
        )
        val sendJob = launch { okia.send("hi") {} }
        runCurrent()

        okia.getMcpDiscoverySnapshot()

        gate.complete(Unit)
        sendJob.join()
        okia.close()
    }

    @Test
    fun refreshFailureReflectsInSnapshot() = runTest {
        val client = FakeClient().apply { error = RuntimeException("down") }
        val okia = Okia.open(
            dependencies = deps(client, FakeAgentLoop()),
            builder = { mcpServers = listOf(server("docs")) }
        )

        val result = okia.refreshMcpTools()

        assertTrue(result.failedServers == listOf("docs"))
        val state = okia.getMcpDiscoverySnapshot().servers.getValue("docs")
        assertEquals(McpDiscoveryState.Failed, state.state)
        assertNotNull(state.errorMessage)
        okia.close()
    }

    @Test
    fun updateWithNewServersTakesEffectOnNextRefresh() = runTest {
        val client = FakeClient()
        val okia = Okia.open(
            dependencies = deps(client, FakeAgentLoop()),
            builder = { mcpServers = listOf(server("a")) }
        )

        okia.refreshMcpTools()
        assertEquals(setOf("a"), okia.getMcpDiscoverySnapshot().servers.keys)

        okia.update { mcpServers = listOf(server("a"), server("b", enabled = false)) }
        okia.refreshMcpTools()

        assertEquals(setOf("a", "b"), okia.getMcpDiscoverySnapshot().servers.keys)
        okia.close()
    }

    @Test
    fun refreshAfterCloseThrows() = runTest {
        val okia = Okia.open(
            dependencies = deps(FakeClient(), FakeAgentLoop()),
            builder = { mcpServers = listOf(server("docs")) }
        )
        okia.close()
        try {
            okia.refreshMcpTools()
            throw AssertionError("should have thrown after close")
        } catch (e: IllegalStateException) {
        }
    }
}