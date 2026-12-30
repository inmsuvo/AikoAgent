package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.offline.AikoOfflineModelManager
import com.suvo.aiko.offline.AikoOfflineVoiceCapture
import com.suvo.aiko.remote.AikoRemoteViewController
import com.suvo.aiko.remote.FloatingBallMode
import com.suvo.aiko.xposed.AikoDynamicHookStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

object AikoAdvancedSubsystemTools {

    fun registerAll(registry: ToolRegistry, ctx: Context) {
        val appCtx = ctx.applicationContext
        registry.register(xposedHookBundlesTool(appCtx))
        registry.register(remoteViewControlTool())
        registry.register(offlineModelsTool(appCtx))
        registry.register(voiceCaptureStatusTool(appCtx))
    }

    private fun xposedHookBundlesTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("xposed_hook_bundles")
            .description("Lists, toggles, or removes dynamic Xposed DEX hook bundles and inspects recent hook events.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","enum":["list","enable","disable","remove","events"]},
                    "id":{"type":"string"}
                }}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val action = inv.args.optString("action", "list").lowercase()
            val id = inv.args.optString("id", "").trim()
            return when (action) {
                "enable" -> if (AikoDynamicHookStore.setEnabled(ctx, id, true)) ToolResult.ok("Enabled hook bundle $id") else ToolResult.fail("Bundle not found: $id")
                "disable" -> if (AikoDynamicHookStore.setEnabled(ctx, id, false)) ToolResult.ok("Disabled hook bundle $id") else ToolResult.fail("Bundle not found: $id")
                "remove" -> if (AikoDynamicHookStore.removeBundle(ctx, id)) ToolResult.ok("Removed hook bundle $id") else ToolResult.fail("Bundle not found: $id")
                "events" -> {
                    val events = AikoDynamicHookStore.recentEvents(ctx, 25)
                    ToolResult.ok("Recent hook events: ${events.size}")
                }
                else -> {
                    val arr = JSONArray()
                    for (b in AikoDynamicHookStore.listBundles(ctx)) {
                        arr.put(
                            JSONObject()
                                .put("id", b.id)
                                .put("pkg", b.targetPackage)
                                .put("entry", b.entryClass)
                                .put("enabled", b.enabled)
                        )
                    }
                    ToolResult.ok(arr.toString())
                }
            }
        }
    }

    private fun remoteViewControlTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("remote_view_control")
            .description("Controls the Remote View floating ball state (hidden, collapsed, expanded) and active display binding.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","enum":["status","hide","collapse","expand","toggle_dock"]}
                }}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            when (inv.args.optString("action", "status").lowercase()) {
                "hide" -> AikoRemoteViewController.setMode(FloatingBallMode.HIDDEN)
                "collapse" -> AikoRemoteViewController.setMode(FloatingBallMode.COLLAPSED)
                "expand" -> AikoRemoteViewController.setMode(FloatingBallMode.EXPANDED)
                "toggle_dock" -> AikoRemoteViewController.toggleDockSide()
            }
            val st = AikoRemoteViewController.state.value
            return ToolResult.ok("mode=${st.mode}, display=${st.activeDisplayId}, dockedRight=${st.dockedRight}, status=${st.statusText}")
        }
    }

    private fun offlineModelsTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("offline_models")
            .description("Lists, downloads, hashes, or deletes local offline LLM, Whisper STT, and Vosk wake models.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","enum":["list","download","sha256","delete"]},
                    "model_id":{"type":"string"}
                }}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val action = inv.args.optString("action", "list").lowercase()
            val id = inv.args.optString("model_id", "").trim()
            return when (action) {
                "download" -> runBlocking { AikoOfflineModelManager.download(ctx, id) }.fold(
                    onSuccess = { st -> ToolResult.ok("Downloaded ${st.spec.name} (${st.sizeBytes} bytes)") },
                    onFailure = { e -> ToolResult.fail("Download failed: ${e.message}") }
                )
                "sha256" -> runBlocking { AikoOfflineModelManager.sha256(ctx, id) }.fold(
                    onSuccess = { h -> ToolResult.ok("sha256=$h") },
                    onFailure = { e -> ToolResult.fail("Hash failed: ${e.message}") }
                )
                "delete" -> if (AikoOfflineModelManager.delete(ctx, id)) ToolResult.ok("Deleted $id") else ToolResult.fail("Model not found: $id")
                else -> {
                    val arr = JSONArray()
                    for (st in AikoOfflineModelManager.listStates(ctx)) {
                        arr.put(
                            JSONObject()
                                .put("id", st.spec.id)
                                .put("name", st.spec.name)
                                .put("kind", st.spec.kind.name)
                                .put("installed", st.installed)
                                .put("sizeBytes", st.sizeBytes)
                        )
                    }
                    ToolResult.ok(arr.toString())
                }
            }
        }
    }

    private fun voiceCaptureStatusTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("voice_capture_status")
            .description("Checks microphone permission and lists saved 16kHz offline WAV voice captures.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val perm = AikoOfflineVoiceCapture.hasMicPermission(ctx)
            val clips = AikoOfflineVoiceCapture.listCaptures(ctx)
            return ToolResult.ok("micPermission=$perm, savedWavClips=${clips.size}")
        }
    }
}
