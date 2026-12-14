package com.suvo.aiko.app.ui.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.suvo.aiko.uikit.infra.nav.parentPageViewModel
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.model.ConfigureIntent
import com.suvo.aiko.app.ui.model.ConfigureViewModel
import com.suvo.aiko.app.ui.nav.SavedConfigDetailPage
import com.suvo.aiko.app.ui.nav.SavedConfigPromptEditPage
import com.suvo.aiko.app.ui.settings.form.EditableSettingsDetailChrome

@Composable
fun SavedConfigPromptEditContent(
    page: SavedConfigPromptEditPage,
    onBack: () -> Unit,
) {
    val parentKey = "saved-config-detail:${page.configId ?: page.providerId}"
    val configureViewModel = parentPageViewModel<ConfigureViewModel>(
        key = parentKey,
        predicate = { it is SavedConfigDetailPage },
    ) ?: error("Parent ConfigureViewModel not found for $parentKey")

    val configureUiState by configureViewModel.uiStateFlow.collectAsState()

    var localContent by rememberSaveable {
        mutableStateOf(configureUiState.promptInput)
    }

    val hasUnsavedChanges = localContent != configureUiState.promptInput

    EditableSettingsDetailChrome(
        isCreating = false,
        hasUnsavedChanges = { hasUnsavedChanges },
        unsavedFieldLabelRes = {
            if (hasUnsavedChanges) listOf(R.string.ui_settings_configure_prompt_label) else emptyList()
        },
        onDiscardChanges = onBack,
    ) {
        FullScreenContentEditor(
            description = stringResource(R.string.config_prompt_editor_description),
            value = localContent,
            enabled = !configureUiState.isSaving,
            onValueChange = { localContent = it },
            actionText = stringResource(R.string.skill_save_action),
            onActionClick = {
                configureViewModel.sendIntent(ConfigureIntent.UpdatePrompt(localContent))
                onBack()
            },
            actionLoading = false,
            inlineErrorText = null,
        )
    }
}
