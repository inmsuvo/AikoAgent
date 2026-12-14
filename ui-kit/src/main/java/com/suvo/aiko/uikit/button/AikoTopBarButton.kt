package com.suvo.aiko.uikit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.infra.ActionBarButton

@Composable
fun AikoTopBarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop? = null,
    onButtonBoundsChanged: ((Rect) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    when (resolvedUiStyle(UiStylePart.TopBarButtons)) {
        ThemeStyle.LiquidGlass -> ActionBarButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            backdrop = backdrop ?: emptyBackdrop(),
            onButtonBoundsChanged = onButtonBoundsChanged,
            content = content,
        )

        ThemeStyle.Material3, ThemeStyle.Material3Expressive -> MaterialTopBarButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            onButtonBoundsChanged = onButtonBoundsChanged,
            content = content,
        )
    }
}
