package com.suvo.aiko.uikit.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.infra.scrollbar.LiquidScrollableContainer
import com.suvo.aiko.uikit.infra.scrollbar.LiquidScrollbarState
import com.suvo.aiko.uikit.infra.scrollbar.rememberLazyListStateAdapter
import com.suvo.aiko.uikit.infra.scrollbar.rememberScrollStateAdapter

typealias AikoScrollbarState = LiquidScrollbarState

@Composable
fun rememberAikoScrollStateAdapter(
    scrollState: ScrollState,
    overscrollController: AikoOverscrollController,
): AikoScrollbarState = rememberScrollStateAdapter(
    scrollState = scrollState,
    overscrollController = overscrollController,
)

@Composable
fun rememberAikoLazyListStateAdapter(
    lazyListState: LazyListState,
    overscrollController: AikoOverscrollController,
): AikoScrollbarState = rememberLazyListStateAdapter(
    lazyListState = lazyListState,
    overscrollController = overscrollController,
)

@Composable
fun AikoScrollableContainer(
    state: AikoScrollbarState,
    overscrollController: AikoOverscrollController,
    modifier: Modifier = Modifier,
    topClearance: Dp = 0.dp,
    bottomClearance: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    when (resolvedUiStyle(UiStylePart.PageScroll)) {
        ThemeStyle.LiquidGlass -> {
            LiquidScrollableContainer(
                state = state,
                overscrollController = overscrollController,
                modifier = modifier,
                topClearance = topClearance,
                bottomClearance = bottomClearance,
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
