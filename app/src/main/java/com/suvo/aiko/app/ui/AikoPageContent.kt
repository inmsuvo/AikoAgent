package com.suvo.aiko.app.ui

import androidx.compose.runtime.Composable
import com.suvo.aiko.uikit.infra.nav.NavigationEntry
import com.suvo.aiko.app.ui.content.CustomPyToolDetailContent
import com.suvo.aiko.app.ui.content.CustomPyToolsSettingsContent
import com.suvo.aiko.app.ui.model.StartupAssistantUi
import com.suvo.aiko.app.ui.nav.BuiltinToolGroupDetailPage
import com.suvo.aiko.app.ui.nav.ConfigurePage
import com.suvo.aiko.app.ui.nav.ConversationHistoryPage
import com.suvo.aiko.app.ui.nav.CustomPyToolDetailPage
import com.suvo.aiko.app.ui.nav.CustomPyToolsPage
import com.suvo.aiko.app.ui.nav.DonePage
import com.suvo.aiko.app.ui.nav.EnvContextVariableDetailPage
import com.suvo.aiko.app.ui.nav.ExecutionRuleDetailPage
import com.suvo.aiko.app.ui.nav.FloatingBallSettingsPage
import com.suvo.aiko.app.ui.nav.MaskingRuleDetailPage
import com.suvo.aiko.app.ui.nav.HomePage
import com.suvo.aiko.app.ui.nav.MarkdownScalePage
import com.suvo.aiko.app.ui.nav.ThemeStylesPage
import com.suvo.aiko.app.ui.nav.McpServerDetailPage
import com.suvo.aiko.app.ui.nav.OnboardingPreferencesPage
import com.suvo.aiko.app.ui.nav.OnboardingThemePage
import com.suvo.aiko.app.ui.nav.PromptEditPage
import com.suvo.aiko.app.ui.nav.ProviderPickPage
import com.suvo.aiko.app.ui.nav.QuickPromptDetailPage
import com.suvo.aiko.app.ui.nav.SavedConfigDetailPage
import com.suvo.aiko.app.ui.nav.SavedConfigPromptEditPage
import com.suvo.aiko.app.ui.nav.SettingsDetailPage
import com.suvo.aiko.app.ui.nav.SettingsHomePage
import com.suvo.aiko.app.ui.nav.SettingsProviderPickPage
import com.suvo.aiko.app.ui.nav.SkillDetailPage
import com.suvo.aiko.app.ui.nav.StartupPage
import com.suvo.aiko.app.ui.nav.TakeoverRuleDetailPage
import com.suvo.aiko.app.ui.nav.TextActionDetailPage
import com.suvo.aiko.app.ui.nav.ViewerPage
import com.suvo.aiko.app.ui.bots.BotsHubScreen
import com.suvo.aiko.app.ui.bots.GrokBotDmScreen
import com.suvo.aiko.app.ui.bots.GroupChatScreen
import com.suvo.aiko.app.ui.nav.GrokBotDmPage
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup
import com.suvo.aiko.app.ui.shell.AikoTheme
import com.suvo.aiko.app.ui.bots.TeachByDemoScreen
import com.suvo.aiko.app.ui.duet.DuetHubScreen
import com.suvo.aiko.app.ui.nav.AikoShellPage
import com.suvo.aiko.app.ui.nav.DuetHubPage
import com.suvo.aiko.app.ui.shell.AikoShellScreen
import com.suvo.aiko.app.ui.nav.BotsHubPage
import com.suvo.aiko.app.ui.nav.GroupChatPage
import com.suvo.aiko.app.ui.nav.TeachByDemoPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.route.BuiltinToolGroupDetailRoute
import com.suvo.aiko.app.ui.route.ConfigurePageRoute
import com.suvo.aiko.app.ui.route.ConversationHistoryPageRoute
import com.suvo.aiko.app.ui.route.DonePageRoute
import com.suvo.aiko.app.ui.route.EnvContextVariableDetailRoute
import com.suvo.aiko.app.ui.route.ExecutionRuleDetailRoute
import com.suvo.aiko.app.ui.route.FloatingBallSettingsPageRoute
import com.suvo.aiko.app.ui.route.MaskingRuleDetailRoute
import com.suvo.aiko.app.ui.route.HomePageRoute
import com.suvo.aiko.app.ui.route.MarkdownScalePageRoute
import com.suvo.aiko.app.ui.route.ThemeStylesPageRoute
import com.suvo.aiko.app.ui.route.McpServerDetailRoute
import com.suvo.aiko.app.ui.route.OnboardingPreferencesRoute
import com.suvo.aiko.app.ui.route.OnboardingThemeRoute
import com.suvo.aiko.app.ui.route.PromptEditRoute
import com.suvo.aiko.app.ui.route.ProviderPickPageRoute
import com.suvo.aiko.app.ui.route.QuickPromptDetailRoute
import com.suvo.aiko.app.ui.route.SavedConfigDetailRoute
import com.suvo.aiko.app.ui.route.SavedConfigPromptEditRoute
import com.suvo.aiko.app.ui.route.SettingsDetailPageRoute
import com.suvo.aiko.app.ui.route.SettingsHomePageRoute
import com.suvo.aiko.app.ui.route.SettingsProviderPickPageRoute
import com.suvo.aiko.app.ui.route.SkillDetailRoute
import com.suvo.aiko.app.ui.route.StartupPageRoute
import com.suvo.aiko.app.ui.route.TakeoverRuleDetailRoute
import com.suvo.aiko.app.ui.route.TextActionDetailRoute
import com.suvo.aiko.app.ui.route.ViewerPageRoute
import com.suvo.aiko.app.ui.route.VirtualDisplayPageRoute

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
    when (val page = entry.page) {
        StartupPage -> StartupPageRoute(
            startupAssistantUi = startupAssistantUi,
            onPush = onPush,
        )

        OnboardingThemePage -> OnboardingThemeRoute(
            onPush = onPush,
        )

        ProviderPickPage -> ProviderPickPageRoute(
            onPush = onPush,
            onBack = onPop,
        )

        SettingsProviderPickPage -> SettingsProviderPickPageRoute(
            onPush = onPush,
            onBack = onPop,
        )

        is ConfigurePage -> ConfigurePageRoute(
            page = page,
            onPush = onPush,
        )

        is SavedConfigDetailPage -> SavedConfigDetailRoute(
            page = page,
            onBack = onPop,
            onPopMultiple = onPopMultiple,
            onPush = onPush,
        )

        DonePage -> DonePageRoute(
            onPush = onPush,
            onResetTo = onResetTo,
        )

        OnboardingPreferencesPage -> OnboardingPreferencesRoute(
            onResetTo = onResetTo,
        )

        HomePage -> HomePageRoute(
            isCurrentPage = isTopPage,
            onPush = onPush,
            onPushFromLeft = onPushFromLeft,
            selectedConversationId = selectedConversationId,
            onConversationSelectionConsumed = onConversationSelectionConsumed,
            onActiveConversationChanged = onActiveConversationChanged,
        )

        ConversationHistoryPage -> ConversationHistoryPageRoute(
            activeConversationId = activeConversationId,
            onBack = onPopToRight,
            onConversationSelected = { id ->
                onConversationSelected(id)
                onPopToRight()
            },
            onCurrentConversationDeleted = onCurrentConversationDeleted,
        )

        SettingsHomePage -> SettingsHomePageRoute(
            onPush = onPush,
            onBack = onPop,
        )

        is SettingsDetailPage -> SettingsDetailPageRoute(
            page = page,
            onPush = onPush,
            onBack = onPop,
        )

        PromptEditPage -> PromptEditRoute(
            onBack = onPop,
        )

        is EnvContextVariableDetailPage -> EnvContextVariableDetailRoute(
            page = page,
            onBack = onPop,
        )

        is SavedConfigPromptEditPage -> SavedConfigPromptEditRoute(
            page = page,
            onBack = onPop,
        )

        is McpServerDetailPage -> McpServerDetailRoute(
            page = page,
            onBack = onPop,
        )

        is QuickPromptDetailPage -> QuickPromptDetailRoute(
            page = page,
            onBack = onPop,
        )

        is TextActionDetailPage -> TextActionDetailRoute(
            page = page,
            onBack = onPop,
        )

        is ExecutionRuleDetailPage -> ExecutionRuleDetailRoute(
            page = page,
            onBack = onPop,
        )

        is TakeoverRuleDetailPage -> TakeoverRuleDetailRoute(
            page = page,
            onBack = onPop,
        )

        is MaskingRuleDetailPage -> MaskingRuleDetailRoute(
            page = page,
            onBack = onPop,
        )

        is SkillDetailPage -> SkillDetailRoute(
            page = page,
            onBack = onPop,
        )

        is CustomPyToolDetailPage -> CustomPyToolDetailContent(
            page = page,
            onBack = onPop,
        )

        is BuiltinToolGroupDetailPage -> BuiltinToolGroupDetailRoute(
            page = page,
            onBack = onPop,
            onPush = onPush,
        )

        CustomPyToolsPage -> CustomPyToolsSettingsContent(
            onOpenToolDetail = { name, index, isCreating ->
                onPush(CustomPyToolDetailPage(name, index, isCreating))
            },
        )

        MarkdownScalePage -> MarkdownScalePageRoute()

        ThemeStylesPage -> ThemeStylesPageRoute(onBack = onPop)

        FloatingBallSettingsPage -> FloatingBallSettingsPageRoute()

        is ViewerPage -> ViewerPageRoute(
            page = page,
            onBack = onPop,
        )

        is VirtualDisplayPage -> VirtualDisplayPageRoute(
            page = page,
            onBack = onPop,
        )

        BotsHubPage -> AikoTheme {
            BotsHubScreen(
                onBack = onPop,
                onOpenBotDm = { bot -> onPush(GrokBotDmPage(bot.id)) },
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
                    onPush(GrokBotDmPage("aiko_operator", initialPrompt = prompt))
                },
            )
        }

        DuetHubPage -> AikoTheme {
            DuetHubScreen(
                onBack = onPop,
            )
        }

        AikoShellPage -> AikoShellScreen(
            activeConversationId = activeConversationId,
            onOpenBotDm = { bot, prompt -> onPush(GrokBotDmPage(bot.id, initialPrompt = prompt)) },
            onOpenGroup = { groupId -> onPush(GroupChatPage(groupId)) },
            onOpenTeachByDemo = { onPush(TeachByDemoPage) },
            onOpenVirtualDisplayPicker = { convId -> onPush(VirtualDisplayPage(convId)) },
            onOpenModelConfig = { onPush(SettingsDetailPage(AikoSettingsGroup.ModelConfig)) },
            onOpenAdvancedSettings = { onPush(SettingsHomePage) },
            onLaunchHomeChat = { onPush(HomePage) },
        )

        is GrokBotDmPage -> GrokBotDmScreen(
            botId = page.botId,
            initialPrompt = page.initialPrompt,
            onBack = onPop,
            onOpenVirtualDisplay = { onPush(VirtualDisplayPage(activeConversationId ?: "aiko_vd_session")) },
        )
    }
}
