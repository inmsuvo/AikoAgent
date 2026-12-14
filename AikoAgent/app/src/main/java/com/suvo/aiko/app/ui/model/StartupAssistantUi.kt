package com.suvo.aiko.app.ui.model

import com.suvo.aiko.xposed.api.util.OsFamily

sealed interface StartupAssistantUi {

    data object Breeno : StartupAssistantUi
    data object XiaoAi : StartupAssistantUi
    data object ChatOnly : StartupAssistantUi

    companion object {
        fun fromOsFamily(osFamily: OsFamily): StartupAssistantUi {
            return when (osFamily) {
                OsFamily.ColorOS -> Breeno
                OsFamily.HyperOS -> XiaoAi
                OsFamily.Unknown -> ChatOnly
            }
        }
    }
}
