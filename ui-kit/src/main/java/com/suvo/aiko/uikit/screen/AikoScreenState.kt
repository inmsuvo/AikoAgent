package com.suvo.aiko.uikit.screen

import androidx.compose.runtime.Composable
import com.suvo.aiko.uikit.infra.LiquidScreenState
import com.suvo.aiko.uikit.infra.LiquidScreenTitle
import com.suvo.aiko.uikit.infra.rememberLiquidScreenState

typealias AikoScreenState = LiquidScreenState

@Composable
fun rememberAikoScreenState(
    title: AikoScreenTitle = LiquidScreenTitle.Text(""),
    isTitleCollapsible: Boolean = false,
    showLeftButton: Boolean = true,
    showRightButton: Boolean = true,
    showBlurLayer: Boolean = true,
    onLeftClick: (() -> Unit)? = null,
    onRightClick: (() -> Unit)? = null,
): AikoScreenState = rememberLiquidScreenState(
    title = title,
    isTitleCollapsible = isTitleCollapsible,
    showLeftButton = showLeftButton,
    showRightButton = showRightButton,
    showBlurLayer = showBlurLayer,
    onLeftClick = onLeftClick,
    onRightClick = onRightClick,
)
