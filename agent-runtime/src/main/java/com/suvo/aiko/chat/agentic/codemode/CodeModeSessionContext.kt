package com.suvo.aiko.chat.agentic.codemode

import com.suvo.aiko.okia.tooling.ToolRegistry
import kotlin.coroutines.CoroutineContext

class CodeModeSessionContext(
    val runtime: CodeModeRuntime,
    val toolRegistry: ToolRegistry,
    val isCustomPyTool: (String) -> Boolean,
) : CoroutineContext.Element {
    override val key: CoroutineContext.Key<CodeModeSessionContext> get() = Key

    companion object Key : CoroutineContext.Key<CodeModeSessionContext>
}
