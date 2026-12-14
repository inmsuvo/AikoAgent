package com.suvo.aiko.app.ui

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.bots.BotsHubScreen
import com.suvo.aiko.app.ui.bots.AikoBotDmScreen
import com.suvo.aiko.app.ui.bots.GroupChatScreen
import com.suvo.aiko.app.ui.bots.TeachByDemoScreen
import com.suvo.aiko.app.ui.brief.AikoBriefScreen
import com.suvo.aiko.app.ui.model.StartupAssistantUi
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
import com.suvo.aiko.app.ui.route.HomePageRoute
import com.suvo.aiko.app.ui.route.ViewerPageRoute
import com.suvo.aiko.app.ui.route.VirtualDisplayPageRoute
import com.suvo.aiko.app.ui.shell.AikoEngineScreen
import com.suvo.aiko.app.ui.shell.AikoModelsScreen
import com.suvo.aiko.app.ui.shell.AikoShellScreen
import com.suvo.aiko.app.ui.shell.AikoTheme
import com.suvo.aiko.uikit.infra.nav.NavigationEntry

@Composable
fun AikoPageContent(
    entry: NavigationEntry<AikoPage>,
    startupAssistantUi: StartupAssistantUi,
    isTopPage: Boolean = true,
    onPush: (AikoPage) -> Unit,
    onPushFromLeft: (AikoPage) -> Unit,
    onPop: () -> Unit,
    onPopMultiple: (Int) -> Unit,
    onPopToRight: () -> Unit,
    onResetTo: (AikoPage) -> Unit,
    selectedConversationId: String?,
    onConversationSelected: (String) -> Unit,
    onConversationSelectionConsumed: (String) -> Unit,
    activeConversationId: String?,
    onActiveConversationChanged: (String?) -> Unit,
    onCurrentConversationDeleted: suspend (String) -> Unit,
) {
    val vdConvId = activeConversationId ?: "aiko_vd_session"

    when (val page = entry.page) {
        HomePage -> HomePageRoute(
            isCurrentPage = isTopPage,
            onPush = onPush,
            onPushFromLeft = onPushFromLeft,
            selectedConversationId = selectedConversationId,
            onConversationSelectionConsumed = onConversationSelectionConsumed,
            onActiveConversationChanged = onActiveConversationChanged,
        )

        AikoShellPage -> AikoShellScreen(
            activeConversationId = activeConversationId,
            onOpenBotDm = { bot, prompt -> onPush(AikoBotDmPage(bot.id, initialPrompt = prompt)) },
            onOpenGroup = { groupId -> onPush(GroupChatPage(groupId)) },
            onOpenTeachByDemo = { onPush(TeachByDemoPage) },
            onOpenVirtualDisplayPicker = { convId -> onPush(VirtualDisplayPage(convId)) },
            onOpenModelConfig = { onPush(AikoModelsPage) },
            onOpenAdvancedSettings = { onPush(AikoEnginePage) },
        )

        is AikoBotDmPage -> AikoBotDmScreen(
            botId = page.botId,
            initialPrompt = page.initialPrompt,
            onBack = onPop,
            onOpenVirtualDisplay = { onPush(VirtualDisplayPage(vdConvId)) },
        )

        BotsHubPage -> AikoTheme {
            BotsHubScreen(
                onBack = onPop,
                onOpenBotDm = { bot -> onPush(AikoBotDmPage(bot.id)) },
                onOpenGroup = { groupId -> onPush(GroupChatPage(groupId)) },
                onOpenTeachByDemo = { onPush(TeachByDemoPage) },
            )
        }

        is GroupChatPage -> AikoTheme {
            GroupChatScreen(
                groupId = page.groupId,
                onBack = onPop,
            )
        }

        TeachByDemoPage -> AikoTheme {
            TeachByDemoScreen(
                onBack = onPop,
                onRunPlaybook = { prompt ->
                    onPush(AikoBotDmPage("aiko_operator", initialPrompt = prompt))
                },
            )
        }

        AikoBriefPage -> AikoTheme {
            AikoBriefScreen(
                onBack = onPop,
            )
        }

        AikoModelsPage -> AikoModelsScreen(
            onBack = onPop,
        )

        AikoEnginePage -> AikoEngineScreen(
            onBack = onPop,
            onOpenModels = { onPush(AikoModelsPage) },
            onOpenVirtualDisplay = { onPush(VirtualDisplayPage(vdConvId)) },
            onOpenTeachByDemo = { onPush(TeachByDemoPage) },
        )

        is VirtualDisplayPage -> VirtualDisplayPageRoute(
            page = page,
            onBack = onPop,
        )

        is ViewerPage -> ViewerPageRoute(
            page = page,
            onBack = onPop,
        )
    }
}
