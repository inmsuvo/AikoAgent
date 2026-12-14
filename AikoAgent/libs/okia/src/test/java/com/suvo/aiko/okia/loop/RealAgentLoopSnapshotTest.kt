package com.suvo.aiko.okia.loop

import com.suvo.aiko.okia.error.RetryPolicy
import com.suvo.aiko.okia.fake.FakeHttpEngine
import com.suvo.aiko.okia.fake.FakeProtocolMapper
import com.suvo.aiko.okia.fake.RecordingToolExecutor
import com.suvo.aiko.okia.fake.localTool
import com.suvo.aiko.okia.hooks.Hooks
import com.suvo.aiko.okia.hooks.ToolCallHolder
import com.suvo.aiko.okia.hooks.ToolResultHolder
import com.suvo.aiko.okia.message.ContentBlock
import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.message.StopReason
import com.suvo.aiko.okia.protocol.ProtocolEvent
import com.suvo.aiko.okia.protocol.RequestSnapshot
import com.suvo.aiko.okia.tooling.DefaultToolRegistry
import com.suvo.aiko.okia.transport.HttpTimeouts
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class RealAgentLoopSnapshotTest {

    @Test
    fun toolsAreReSnapshottedPerSegment() = runTest {
        val registry = DefaultToolRegistry()
        registry.register(localTool("tool-a"), RecordingToolExecutor())
        val toolB = mutableListOf<String>()
        val hooks = listOf(object : Hooks {
            override suspend fun afterToolCall(call: ToolCallHolder, result: ToolResultHolder) {
                registry.register(localTool("tool-b"), RecordingToolExecutor())
                toolB += call.name
            }
        })

        val rounds = listOf(
            listOf(
                ProtocolEvent.ToolCallReady("call-a", "tool-a", "{}"),
                ProtocolEvent.Completed(stopReason = StopReason.ToolUse)
            ),
            listOf(
                ProtocolEvent.TextDelta("done"),
                ProtocolEvent.Completed(stopReason = StopReason.Stop)
            )
        )
        val mapper = FakeProtocolMapper(rounds)

        val request = LoopRequest(
            snapshot = RequestSnapshot(
                endpoint = "https://api.test/v1",
                apiKey = "k",
                model = "m",
                systemPrompt = null,
                temperature = 0.7f,
                maxTokens = 100,
                headers = emptyMap(),
                timeouts = HttpTimeouts(1_000, 1_000, 1_000),
                // WHY: seed empty tools on initial snapshot to verify per-segment registry re-snapshotting overrides it.
                tools = emptyList()
            ),
            history = listOf(Message.User(listOf(ContentBlock.Text("hi")))),
            input = "hi",
            options = LoopOptions(),
            idleTimeoutSeconds = null,
            toolRegistry = registry,
            protocolMapper = mapper,
            hooks = hooks,
            httpEngine = FakeHttpEngine(),
            retryPolicy = RetryPolicy(),
            onCommit = {}
        )

        val result = RealAgentLoop().run(request) { }
        assertTrue(result is TurnResult.Completed)
        assertTrue(toolB == listOf("tool-a"))

        org.junit.Assert.assertEquals(2, mapper.builtSnapshots.size)
        val firstTools = mapper.builtSnapshots[0].tools.map { it.name }
        assertTrue("tool-a" in firstTools)
        assertTrue("tool-b" !in firstTools)
        val secondTools = mapper.builtSnapshots[1].tools.map { it.name }
        assertTrue("tool-a" in secondTools)
        assertTrue("tool-b" in secondTools)
    }
}