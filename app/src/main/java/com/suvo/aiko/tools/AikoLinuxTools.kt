package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.linux.AikoBridgeController
import com.suvo.aiko.linux.AikoLinuxBootstrap
import com.suvo.aiko.linux.AikoX11Manager
import kotlinx.coroutines.runBlocking

object AikoLinuxTools {

    fun registerAll(registry: ToolRegistry, ctx: Context) {
        val appCtx = ctx.applicationContext
        registry.register(linuxRootfsStatusTool(appCtx))
        registry.register(bridgeControlTool(appCtx))
        registry.register(x11SessionTool(appCtx))
    }

    private fun linuxRootfsStatusTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("linux_rootfs_status")
            .description("Inspects or installs the in-app Alpine Linux minirootfs environment.")
            .schema(
                """{"type":"object","properties":{"action":{"type":"string","enum":["status","install","remove"]}}}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val action = inv.args.optString("action", "status").lowercase()
            return when (action) {
                "install" -> {
                    val res = runBlocking { AikoLinuxBootstrap.install(ctx) }
                    res.fold(
                        onSuccess = { st -> ToolResult.ok("Alpine ${st.release} (${st.arch}) installed at ${st.rootPath} (${st.fileCount} files)") },
                        onFailure = { e -> ToolResult.fail("Rootfs install failed: ${e.message}") }
                    )
                }
                "remove" -> {
                    val ok = runBlocking { AikoLinuxBootstrap.remove(ctx) }
                    if (ok) ToolResult.ok("Alpine rootfs removed") else ToolResult.fail("Failed to remove rootfs")
                }
                else -> {
                    val st = AikoLinuxBootstrap.inspect(ctx)
                    ToolResult.ok("installed=${st.installed}, release=${st.release}, arch=${st.arch}, files=${st.fileCount}, path=${st.rootPath}")
                }
            }
        }
    }

    private fun bridgeControlTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("bridge_control")
            .description("Starts, stops, checks status, or executes a command via the native Go aiko_bridge daemon.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","enum":["status","start","stop","exec"]},
                    "command":{"type":"string"}
                }}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val action = inv.args.optString("action", "status").lowercase()
            return when (action) {
                "start" -> runBlocking { AikoBridgeController.start(ctx) }.fold(
                    onSuccess = { st -> ToolResult.ok("Bridge running=${st.running} port=${st.port} health=${st.healthJson}") },
                    onFailure = { e -> ToolResult.fail("Bridge start failed: ${e.message}") }
                )
                "stop" -> {
                    val st = runBlocking { AikoBridgeController.stop(ctx) }
                    ToolResult.ok("Bridge stopped (running=${st.running})")
                }
                "exec" -> {
                    val cmd = inv.args.optString("command", "").trim()
                    if (cmd.isEmpty()) return ToolResult.fail("command is required")
                    runBlocking { AikoBridgeController.execViaBridge(cmd) }.fold(
                        onSuccess = { json -> ToolResult.ok(json.toString()) },
                        onFailure = { e -> ToolResult.fail("Bridge exec failed: ${e.message}") }
                    )
                }
                else -> {
                    val st = runBlocking { AikoBridgeController.status(ctx) }
                    ToolResult.ok("binaryExists=${st.binaryExists}, running=${st.running}, port=${st.port}, health=${st.healthJson}")
                }
            }
        }
    }

    private fun x11SessionTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("x11_session")
            .description("Inspects, starts, or stops the local X11 display environment.")
            .schema(
                """{"type":"object","properties":{"action":{"type":"string","enum":["status","start","stop"]}}}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val action = inv.args.optString("action", "status").lowercase()
            return when (action) {
                "start" -> runBlocking { AikoX11Manager.startSession(ctx) }.fold(
                    onSuccess = { st -> ToolResult.ok("X11 display=${st.display}, running=${st.processRunning}, socket=${st.socketDetected}, tcp6000=${st.tcp6000Listening}") },
                    onFailure = { e -> ToolResult.fail("X11 start failed: ${e.message}") }
                )
                "stop" -> {
                    val st = runBlocking { AikoX11Manager.stopSession(ctx) }
                    ToolResult.ok("X11 stopped (running=${st.processRunning})")
                }
                else -> {
                    val st = runBlocking { AikoX11Manager.inspect(ctx) }
                    ToolResult.ok("display=${st.display}, running=${st.processRunning}, socket=${st.socketDetected}, tcp6000=${st.tcp6000Listening}, script=${st.launcherScript}")
                }
            }
        }
    }
}
