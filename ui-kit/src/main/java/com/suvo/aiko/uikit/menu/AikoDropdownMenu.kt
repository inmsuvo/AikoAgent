package com.suvo.aiko.uikit.menu

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.kyant.backdrop.Backdrop
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.infra.LiquidPopover
import com.suvo.aiko.uikit.infra.LocalScreenBackdrop
import com.suvo.aiko.uikit.infra.PopoverAlignment

typealias AikoMenuAlignment = PopoverAlignment

@Composable
fun AikoDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    anchorBounds: Rect? = null,
    alignment: AikoMenuAlignment = AikoMenuAlignment.BottomEnd,
    containerColor: Color? = null,
    scrollable: Boolean = false,
    onProgressChanged: ((Float) -> Unit)? = null,
    backdrop: Backdrop? = LocalScreenBackdrop.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    when (resolvedUiStyle(UiStylePart.Menu)) {
        ThemeStyle.LiquidGlass -> {
            LiquidPopover(
                expanded = expanded,
                onDismissRequest = onDismissRequest,
                anchorBounds = anchorBounds,
                modifier = modifier,
                alignment = alignment,
                containerColor = containerColor,
                scrollable = scrollable,
                onProgressChanged = onProgressChanged,
                backdrop = backdrop,
                content = content,
            )
        }
        ThemeStyle.Material3,
        ThemeStyle.Material3Expressive -> {
            MaterialDropdownMenu(
                expanded = expanded,
                onDismissRequest = onDismissRequest,
                modifier = modifier,
                anchorBounds = anchorBounds,
                alignment = alignment,
                containerColor = containerColor,
                scrollable = scrollable,
                onProgressChanged = onProgressChanged,
                content = content,
            )
        }
    }
}
