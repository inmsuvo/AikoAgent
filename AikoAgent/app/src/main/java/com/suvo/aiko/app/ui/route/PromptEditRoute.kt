package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.content.PromptEditContent

@Composable
internal fun PromptEditRoute(
    onBack: () -> Unit,
) {
    PromptEditContent(
        onBack = onBack,
    )
}
