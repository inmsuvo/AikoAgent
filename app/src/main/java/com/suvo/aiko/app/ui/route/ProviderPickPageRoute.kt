package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.ConfigurePage
import com.suvo.aiko.app.ui.nav.TextTitle
import com.suvo.aiko.app.ui.shell.AikoProviderPickerScreen

@Composable
internal fun ProviderPickPageRoute(
    onPush: (AikoPage) -> Unit,
    onBack: () -> Unit = {},
) {
    AikoProviderPickerScreen(
        onBack = onBack,
        onSelectProvider = { spec ->
            onPush(
                ConfigurePage(
                    providerId = spec.id,
                    explicitTitleSpec = TextTitle(spec.brandName),
                ),
            )
        },
    )
}
