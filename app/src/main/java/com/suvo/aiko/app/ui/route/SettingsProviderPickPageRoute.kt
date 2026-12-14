package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.SavedConfigDetailPage
import com.suvo.aiko.app.ui.shell.AikoProviderPickerScreen

@Composable
internal fun SettingsProviderPickPageRoute(
    onPush: (AikoPage) -> Unit,
    onBack: () -> Unit = {},
) {
    AikoProviderPickerScreen(
        onBack = onBack,
        onSelectProvider = { spec ->
            onPush(
                SavedConfigDetailPage(
                    configId = null,
                    configName = spec.brandName,
                    providerId = spec.id,
                ),
            )
        },
    )
}
