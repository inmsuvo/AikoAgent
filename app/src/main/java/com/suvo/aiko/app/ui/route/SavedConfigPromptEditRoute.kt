package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.SavedConfigPromptEditContent
import com.suvo.aiko.app.ui.nav.SavedConfigPromptEditPage

@Composable
internal fun SavedConfigPromptEditRoute(
    page: SavedConfigPromptEditPage,
    onBack: () -> Unit,
) {
    SavedConfigPromptEditContent(
        page = page,
        onBack = onBack,
    )
}
