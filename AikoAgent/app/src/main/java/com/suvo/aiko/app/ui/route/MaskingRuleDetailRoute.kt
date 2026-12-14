package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.MaskingRuleDetailContent
import com.suvo.aiko.app.ui.nav.MaskingRuleDetailPage

@Composable
internal fun MaskingRuleDetailRoute(
    page: MaskingRuleDetailPage,
    onBack: () -> Unit,
) {
    MaskingRuleDetailContent(
        page = page,
        onBack = onBack,
    )
}
