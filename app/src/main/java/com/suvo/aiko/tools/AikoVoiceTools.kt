package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.core.audio.SpeakableText
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.data.Settings
import com.suvo.aiko.voice.AudioPlayback
import com.suvo.aiko.voice.SystemTtsEngine

object AikoVoiceTools {

    fun registerAll(registry: ToolRegistry, ctx: Context, settings: Settings) {
        registry.register(speakTextTool(ctx, settings))
    }

    private fun speakTextTool(ctx: Context, settings: Settings): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("speak_text")
            .description("Speaks text out loud on the phone using Android system TTS.")
            .schema(
                """{"type":"object","properties":{
                    "text":{"type":"string","description":"Text to speak aloud"}
                },"required":["text"]}"""
            )
            .risk(RiskLevel.LOW)
            .timeoutMs(30_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val raw = inv.str("text").trim()
            if (raw.isEmpty()) return ToolResult.fail("text is required")
            val clean = SpeakableText.speakable(raw).ifBlank { raw }
            val tts = SystemTtsEngine(ctx, settings)
            return try {
                val pcm = tts.synthesize(clean, inv.cancel)
                AudioPlayback().play(pcm, null, inv.cancel, null)
                ToolResult.ok("Spoke ${clean.length} characters.")
            } finally {
                tts.close()
            }
        }
    }
}
