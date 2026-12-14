package com.suvo.aiko.app.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.suvo.aiko.uikit.button.AikoTonalButton
import com.suvo.aiko.uikit.infra.component.PageDescriptionText
import com.suvo.aiko.uikit.infra.component.SettingsDetailPageDefaults
import com.suvo.aiko.uikit.screen.aikoActionButtonBottomPadding
import com.suvo.aiko.uikit.screen.aikoScreenBottomPadding
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding

@Composable
internal fun FullScreenContentEditor(
    description: String,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    actionText: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionLoading: Boolean = false,
    inlineErrorText: String? = null,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SettingsDetailPageDefaults.HorizontalPadding)
                .padding(
                    top = aikoScreenTopPadding(SettingsDetailPageDefaults.VerticalPadding),
                    // WHY: reserve the bottom action button height so the last editor line is not obscured.
                    bottom = aikoScreenBottomPadding() +
                            SettingsDetailPageDefaults.RootVerticalSpacing +
                            SettingsDetailPageDefaults.ActionButtonReservedHeight,
                ),
            verticalArrangement = Arrangement.spacedBy(
                SettingsDetailPageDefaults.ContentVerticalSpacing,
            ),
        ) {
            PageDescriptionText(text = description)
            TextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            inlineErrorText?.let { errorText ->
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(
                        horizontal = SettingsDetailPageDefaults.InlineErrorHorizontalPadding,
                    ),
                )
            }
        }

        AikoTonalButton(
            text = actionText,
            enabled = enabled,
            isLoading = actionLoading,
            onClick = onActionClick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = SettingsDetailPageDefaults.HorizontalPadding,
                    end = SettingsDetailPageDefaults.HorizontalPadding,
                    bottom = aikoActionButtonBottomPadding(),
                ),
        )
    }
}
