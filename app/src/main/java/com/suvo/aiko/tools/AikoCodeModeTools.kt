package com.suvo.aiko.tools

import com.suvo.aiko.codemode.CodeModeExecuteOptions
import com.suvo.aiko.codemode.CodeModeOutputItem
import com.suvo.aiko.codemode.CodeModeResult
import com.suvo.aiko.codemode.CodeModeSandbox
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import kotlinx.coroutines.runBlocking

object AikoCodeModeTools {

    fun registerAll(registry: ToolRegistry, sandbox: CodeModeSandbox) {
        registry.register(runJsTool(sandbox))
    }

    private fun runJsTool(sandbox: CodeModeSandbox): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("run_js")
            .description("Executes JavaScript inside Aiko's embedded QuickJS Code-Mode sandbox and returns stdout and the evaluated result.")
            .schema(
                """{"type":"object","properties":{
                    "code":{"type":"string","description":"JavaScript code to execute"},
                    "timeoutMs":{"type":"integer","description":"Timeout in ms (default 10000)"}
                },"required":["code"]}"""
            )
            .risk(RiskLevel.LOW)
            .timeoutMs(20_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val code = inv.str("code").trim()
            if (code.isEmpty()) return ToolResult.fail("code is required")
            val timeout = inv.num("timeoutMs", 10_000L).coerceIn(500L, 30_000L)
            val result = runBlocking {
                sandbox.execute(code, CodeModeExecuteOptions(timeoutMs = timeout))
            }
            val logs = result.output.mapNotNull { (it as? CodeModeOutputItem.Text)?.text }.joinToString("\n")
            return when (result) {
                is CodeModeResult.Success -> {
                    val out = buildString {
                        if (logs.isNotBlank()) append(logs).append("\n")
                        append("=> ").append(result.value?.toString() ?: "undefined")
                    }.trim()
                    ToolResult.ok(out)
                }
                is CodeModeResult.Failure -> {
                    val err = buildString {
                        if (logs.isNotBlank()) append(logs).append("\n")
                        append("Error (${result.error.kind.name}): ").append(result.error.message)
                    }.trim()
                    ToolResult.fail(err)
                }
            }
        }
    }
}
