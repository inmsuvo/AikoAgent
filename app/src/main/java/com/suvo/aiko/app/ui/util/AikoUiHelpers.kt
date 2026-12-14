package com.suvo.aiko.app.ui.util

import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextStyle
import com.suvo.aiko.api.util.runCatchingCancellable
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.helper.AikoToast

val LocalMarkdownScale = compositionLocalOf { 1.0f }

internal suspend fun honestCopyToClipboard(
    text: String?,
    clipboard: Clipboard,
    hapticFeedback: HapticFeedback? = null,
    @StringRes toastRes: Int = R.string.ui_toast_copied,
): Boolean {
    if (text.isNullOrBlank()) return false
    return runCatchingCancellable {
        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
        hapticFeedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AikoToast.show(toastRes)
        true
    }.getOrDefault(false)
}

@Composable
internal fun ToolResultText(
    text: String,
    style: TextStyle,
    color: Color,
    autoScrollToEnd: Boolean = false,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(autoScrollToEnd, scrollState.maxValue) {
        if (autoScrollToEnd) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }
    Text(
        text = text,
        style = style,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
    )
}
