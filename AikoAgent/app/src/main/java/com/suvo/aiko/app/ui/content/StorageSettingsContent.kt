package com.suvo.aiko.app.ui.content

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.base.BaseTheme
import com.suvo.aiko.uikit.dialog.AikoConfirmationDialog
import com.suvo.aiko.uikit.infra.component.settings.SettingsPageSpec
import com.suvo.aiko.uikit.infra.component.settings.SettingsRowAction
import com.suvo.aiko.uikit.infra.component.settings.SettingsRowLeadingIcon
import com.suvo.aiko.uikit.infra.component.settings.SettingsRowSpec
import com.suvo.aiko.uikit.infra.component.settings.SettingsSectionLayout
import com.suvo.aiko.uikit.infra.component.settings.SettingsSectionSpec
import com.suvo.aiko.uikit.infra.component.settings.SettingsSpecPageContent
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.screen.ProvideAikoScreenContentForPreview
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.PageBackHandler
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.model.StorageCategory
import com.suvo.aiko.app.ui.model.StorageCategoryUiState
import com.suvo.aiko.app.ui.model.StorageConfirmationState
import com.suvo.aiko.app.ui.model.StorageInlineError
import com.suvo.aiko.app.ui.model.StorageSettingsIntent
import com.suvo.aiko.app.ui.model.StorageSettingsUiState
import com.suvo.aiko.app.ui.model.StorageSettingsViewModel
import com.suvo.aiko.app.ui.model.formatStorageBytes

@Composable
fun StorageSettingsContent() {
    val viewModel = pageViewModel<StorageSettingsViewModel>()
    val uiState by viewModel.uiStateFlow.collectAsState()
    val latestUiState by rememberUpdatedState(uiState)
    val latestViewModel by rememberUpdatedState(viewModel)
    val pageChromeContribution = remember(viewModel) {
        PageChromeContribution(
            backHandler = PageBackHandler(
                shouldConsumeBack = { latestUiState.confirmation != null },
                onConsumeBack = {
                    latestViewModel.sendIntent(StorageSettingsIntent.DismissConfirmation)
                },
            ),
        )
    }
    RegisterPageChrome(pageChromeContribution)

    LaunchedEffect(Unit) {
        viewModel.sendIntent(StorageSettingsIntent.Load)
    }

    StorageSettingsContentBody(
        uiState = uiState,
        onRequestClear = { category ->
            viewModel.sendIntent(StorageSettingsIntent.RequestClear(category))
        },
        onConfirmationDismiss = {
            viewModel.sendIntent(StorageSettingsIntent.DismissConfirmation)
        },
        onConfirmationConfirm = {
            viewModel.sendIntent(StorageSettingsIntent.ConfirmClear)
        },
    )
}

private fun StorageCategory.leadingIconVector(): ImageVector {
    return when (this) {
        StorageCategory.ToolOutput -> Icons.Rounded.Build
        StorageCategory.ImageCache -> Icons.Rounded.Image
        StorageCategory.Downloads -> Icons.Rounded.Download
        StorageCategory.OtherCache -> Icons.Rounded.Folder
    }
}

@Composable
private fun StorageSettingsContentBody(
    uiState: StorageSettingsUiState,
    onRequestClear: (StorageCategory) -> Unit,
    onConfirmationDismiss: () -> Unit,
    onConfirmationConfirm: () -> Unit,
) {
    val categoryByRowId = remember(uiState.categories) {
        uiState.categories.associateBy { "storage.${it.category.name}" }
    }

    val rows = if (uiState.isLoading && uiState.categories.isEmpty()) {
        listOf(
            SettingsRowSpec.Navigation(
                id = "loading",
                title = stringResource(R.string.ui_settings_storage_loading),
                enabled = false,
            )
        )
    } else {
        uiState.categories.map { item ->
            SettingsRowSpec.Navigation(
                id = "storage.${item.category.name}",
                title = stringResource(item.category.titleRes),
                summary = stringResource(item.category.descriptionRes),
                currentState = if (item.isClearing) "…" else formatStorageBytes(item.bytes),
                leadingIcon = SettingsRowLeadingIcon.Vector(item.category.leadingIconVector()),
                enabled = !item.isClearing,
            )
        }
    }

    val description = stringResource(R.string.ui_settings_storage_description)
    val spec = remember(rows, description) {
        SettingsPageSpec(
            description = description,
            sections = listOf(
                SettingsSectionSpec(
                    layout = SettingsSectionLayout.GroupedCard,
                    rows = rows,
                )
            ),
        )
    }

    SettingsSpecPageContent(
        spec = spec,
        onAction = { action ->
            if (action is SettingsRowAction.Navigate) {
                categoryByRowId[action.id]?.let { onRequestClear(it.category) }
            }
        },
        contentAfterSections = {
            uiState.inlineError?.let { error ->
                StorageInlineErrorText(error = error)
            }
        },
    )

    StorageClearConfirmationDialog(
        state = uiState.confirmation,
        onDismissRequest = onConfirmationDismiss,
        onConfirmClick = onConfirmationConfirm,
    )
}

@Composable
private fun StorageClearConfirmationDialog(
    state: StorageConfirmationState?,
    onDismissRequest: () -> Unit,
    onConfirmClick: () -> Unit,
) {
    if (state == null) return
    AikoConfirmationDialog(
        visible = true,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.ui_settings_storage_clear_dialog_title),
        text = stringResource(
            R.string.ui_settings_storage_clear_dialog_text,
            stringResource(state.category.titleRes),
        ),
        negativeButtonText = stringResource(R.string.ui_settings_storage_clear_dialog_cancel),
        positiveButtonText = stringResource(R.string.ui_settings_storage_clear_dialog_confirm),
        onNegativeClick = onDismissRequest,
        onPositiveClick = onConfirmClick,
    )
}

@Composable
private fun StorageInlineErrorText(error: StorageInlineError) {
    val message = when (error) {
        is StorageInlineError.LoadFailed -> stringResource(
            R.string.ui_settings_storage_error_load_failed,
            error.message ?: "",
        )

        is StorageInlineError.ClearFailed -> stringResource(
            R.string.ui_settings_storage_error_clear_failed,
            error.message ?: "",
        )
    }
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Preview(name = "Storage Settings", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
private fun StorageSettingsContentPreview() {
    BaseTheme(darkTheme = false, dynamicColor = false) {
        ProvideAikoScreenContentForPreview(topPadding = 0.dp) {
            StorageSettingsContentBody(
                uiState = StorageSettingsUiState(
                    categories = StorageCategory.entries.mapIndexed { index, category ->
                        StorageCategoryUiState(
                            category = category,
                            bytes = (index + 1) * 12_582_912L,
                        )
                    },
                    isLoading = false,
                ),
                onRequestClear = {},
                onConfirmationDismiss = {},
                onConfirmationConfirm = {},
            )
        }
    }
}
