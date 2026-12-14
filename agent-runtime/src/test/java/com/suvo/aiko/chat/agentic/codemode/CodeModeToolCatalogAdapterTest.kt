package com.suvo.aiko.chat.agentic.codemode

import com.suvo.aiko.okia.tooling.DefaultToolRegistry
import com.suvo.aiko.okia.tooling.ToolCallContext
import com.suvo.aiko.okia.message.ToolCallOutcome
import com.suvo.aiko.okia.tooling.ToolDescriptor
import com.suvo.aiko.okia.tooling.ToolExecutor
import com.suvo.aiko.okia.tooling.ToolKind
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeModeToolCatalogAdapterTest {

    @Test
    fun build_excludesCodemodeWriteAndEdit() {
        val executor = object : ToolExecutor {
            override suspend fun execute(call: ToolCallContext): ToolCallOutcome =
                ToolCallOutcome.Success("ok")

            override fun onInterrupt(call: ToolCallContext): ToolCallOutcome =
                ToolCallOutcome.Interrupted()
        }
        val registry = DefaultToolRegistry()
        listOf("shell", "write", "edit", "codemode").forEach { name ->
            registry.register(ToolDescriptor(name, "desc", null, ToolKind.Local), executor)
        }

        val bundle = CodeModeToolCatalogAdapter.build(registry, { false }, null)

        assertEquals(listOf("shell"), bundle.tools.map { it.name })
    }
}
