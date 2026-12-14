package com.suvo.aiko.app.ui.nav

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.graphics.vector.ImageVector
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.viewer.ViewerContent
import com.suvo.aiko.uikit.infra.nav.Page

sealed interface PageTitleSpec

data object NoTitle : PageTitleSpec

data class ResTitle(
    @StringRes val resId: Int,
) : PageTitleSpec

data class TextTitle(
    val value: String,
) : PageTitleSpec

data class TopBarActionSpec(
    val icon: ImageVector,
    val onClick: (() -> Unit)? = null,
    val contentDescription: String? = null,
)

enum class TitleBarMode { Pinned, Collapsible }

sealed interface AikoPage : Page {
    val titleSpec: PageTitleSpec
    val leftAction: TopBarActionSpec?
    val rightAction: TopBarActionSpec?
    val showBlurLayer: Boolean
        get() = false
    val titleMode: TitleBarMode
        get() = TitleBarMode.Pinned
    val backEnabled: Boolean
        get() = true
}

data object AikoShellPage : AikoPage {
    override val routeKey: String = "aiko-shell"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
    override val backEnabled: Boolean = false
}

data object HomePage : AikoPage {
    override val routeKey: String = "home"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
    override val backEnabled: Boolean = false
}

data class AikoBotDmPage(
    val botId: String,
    val initialPrompt: String? = null,
) : AikoPage {
    override val routeKey: String = "aiko-dm:$botId:${initialPrompt?.hashCode() ?: 0}"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data object BotsHubPage : AikoPage {
    override val routeKey: String = "bots-hub"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data class GroupChatPage(
    val groupId: String,
) : AikoPage {
    override val routeKey: String = "group-chat:$groupId"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data object TeachByDemoPage : AikoPage {
    override val routeKey: String = "teach-by-demo"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data object AikoBriefPage : AikoPage {
    override val routeKey: String = "aiko-brief"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data object AikoModelsPage : AikoPage {
    override val routeKey: String = "aiko-models"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data object AikoEnginePage : AikoPage {
    override val routeKey: String = "aiko-engine"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec? = null
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = false
}

data class VirtualDisplayPage(
    val conversationId: String,
) : AikoPage {
    override val routeKey: String = "virtual-display:$conversationId"
    override val titleSpec: PageTitleSpec = ResTitle(R.string.ui_home_menu_virtual_display)
    override val leftAction: TopBarActionSpec =
        TopBarActionSpec(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back Button")
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = true
}

data class ViewerPage(
    val content: ViewerContent,
) : AikoPage {
    override val routeKey: String = "viewer:${content.routeKey}"
    override val titleSpec: PageTitleSpec = NoTitle
    override val leftAction: TopBarActionSpec =
        TopBarActionSpec(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back Button")
    override val rightAction: TopBarActionSpec? = null
    override val showBlurLayer: Boolean = true
}
