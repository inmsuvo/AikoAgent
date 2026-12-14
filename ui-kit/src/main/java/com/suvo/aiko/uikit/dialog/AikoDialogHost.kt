package com.suvo.aiko.uikit.dialog

import androidx.compose.runtime.ProvidableCompositionLocal
import com.suvo.aiko.uikit.infra.LiquidDialogHostState
import com.suvo.aiko.uikit.infra.LocalHasActiveDialog as InfraLocalHasActiveDialog
import com.suvo.aiko.uikit.infra.LocalLiquidDialogHostState

internal typealias AikoDialogHostState = LiquidDialogHostState
internal val LocalAikoDialogHostState = LocalLiquidDialogHostState

val LocalHasActiveDialog: ProvidableCompositionLocal<Boolean> =
    InfraLocalHasActiveDialog
