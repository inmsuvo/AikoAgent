package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.QuickPromptDetailContent
import com.suvo.aiko.app.ui.nav.QuickPromptDetailPage

@Composable
internal fun QuickPromptDetailRoute(
    page: QuickPromptDetailPage,
    onBack: () -> Unit,
) {
    QuickPromptDetailContent(
        page = page,
        onBack = onBack,
    )
}
