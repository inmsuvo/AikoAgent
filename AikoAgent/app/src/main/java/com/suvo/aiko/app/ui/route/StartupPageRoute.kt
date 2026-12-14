package com.suvo.aiko.app.ui.route

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.base.BaseTheme
import com.suvo.aiko.uikit.screen.ProvideAikoScreenContentForPreview
import com.suvo.aiko.app.ui.content.StartupPageContent
import com.suvo.aiko.app.ui.model.StartupAssistantUi
import com.suvo.aiko.app.ui.nav.OnboardingThemePage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun StartupPageRoute(
    startupAssistantUi: StartupAssistantUi,
    onPush: (AikoPage) -> Unit,
) {
    var isEntering by rememberSaveable { mutableStateOf(false) }

    fun enterNextPage() {
        if (isEntering) return
        isEntering = true
        onPush(OnboardingThemePage)
    }

    StartupPageContent(
        onDemoComplete = { enterNextPage() },
    )
}

@Preview(name = "Startup Demo", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
private fun StartupPageRouteNormalPreview() {
    BaseTheme(darkTheme = false, dynamicColor = false) {
        Surface {
            ProvideAikoScreenContentForPreview(topPadding = 0.dp) {
                StartupPageContent(
                    onDemoComplete = {},
                )
            }
        }
    }
}
