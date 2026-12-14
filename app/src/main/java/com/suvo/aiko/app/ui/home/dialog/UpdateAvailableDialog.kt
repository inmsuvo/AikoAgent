package com.suvo.aiko.app.ui.home.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.chat.composable.text.AssistantOutputText
import com.suvo.aiko.repo.UpdateCheckResult

@Composable
internal fun UpdateAvailableDialog(
    update: UpdateCheckResult?,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    AikoDialog(
        visible = update?.hasUpdate == true,
        onDismissRequest = onDismiss,
        dismissOnBackgroundTap = false,
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.update_dialog_text,
                    update?.remoteVersion.orEmpty(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        content = {
            val notes = update?.releaseNotes.orEmpty()
            if (notes.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    AssistantOutputText(notes)
                }
            }
        },
        actions = {
            AikoDialogButton(
                text = stringResource(R.string.update_dialog_cancel),
                onClick = onDismiss,
                isPrimary = false,
            )
            AikoDialogButton(
                text = stringResource(R.string.update_dialog_confirm),
                onClick = {
                    update?.releaseUrl?.takeIf { it.isNotBlank() }
                        ?.let(uriHandler::openUri)
                    onDismiss()
                },
                isPrimary = true,
            )
        },
    )
}
