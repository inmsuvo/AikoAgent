package com.suvo.aiko.uikit.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.infra.LiquidScreenContentContext
import com.suvo.aiko.uikit.infra.LocalLiquidScreenContentContext
import com.suvo.aiko.uikit.infra.ProvideLiquidScreenContentForPreview
import com.suvo.aiko.uikit.infra.ReportTitleBarCollapsed as InfraReportTitleBarCollapsed
import com.suvo.aiko.uikit.infra.liquidScreenActionButtonBottomPadding
import com.suvo.aiko.uikit.infra.liquidScreenBottomPadding
import com.suvo.aiko.uikit.infra.liquidScreenTopPadding

typealias AikoScreenContentContext = LiquidScreenContentContext

val LocalAikoScreenContentContext: ProvidableCompositionLocal<AikoScreenContentContext> =
    LocalLiquidScreenContentContext

@Composable
fun aikoScreenTopPadding(extra: Dp = 0.dp): Dp =
    liquidScreenTopPadding(extra)

@Composable
fun aikoScreenBottomPadding(extra: Dp = 0.dp): Dp =
    liquidScreenBottomPadding(extra)

@Composable
fun aikoActionButtonBottomPadding(extra: Dp = 0.dp): Dp =
    liquidScreenActionButtonBottomPadding(extra)

@Composable
fun ProvideAikoScreenContentForPreview(
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    actionButtonBottomPadding: Dp = 24.dp,
    isTitleCollapsible: Boolean = true,
    content: @Composable () -> Unit,
) = ProvideLiquidScreenContentForPreview(
    topPadding = topPadding,
    bottomPadding = bottomPadding,
    actionButtonBottomPadding = actionButtonBottomPadding,
    isTitleCollapsible = isTitleCollapsible,
    content = content,
)

@Composable
fun ReportTitleBarCollapsed(
    isCollapsed: () -> Boolean,
) = InfraReportTitleBarCollapsed(isCollapsed)
