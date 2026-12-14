// WHY: 保护：ToolExposure.Collapsed 工具不会进入发给 LLM 的 RequestSnapshot.tools，但仍可通过 ToolRegistry 正常执行。
package com.suvo.aiko.okia.loop

import com.suvo.aiko.okia.error.RetryPolicy
import com.suvo.aiko.okia.fake.FakeHttpEngine
import com.suvo.aiko.okia.fake.FakeProtocolMapper
import com.suvo.aiko.okia.message.ContentBlock
import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.message.StopReason
import com.suvo.aiko.okia.message.ToolCallOutcome
import com.suvo.aiko.okia.protocol.ProtocolEvent
import com.suvo.aiko.okia.protocol.RequestSnapshot
import com.suvo.aiko.okia.tooling.DefaultToolRegistry
import com.suvo.aiko.okia.tooling.ToolCallContext
import com.suvo.aiko.okia.tooling.ToolDescriptor
import com.suvo.aiko.okia.tooling.ToolExecutor
import com.suvo.aiko.okia.tooling.ToolExposure
import com.suvo.aiko.okia.tooling.ToolKind
import com.suvo.aiko.okia.transport.HttpTimeouts
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RealAgentLoopExposureTest {

    @Test
    fun collapsedToolIsExcludedFromRequestToolsButStillExecutable() = runTest {
        val registry = DefaultToolRegistry()
        var executedCallName: String? = null
        val executor = object : ToolExecutor {
            override suspend fun execute(call: ToolCallContext): ToolCallOutcome {
                executedCallName = call.name
                return ToolCallOutcome.Success("ok")
            }

            override fun onInterrupt(call: ToolCallContext): ToolCallOutcome =
                ToolCallOutcome.Interrupted("interrupted")
        }
        registry.register(
            ToolDescriptor(
                name = "direct_tool",
                description = "direct",
                kind = ToolKind.Local,
                exposure = ToolExposure.Direct,
            ),
            executor,
        )
        registry.register(
            ToolDescriptor(
                name = "hidden_tool",
                description = "collapsed",
                kind = ToolKind.Local,
                exposure = ToolExposure.Collapsed,
            ),
            executor,
        )

        val mapper = FakeProtocolMapper(
            listOf(
                listOf(
                    ProtocolEvent.ToolCallReady("call-1", "hidden_tool", "{}"),
                    ProtocolEvent.Completed(stopReason = StopReason.ToolUse),
                ),
                listOf(
                    ProtocolEvent.TextDelta("done"),
                    ProtocolEvent.Completed(stopReason = StopReason.Stop),
                ),
            )
        )
        val request = LoopRequest(
            snapshot = RequestSnapshot(
                endpoint = "https://api.test/v1",
                apiKey = "test-key",
                model = "test-model",
                systemPrompt = null,
                temperature = 0.7f,
                maxTokens = 100,
                headers = emptyMap(),
                timeouts = HttpTimeouts(1_000, 1_000, 1_000),
                tools = emptyList(),
            ),
            history = listOf(Message.User(listOf(ContentBlock.Text("hi")))),
            input = "hi",
            options = LoopOptions(),
            idleTimeoutSeconds = null,
            toolRegistry = registry,
            protocolMapper = mapper,
            hooks = emptyList(),
            httpEngine = FakeHttpEngine(),
            retryPolicy = RetryPolicy(),
            onCommit = {},
        )

        RealAgentLoop().run(request) {}

        val sentToolNames = mapper.builtSnapshots.first().tools.map { it.name }
        assertEquals(listOf("direct_tool"), sentToolNames)
        assertEquals("hidden_tool", executedCallName)
    }
}
