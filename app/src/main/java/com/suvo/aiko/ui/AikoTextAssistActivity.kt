package com.suvo.aiko.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.runtime.TextSelectionInput

/**
 * System ACTION_PROCESS_TEXT entry point (F12): selecting text in any Android app shows "Ask Aiko"
 * and routes the selected text directly into Aiko Chat.
 */
class AikoTextAssistActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            ?: intent?.getStringExtra(Intent.EXTRA_TEXT)
        val selected = TextSelectionInput.parse(raw)
        if (!selected.isNullOrBlank()) {
            AikoEngine.init(applicationContext)
            AikoEngine.sendMessage("Explain or help with this selected text:\n\n$selected")
        }
        val openMain = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(openMain)
        finish()
    }
}
