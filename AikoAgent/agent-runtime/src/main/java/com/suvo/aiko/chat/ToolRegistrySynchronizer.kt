package com.suvo.aiko.chat

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.okia.mcp.McpServer
import com.suvo.aiko.okia.mcp.McpTransport
import com.suvo.aiko.okia.tooling.DefaultToolRegistry
import com.suvo.aiko.okia.tooling.ToolDescriptor
import com.suvo.aiko.okia.tooling.ToolExposure
import com.suvo.aiko.okia.tooling.ToolKind
import com.suvo.aiko.okia.tooling.ToolRegistry
import com.suvo.aiko.api.AgentControl
import com.suvo.aiko.chat.agentic.LocalToolExecutor
import com.suvo.aiko.chat.agentic.buildin.BuiltinToolRegistry
import com.suvo.aiko.chat.agentic.buildin.impl.CodeModeBuiltin
import com.suvo.aiko.chat.agentic.codemode.CodeModeRuntime
import com.suvo.aiko.chat.agentic.codemode.CodeModeSessionContext

internal class ToolRegistrySynchronizer(
    private val tenantId: String = "",
    private val conversationIdProvider: (() -> String?)? = null,
    private val agentControlProvider: (() -> AgentControl?)? = null,
    private val currentTools: () -> ResolvedTools?,
) {
    companion object {
        const val LOG_TAG = "suvo_aiko_ToolRegistrySynchronizer"
        val COLLAPSED_BUILTIN_NAMES = setOf("notify", "view_image", "ssh", "py_meta_tools", "app_patch")
    }

    val toolRegistry: ToolRegistry = DefaultToolRegistry()

    val codeModeRuntime: CodeModeRuntime = CodeModeRuntime()

    val inlineCustomPyTools = mutableMapOf<String, LocalTool.Py>()

    private val localToolExecutor = LocalToolExecutor(
        currentTools = currentTools,
        inlineCustomPyTools = inlineCustomPyTools,
        onCustomPyToolWritten = { tool -> registerCustomPyToolNow(tool) },
        tenantId = tenantId,
        conversationIdProvider = conversationIdProvider,
        agentControlProvider = agentControlProvider,
        codeModeContextProvider = {
            CodeModeSessionContext(
                runtime = codeModeRuntime,
                toolRegistry = toolRegistry,
                isCustomPyTool = ::isCustomPyTool,
            )
        },
    )

    fun isCodeModeEnabled(tools: ResolvedTools? = currentTools()): Boolean {
        return tools?.builtinTools?.any { it.name == CodeModeBuiltin.NAME } == true
    }

    fun reset() {
        toolRegistry.snapshot().forEach { toolRegistry.remove(it.descriptor.wireName) }
        inlineCustomPyTools.clear()
    }

    fun syncLocalTools(tools: ResolvedTools) {
        val codeModeEnabled = isCodeModeEnabled(tools)
        toolRegistry.snapshot()
            .map { it.descriptor }
            .filter { it.kind is ToolKind.Local }
            .forEach { toolRegistry.remove(it.wireName) }
        (tools.builtinTools + tools.customPyTools).forEach { tool ->
            val inputSchemaJson = when (tool) {
                is LocalTool.Builtin -> tool.tool.inputSchemaJson
                is LocalTool.Py -> tool.inputSchemaJson
            }
            val exposure = when {
                !codeModeEnabled -> ToolExposure.Direct
                tool is LocalTool.Py -> ToolExposure.Collapsed
                tool.name == CodeModeBuiltin.NAME -> ToolExposure.ModelOnly
                tool.name in COLLAPSED_BUILTIN_NAMES -> ToolExposure.Collapsed
                else -> ToolExposure.Direct
            }
            toolRegistry.register(
                ToolDescriptor(
                    name = tool.name,
                    description = tool.description,
                    inputSchemaJson = inputSchemaJson,
                    kind = ToolKind.Local,
                    exposure = exposure,
                ),
                localToolExecutor,
            )
        }
        inlineCustomPyTools.clear()
    }

    fun syncMcpToolExposure(exposure: ToolExposure) {
        toolRegistry.snapshot()
            .filter { it.descriptor.kind is ToolKind.Mcp && it.descriptor.exposure != exposure }
            .forEach { registered ->
                toolRegistry.register(
                    registered.descriptor.copy(exposure = exposure),
                    registered.executor,
                )
            }
    }

    // WHY: registers newly written enabled custom Python tools immediately so they are callable within the same turn.
    fun registerCustomPyToolNow(tool: LocalTool.Py) {
        val exposure = if (isCodeModeEnabled()) ToolExposure.Collapsed else ToolExposure.Direct
        toolRegistry.register(
            ToolDescriptor(
                name = tool.name,
                description = tool.description,
                inputSchemaJson = tool.inputSchemaJson,
                kind = ToolKind.Local,
                exposure = exposure,
            ),
            localToolExecutor,
        )
        Logger.i(
            LOG_TAG,
            "custom py tool registered in-turn name=${tool.name}"
        )
    }

    fun isCustomPyTool(name: String): Boolean {
        return name in inlineCustomPyTools || currentTools()?.customPyTools?.any { it.name == name } == true
    }

    fun classifyToolForTelemetry(name: String): String {
        if (name in BuiltinToolRegistry.defaultNames) return name
        if (name.startsWith("mcp__") || toolRegistry.find(name)?.descriptor?.kind is ToolKind.Mcp) {
            return "mcp"
        }
        if (isCustomPyTool(name)) return "custom_py"
        return "other"
    }

    fun toOkiaMcpServers(servers: List<McpServerDefinition>): List<McpServer> {
        return servers.mapNotNull { server ->
            when (server) {
                is McpServerDefinition.Http ->
                    McpServer(
                        name = server.name,
                        transport = McpTransport.Http(server.url),
                        headers = server.headers,
                        enabled = server.enabled,
                    )
            }
        }
    }

    fun mcpServersSignature(servers: List<McpServerDefinition>): String {
        return servers
            .sortedBy { it.name }
            .joinToString(separator = "\n") { server ->
                when (server) {
                    is McpServerDefinition.Http -> {
                        val headers = server.headers
                            .mapKeys { (key, _) -> key.lowercase() }
                            .toSortedMap()
                            .entries
                            .joinToString(separator = "&") { (key, value) -> "$key=$value" }
                        "${server.name}|${server.url}|${server.enabled}|$headers"
                    }
                }
            }
    }
}
