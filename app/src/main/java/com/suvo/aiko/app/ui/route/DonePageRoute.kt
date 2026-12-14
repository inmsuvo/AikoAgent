package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.suvo.aiko.api.telemetry.Metrics
import com.suvo.aiko.api.util.runCatchingCancellable
import com.suvo.aiko.app.ui.content.DonePageContent
import com.suvo.aiko.app.ui.nav.AikoShellPage
import com.suvo.aiko.app.ui.nav.OnboardingPreferencesPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.repo.XRepo

@Composable
internal fun DonePageRoute(
    onPush: (AikoPage) -> Unit,
    onResetTo: (AikoPage) -> Unit,
) {
    // WHY: entering DonePage marks onboarding complete so cold start does not replay onboarding if the user exits before tapping Enter.
    LaunchedEffect(Unit) {
        completeOnboarding()
    }

    DonePageContent(
        onEnterHome = { onResetTo(AikoShellPage) },
        onOpenPreferences = {
            onPush(OnboardingPreferencesPage)
        },
    )
}

private suspend fun completeOnboarding() {
    if (XRepo.onboardingCompleted()) {
        return
    }
    XRepo.setOnboardingCompleted(true)
    val active = runCatchingCancellable {
        XRepo.llmConfigs.document().activeConfig()
    }.getOrNull()
    Metrics.onboardComplete(active?.provider?.lowercase()?.ifBlank { "unknown" } ?: "unknown")
}
