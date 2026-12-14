package com.suvo.aiko.app.ui.model

import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.AikoShellPage

data class AppLaunchDecision(
    val initialPage: AikoPage,
    val shouldStartAssistantService: Boolean,
    val languageTag: String = "",
) {
    companion object {
        fun resolve(
            startupAssistantUi: StartupAssistantUi,
            hasStoredConfig: Boolean = true,
            languageTag: String = "",
        ): AppLaunchDecision {
            return AppLaunchDecision(
                initialPage = AikoShellPage,
                shouldStartAssistantService = hasStoredConfig && startupAssistantUi != StartupAssistantUi.ChatOnly,
                languageTag = languageTag,
            )
        }
    }
}
