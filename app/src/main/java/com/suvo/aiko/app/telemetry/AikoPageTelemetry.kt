package com.suvo.aiko.app.telemetry

import com.suvo.aiko.app.ui.nav.BuiltinToolGroupDetailPage
import com.suvo.aiko.app.ui.nav.ConfigurePage
import com.suvo.aiko.app.ui.nav.ConversationHistoryPage
import com.suvo.aiko.app.ui.nav.CustomPyToolDetailPage
import com.suvo.aiko.app.ui.nav.CustomPyToolsPage
import com.suvo.aiko.app.ui.nav.DonePage
import com.suvo.aiko.app.ui.nav.EnvContextVariableDetailPage
import com.suvo.aiko.app.ui.nav.ExecutionRuleDetailPage
import com.suvo.aiko.app.ui.nav.FloatingBallSettingsPage
import com.suvo.aiko.app.ui.nav.HomePage
import com.suvo.aiko.app.ui.nav.MarkdownScalePage
import com.suvo.aiko.app.ui.nav.MaskingRuleDetailPage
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
import com.suvo.aiko.app.ui.nav.ThemeStylesPage
import com.suvo.aiko.app.ui.nav.ViewerPage
import com.suvo.aiko.app.ui.nav.BotsHubPage
import com.suvo.aiko.app.ui.nav.GroupChatPage
import com.suvo.aiko.app.ui.nav.AikoShellPage
import com.suvo.aiko.app.ui.nav.GrokBotDmPage
import com.suvo.aiko.app.ui.nav.DuetHubPage
import com.suvo.aiko.app.ui.nav.TeachByDemoPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage
import com.suvo.aiko.app.ui.nav.AikoPage

internal fun AikoPage.toTelemetryName(): String = when (this) {
    StartupPage -> "StartupPage"
    OnboardingThemePage -> "OnboardingThemePage"
    ProviderPickPage -> "ProviderPickPage"
    SettingsProviderPickPage -> "SettingsProviderPickPage"
    is ConfigurePage -> "ConfigurePage"
    is SavedConfigDetailPage -> "SavedConfigDetailPage"
    DonePage -> "DonePage"
    OnboardingPreferencesPage -> "OnboardingPreferencesPage"
    HomePage -> "HomePage"
    ConversationHistoryPage -> "ConversationHistoryPage"
    SettingsHomePage -> "SettingsHomePage"
    is SettingsDetailPage -> "Settings_${group.name}"
    is McpServerDetailPage -> "McpServerDetailPage"
    is QuickPromptDetailPage -> "QuickPromptDetailPage"
    is TextActionDetailPage -> "TextActionDetailPage"
    is ExecutionRuleDetailPage -> "ExecutionRuleDetailPage"
    is TakeoverRuleDetailPage -> "TakeoverRuleDetailPage"
    is MaskingRuleDetailPage -> "MaskingRuleDetailPage"
    PromptEditPage -> "PromptEditPage"
    is EnvContextVariableDetailPage -> "EnvContextVariableDetailPage"
    is SavedConfigPromptEditPage -> "SavedConfigPromptEditPage"
    CustomPyToolsPage -> "CustomPyToolsPage"
    is CustomPyToolDetailPage -> "CustomPyToolDetailPage"
    is SkillDetailPage -> "SkillDetailPage"
    is BuiltinToolGroupDetailPage -> "BuiltinToolGroupDetailPage"
    MarkdownScalePage -> "MarkdownScalePage"
    ThemeStylesPage -> "ThemeStylesPage"
    FloatingBallSettingsPage -> "FloatingBallSettingsPage"
    is ViewerPage -> "ViewerPage"
    is VirtualDisplayPage -> "VirtualDisplayPage"
    BotsHubPage -> "BotsHubPage"
    is GroupChatPage -> "GroupChatPage"
    TeachByDemoPage -> "TeachByDemoPage"
    DuetHubPage -> "DuetHubPage"
    AikoShellPage -> "AikoShellPage"
    is GrokBotDmPage -> "GrokBotDmPage"
}
