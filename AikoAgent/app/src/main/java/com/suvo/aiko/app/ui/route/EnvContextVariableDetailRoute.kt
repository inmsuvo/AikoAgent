package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.EnvContextVariableDetailContent
import com.suvo.aiko.app.ui.nav.EnvContextVariableDetailPage

@Composable
internal fun EnvContextVariableDetailRoute(
    page: EnvContextVariableDetailPage,
    onBack: () -> Unit,
) {
    EnvContextVariableDetailContent(
        page = page,
        onBack = onBack,
    )
}
