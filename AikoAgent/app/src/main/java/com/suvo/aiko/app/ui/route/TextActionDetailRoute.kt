package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.TextActionsDetailContent
import com.suvo.aiko.app.ui.nav.TextActionDetailPage

@Composable
internal fun TextActionDetailRoute(
    page: TextActionDetailPage,
    onBack: () -> Unit,
) {
    TextActionsDetailContent(
        page = page,
        onBack = onBack,
    )
}
