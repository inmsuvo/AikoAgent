package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.content.OnboardingPreferencesContent
import com.suvo.aiko.app.ui.model.OnboardingPreferencesEffect
import com.suvo.aiko.app.ui.model.OnboardingPreferencesIntent
import com.suvo.aiko.app.ui.model.OnboardingPreferencesViewModel
import com.suvo.aiko.app.ui.nav.AikoShellPage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun OnboardingPreferencesRoute(
    onResetTo: (AikoPage) -> Unit,
) {
    val viewModel = pageViewModel<OnboardingPreferencesViewModel>()
    val uiState by viewModel.uiStateFlow.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.sendIntent(OnboardingPreferencesIntent.Load)
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is OnboardingPreferencesEffect.ShowToast -> {
                    AikoToast.show(effect.messageRes)
                }

                OnboardingPreferencesEffect.NavigateToHome -> onResetTo(AikoShellPage)
            }
        }
    }

    OnboardingPreferencesContent(
        uiState = uiState,
        onIntent = viewModel::sendIntent,
    )
}
