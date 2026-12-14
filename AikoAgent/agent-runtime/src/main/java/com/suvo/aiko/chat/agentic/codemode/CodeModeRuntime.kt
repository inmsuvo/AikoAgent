package com.suvo.aiko.chat.agentic.codemode

import com.suvo.aiko.codemode.CodeModeExecuteOptions
import com.suvo.aiko.codemode.CodeModeResult
import com.suvo.aiko.codemode.CodeModeSandbox
import com.suvo.aiko.codemode.CodeModeSandboxConfig
import com.suvo.aiko.codemode.CodeModeSourceError
import com.suvo.aiko.codemode.discovery.DiscoveryEngine
import com.suvo.aiko.codemode.parseCodemodeSource
import com.suvo.aiko.okia.tooling.ToolRegistry
import com.suvo.aiko.chat.agentic.AgentTenantContext
import com.suvo.aiko.chat.agentic.buildin.TextToolResult
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import java.io.File

class CodeModeRuntime(
    private val sandboxConfig: CodeModeSandboxConfig = CodeModeSandboxConfig(),
) {
    private val stateMutex = Mutex()
    private val store = linkedMapOf<String, JsonElement>()
    private val activeSandboxes = linkedSetOf<CodeModeSandbox>()

    suspend fun execute(
        rawSource: String,
        toolRegistry: ToolRegistry,
        isCustomPyTool: (String) -> Boolean,
        exportDir: File?,
    ): TextToolResult {
        val parsed = try {
            parseCodemodeSource(rawSource)
        } catch (e: CodeModeSourceError) {
            return TextToolResult.failure(
                code = "INVALID_SOURCE",
                message = e.message ?: "Invalid codemode JavaScript source.",
            )
        }

        val tenantContext = currentCoroutineContext()[AgentTenantContext]
        val bundle = CodeModeToolCatalogAdapter.build(
            toolRegistry = toolRegistry,
            isCustomPyTool = isCustomPyTool,
            tenantContext = tenantContext,
        )
        val globals = DiscoveryEngine.asDiscoveryGlobals(bundle.catalog)
        val sandbox = CodeModeSandbox(
            tools = bundle.tools,
            globals = globals,
            config = sandboxConfig,
        )
        val storeSnapshot = stateMutex.withLock {
            activeSandboxes.add(sandbox)
            store.toMap()
        }

        val result = try {
            sandbox.execute(
                code = parsed.code,
                options = CodeModeExecuteOptions(
                    timeoutMs = parsed.options.timeoutMs?.toLong(),
                    store = storeSnapshot,
                ),
            )
        } finally {
            withContext(NonCancellable) {
                stateMutex.withLock {
                    activeSandboxes.remove(sandbox)
                }
                sandbox.close()
            }
        }

        if (result is CodeModeResult.Success) {
            stateMutex.withLock {
                for (key in result.storeWrites.delete) {
                    store.remove(key)
                }
                for ((key, value) in result.storeWrites.set) {
                    store[key] = value
                }
            }
        }

        return CodeModeResultFormatter.format(
            result = result,
            maxOutputTokens = parsed.options.maxOutputTokens,
            exportDir = exportDir,
        )
    }

    suspend fun abortActive() {
        val sandboxes = stateMutex.withLock { activeSandboxes.toList() }
        for (sandbox in sandboxes) {
            sandbox.close()
        }
    }

    suspend fun reset() {
        val sandboxes = stateMutex.withLock {
            store.clear()
            activeSandboxes.toList()
        }
        for (sandbox in sandboxes) {
            sandbox.close()
        }
    }
}
