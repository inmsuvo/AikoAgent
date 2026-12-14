package com.suvo.aiko.uikit.scroll

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.infra.scrollbar.LiquidOverscrollContainer
import com.suvo.aiko.uikit.infra.scrollbar.LiquidOverscrollController
import com.suvo.aiko.uikit.infra.scrollbar.rememberLiquidOverscrollController

typealias AikoOverscrollController = LiquidOverscrollController

@Composable
fun rememberAikoOverscrollController(): AikoOverscrollController =
    rememberLiquidOverscrollController()

@Composable
fun AikoOverscrollContainer(
    overscrollController: AikoOverscrollController,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    when (resolvedUiStyle(UiStylePart.PageScroll)) {
        ThemeStyle.LiquidGlass -> {
            LiquidOverscrollContainer(
                overscrollController = overscrollController,
                modifier = modifier,
                content = content,
            )
        }

        ThemeStyle.Material3,
        ThemeStyle.Material3Expressive -> {
            Box(
                modifier = modifier.fillMaxSize(),
                content = content,
            )
        }
    }
}
