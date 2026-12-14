package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.TakeoverRuleDetailContent
import com.suvo.aiko.app.ui.nav.TakeoverRuleDetailPage

@Composable
internal fun TakeoverRuleDetailRoute(
    page: TakeoverRuleDetailPage,
    onBack: () -> Unit,
) {
    TakeoverRuleDetailContent(
        page = page,
        onBack = onBack,
    )
}
