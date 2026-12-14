package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.BuiltinToolGroupDetailContent
import com.suvo.aiko.app.ui.nav.BuiltinToolGroupDetailPage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun BuiltinToolGroupDetailRoute(
    page: BuiltinToolGroupDetailPage,
    onBack: () -> Unit,
    onPush: (AikoPage) -> Unit,
) {
    BuiltinToolGroupDetailContent(
        page = page,
        onBack = onBack,
        onPush = onPush,
    )
}
