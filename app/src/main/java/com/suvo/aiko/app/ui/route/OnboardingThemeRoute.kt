package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.ProviderPickPage
import com.suvo.aiko.app.ui.shell.AikoAppearanceScreen

@Composable
internal fun OnboardingThemeRoute(
    onPush: (AikoPage) -> Unit,
) {
    AikoAppearanceScreen(onBack = { onPush(ProviderPickPage) })
}
