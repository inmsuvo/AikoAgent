package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.mcp.McpServerDetailContent
import com.suvo.aiko.app.ui.nav.McpServerDetailPage

@Composable
internal fun McpServerDetailRoute(
    page: McpServerDetailPage,
    onBack: () -> Unit,
) {
    McpServerDetailContent(
        page = page,
        onBack = onBack,
    )
}
