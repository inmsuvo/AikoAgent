package com.suvo.aiko.uikit.screen

import androidx.compose.runtime.Composable
import com.suvo.aiko.uikit.infra.LiquidScreenTitle
import com.suvo.aiko.uikit.infra.TitleDirection as InfraTitleDirection

typealias TitleDirection = InfraTitleDirection
typealias AikoTitleDirection = InfraTitleDirection
typealias AikoScreenTitle = LiquidScreenTitle

fun AikoScreenTitleText(value: String, key: Any? = null): AikoScreenTitle =
    LiquidScreenTitle.Text(value, key)

fun AikoScreenTitleContent(content: @Composable () -> Unit, key: Any? = null): AikoScreenTitle =
    LiquidScreenTitle.Content(content, key)
