package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.SkillDetailContent
import com.suvo.aiko.app.ui.nav.SkillDetailPage

@Composable
internal fun SkillDetailRoute(
    page: SkillDetailPage,
    onBack: () -> Unit,
) {
    SkillDetailContent(
        page = page,
        onBack = onBack,
    )
}
