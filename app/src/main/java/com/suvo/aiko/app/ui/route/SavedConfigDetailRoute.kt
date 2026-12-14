package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.SavedConfigDetailContent
import com.suvo.aiko.app.ui.nav.SavedConfigDetailPage
import com.suvo.aiko.app.ui.nav.SavedConfigPromptEditPage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun SavedConfigDetailRoute(
    page: SavedConfigDetailPage,
    onBack: () -> Unit,
    onPopMultiple: (Int) -> Unit,
    onPush: (AikoPage) -> Unit,
) {
    SavedConfigDetailContent(
        page = page,
        onBack = onBack,
        onOpenPromptEdit = {
            onPush(
                SavedConfigPromptEditPage(
                    configId = page.configId,
                    providerId = page.providerId,
                )
            )
        },
        // WHY: pop 2 routes on create-save to skip provider selection and return directly to Model Configuration.
        onSaveCompleted = {
            if (page.isCreating) onPopMultiple(2) else onBack()
        },
    )
}
