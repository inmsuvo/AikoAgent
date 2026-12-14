package com.suvo.aiko.app.telemetry

import com.suvo.aiko.app.ui.nav.AikoEnginePage
import com.suvo.aiko.app.ui.nav.AikoModelsPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.AikoShellPage
import com.suvo.aiko.app.ui.nav.BotsHubPage
import com.suvo.aiko.app.ui.nav.AikoBriefPage
import com.suvo.aiko.app.ui.nav.AikoBotDmPage
import com.suvo.aiko.app.ui.nav.GroupChatPage
import com.suvo.aiko.app.ui.nav.HomePage
import com.suvo.aiko.app.ui.nav.TeachByDemoPage
import com.suvo.aiko.app.ui.nav.ViewerPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage

internal fun AikoPage.toTelemetryName(): String = when (this) {
    AikoShellPage -> "AikoShellPage"
    HomePage -> "HomePage"
    is AikoBotDmPage -> "AikoBotDmPage"
    BotsHubPage -> "BotsHubPage"
    is GroupChatPage -> "GroupChatPage"
    TeachByDemoPage -> "TeachByDemoPage"
    AikoBriefPage -> "AikoBriefPage"
    AikoModelsPage -> "AikoModelsPage"
    AikoEnginePage -> "AikoEnginePage"
    is VirtualDisplayPage -> "VirtualDisplayPage"
    is ViewerPage -> "ViewerPage"
}
