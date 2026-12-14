package com.suvo.aiko.app.ui.model

import com.suvo.aiko.app.ui.nav.AikoSettingsGroup
import com.suvo.aiko.app.util.SilentLoggerRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val silentLoggerRule = SilentLoggerRule()

    @Test
    fun buildSettingsUiState_excludesHiddenGroupsAndDropsEmptySections() {
        val state = buildSettingsUiState(
            hiddenGroups = setOf(
                AikoSettingsGroup.Memory,
                AikoSettingsGroup.Mcp,
                AikoSettingsGroup.McpService,
                AikoSettingsGroup.About,
            )
        )

        assertEquals(5, state.sections.size)
        assertEquals(
            listOf(
                AikoSettingsGroup.ModelConfig,
                AikoSettingsGroup.ContextInjection,
                AikoSettingsGroup.RuntimeControl,
            ),
            state.sections[0].groups,
        )
        assertEquals(
            listOf(
                AikoSettingsGroup.Theme,
                AikoSettingsGroup.Backup,
                AikoSettingsGroup.GeneralSettings,
            ),
            state.sections[1].groups,
        )
        assertEquals(
            listOf(
                AikoSettingsGroup.Tools,
                AikoSettingsGroup.Skills,
                AikoSettingsGroup.QuickPrompts,
                AikoSettingsGroup.Actions,
            ),
            state.sections[2].groups,
        )
        assertEquals(
            listOf(
                AikoSettingsGroup.Takeover,
                AikoSettingsGroup.ExecutionRules,
                AikoSettingsGroup.MaskingRules,
            ),
            state.sections[3].groups,
        )
        assertEquals(
            listOf(AikoSettingsGroup.Storage),
            state.sections[4].groups,
        )
    }
}
