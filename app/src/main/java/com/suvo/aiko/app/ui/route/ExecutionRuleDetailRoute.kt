package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.ExecutionRuleDetailContent
import com.suvo.aiko.app.ui.nav.ExecutionRuleDetailPage

@Composable
internal fun ExecutionRuleDetailRoute(
    page: ExecutionRuleDetailPage,
    onBack: () -> Unit,
) {
    ExecutionRuleDetailContent(
        page = page,
        onBack = onBack,
    )
}
