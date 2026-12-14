package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.shell.AikoAppearanceScreen

@Composable
internal fun MarkdownScalePageRoute(
    onBack: () -> Unit = {},
) {
    AikoAppearanceScreen(onBack = onBack)
}
