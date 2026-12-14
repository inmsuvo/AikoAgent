package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.nav.ViewerPage
import com.suvo.aiko.app.ui.viewer.ViewerPageContent

@Composable
internal fun ViewerPageRoute(
    page: ViewerPage,
    onBack: () -> Unit,
) {
    ViewerPageContent(
        content = page.content,
        onBack = onBack,
    )
}
