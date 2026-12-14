package com.suvo.aiko.app.ui.route

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.suvo.aiko.uikit.button.AikoTonalButton
import com.suvo.aiko.uikit.infra.component.SettingsDetailPageDefaults
import com.suvo.aiko.uikit.screen.aikoActionButtonBottomPadding
import com.suvo.aiko.uikit.screen.aikoScreenBottomPadding
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.content.ThemeSettingsContent
import com.suvo.aiko.app.ui.nav.ProviderPickPage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun OnboardingThemeRoute(
    onPush: (AikoPage) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        ThemeSettingsContent(
            showExistingBackupHint = true,
            onPush = onPush,
            contentBottomPadding = aikoScreenBottomPadding() +
                    SettingsDetailPageDefaults.RootVerticalSpacing +
                    SettingsDetailPageDefaults.ActionButtonReservedHeight,
        )
        AikoTonalButton(
            text = stringResource(R.string.ui_onboard_configure_next),
            onClick = { onPush(ProviderPickPage) },
            buttonHeight = SettingsDetailPageDefaults.ActionButtonReservedHeight,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = SettingsDetailPageDefaults.HorizontalPadding,
                    end = SettingsDetailPageDefaults.HorizontalPadding,
                    bottom = aikoActionButtonBottomPadding(),
                ),
        )
    }
}
