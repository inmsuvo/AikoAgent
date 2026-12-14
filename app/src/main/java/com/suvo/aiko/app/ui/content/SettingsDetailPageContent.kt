package com.suvo.aiko.app.ui.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.app.ui.content.mcp.McpServiceSettingsContent
import com.suvo.aiko.app.ui.content.mcp.McpSettingsContent
import com.suvo.aiko.app.ui.model.SettingsViewModel
import com.suvo.aiko.app.ui.nav.BuiltinToolGroupDetailPage
import com.suvo.aiko.app.ui.nav.ExecutionRuleDetailPage
import com.suvo.aiko.app.ui.nav.MaskingRuleDetailPage
import com.suvo.aiko.app.ui.nav.McpServerDetailPage
import com.suvo.aiko.app.ui.nav.EnvContextVariableDetailPage
import com.suvo.aiko.app.ui.nav.PromptEditPage
import com.suvo.aiko.app.ui.nav.QuickPromptDetailPage
import com.suvo.aiko.app.ui.nav.SavedConfigDetailPage
import com.suvo.aiko.app.ui.nav.SettingsProviderPickPage
import com.suvo.aiko.app.ui.nav.SkillDetailPage
import com.suvo.aiko.app.ui.nav.TakeoverRuleDetailPage
import com.suvo.aiko.app.ui.nav.TextActionDetailPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup
import com.suvo.aiko.app.ui.shell.AikoAppearanceScreen

@Composable
fun SettingsDetailPageContent(
    group: AikoSettingsGroup,
    onPush: (AikoPage) -> Unit,
    onBack: () -> Unit,
) {
    val viewModel = pageViewModel<SettingsViewModel>()
    val uiState by viewModel.uiStateFlow.collectAsState()
    val visibleGroups = uiState.sections.flatMap { it.groups }.toSet()
    if (group !in visibleGroups) {
        return
    }

    when (group) {
        AikoSettingsGroup.ModelConfig -> ModelConfigSettingsContent(
            onBack = onBack,
            onOpenProviderPick = {
                onPush(SettingsProviderPickPage)
            },
            onOpenConfigDetail = { configId, configName ->
                onPush(SavedConfigDetailPage(configId = configId, configName = configName))
            },
            onOpenPromptEdit = {
                onPush(PromptEditPage)
            },
        )

        AikoSettingsGroup.Tools -> BuiltinToolsSettingsContent(
            onOpenGroupDetail = { groupId ->
                onPush(BuiltinToolGroupDetailPage(groupId))
            },
        )

        AikoSettingsGroup.Hook -> HookSettingsContent()

        AikoSettingsGroup.Skills -> SkillsSettingsContent(
            onOpenSkillDetail = { id, title ->
                onPush(SkillDetailPage(id, title))
            },
        )

        AikoSettingsGroup.QuickPrompts -> QuickPromptsSettingsContent(
            onOpenPromptDetail = { title, index, isCreating ->
                onPush(QuickPromptDetailPage(title, index, isCreating))
            },
        )

        AikoSettingsGroup.Mcp -> McpSettingsContent(
            onOpenServerDetail = { name, index, isCreating ->
                onPush(McpServerDetailPage(name, index, isCreating))
            },
        )

        AikoSettingsGroup.Actions -> TextActionsSettingsContent(
            onOpenActionDetail = { title, index, isCreating ->
                onPush(TextActionDetailPage(title, index, isCreating))
            },
        )

        AikoSettingsGroup.McpService -> McpServiceSettingsContent()

        AikoSettingsGroup.Theme -> AikoAppearanceScreen(onBack = onBack)

        AikoSettingsGroup.GeneralSettings -> GeneralSettingsContent(onPush = onPush)

        AikoSettingsGroup.Backup -> BackupSettingsContent()

        AikoSettingsGroup.Storage -> StorageSettingsContent()

        AikoSettingsGroup.About -> AboutSettingsContent()

        AikoSettingsGroup.Memory -> MemorySettingsContent()

        AikoSettingsGroup.ContextInjection -> EnvContextSettingsContent(
            onOpenVariableDetail = { key, isCreating ->
                onPush(
                    EnvContextVariableDetailPage(
                        variableKey = key,
                        isCreating = isCreating,
                    )
                )
            },
        )

        AikoSettingsGroup.RuntimeControl -> RuntimeControlSettingsContent()

        AikoSettingsGroup.Takeover -> TakeoverSettingsContent(
            onOpenRuleDetail = { id, name, index, isCreating ->
                onPush(
                    TakeoverRuleDetailPage(
                        ruleId = id,
                        ruleName = name,
                        ruleIndex = index,
                        isCreating = isCreating,
                    )
                )
            },
        )

        AikoSettingsGroup.ExecutionRules -> ExecutionRulesSettingsContent(
            onOpenRuleDetail = { name, index, isCreating ->
                onPush(ExecutionRuleDetailPage(name, index, isCreating))
            },
        )

        AikoSettingsGroup.MaskingRules -> MaskingRulesSettingsContent(
            onOpenRuleDetail = { id, name, index, isCreating ->
                onPush(
                    MaskingRuleDetailPage(
                        ruleId = id,
                        ruleName = name,
                        ruleIndex = index,
                        isCreating = isCreating,
                    )
                )
            },
        )
    }
}
