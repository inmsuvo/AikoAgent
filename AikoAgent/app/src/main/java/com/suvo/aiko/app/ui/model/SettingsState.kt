package com.suvo.aiko.app.ui.model

import androidx.annotation.StringRes
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.uikit.base.ComposeMVIViewModel
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup

data class SettingsSectionUiState(
    @StringRes val titleRes: Int,
    val groups: List<AikoSettingsGroup>,
)

data class SettingsUiState(
    val sections: List<SettingsSectionUiState> = emptyList(),
)

sealed interface SettingsIntent

sealed interface SettingsEffect

class SettingsViewModel : ComposeMVIViewModel<SettingsIntent, SettingsUiState, SettingsEffect>() {

    override fun initUiState(): SettingsUiState {
        val state = buildSettingsUiState(defaultHiddenSettingsGroups())
        Logger.d(
            LOG_TAG,
            "initUiState sections=${state.sections.size} " +
                    "groups=${state.sections.sumOf { it.groups.size }}"
        )
        return state
    }

    override suspend fun handleIntent(intent: SettingsIntent) = Unit

    private companion object {
        private const val LOG_TAG = "suvo_aiko_SettingsViewModel"
    }
}

private data class SettingsSectionDefinition(
    @StringRes val titleRes: Int,
    val groups: List<AikoSettingsGroup>,
)

internal fun buildSettingsUiState(
    hiddenGroups: Set<AikoSettingsGroup>,
): SettingsUiState {
    return SettingsUiState(
        sections = settingsSections()
            .mapNotNull { section ->
                val groups = section.groups.filterNot(hiddenGroups::contains)
                groups.takeIf { it.isNotEmpty() }?.let {
                    SettingsSectionUiState(
                        titleRes = section.titleRes,
                        groups = groups,
                    )
                }
            }
    )
}

private fun settingsSections(): List<SettingsSectionDefinition> {
    return listOf(
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_model,
            groups = listOf(
                AikoSettingsGroup.ModelConfig,
                AikoSettingsGroup.Memory,
                AikoSettingsGroup.ContextInjection,
                AikoSettingsGroup.RuntimeControl,
            ),
        ),
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_general,
            groups = listOf(
                AikoSettingsGroup.Theme,
                AikoSettingsGroup.Backup,
                AikoSettingsGroup.GeneralSettings,
            ),
        ),
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_ability,
            groups = listOf(
                AikoSettingsGroup.Tools,
                AikoSettingsGroup.Skills,
                AikoSettingsGroup.Mcp,
                AikoSettingsGroup.Hook,
            ),
        ),
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_extensions,
            groups = listOf(
                AikoSettingsGroup.QuickPrompts,
                AikoSettingsGroup.Actions,
                AikoSettingsGroup.McpService,
            ),
        ),
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_rules,
            groups = listOf(
                AikoSettingsGroup.Takeover,
                AikoSettingsGroup.ExecutionRules,
                AikoSettingsGroup.MaskingRules,
            ),
        ),
        SettingsSectionDefinition(
            titleRes = R.string.ui_settings_section_app,
            groups = listOf(
                AikoSettingsGroup.Storage,
                AikoSettingsGroup.About,
            ),
        ),
    )
}

private fun defaultHiddenSettingsGroups(): Set<AikoSettingsGroup> {
    return emptySet()
}
