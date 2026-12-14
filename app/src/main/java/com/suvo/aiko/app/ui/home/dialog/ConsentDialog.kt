package com.suvo.aiko.app.ui.home.dialog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton

@Composable
internal fun ConsentDialog(
    onAgree: () -> Unit,
    onDeny: () -> Unit,
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    @StringRes agreeRes: Int,
    @StringRes denyRes: Int,
) {
    AikoDialog(
        visible = true,
        onDismissRequest = onDeny,
        dismissOnBackgroundTap = false,
        title = {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        actions = {
            AikoDialogButton(
                text = stringResource(denyRes),
                onClick = onDeny,
                isPrimary = false,
            )
            AikoDialogButton(
                text = stringResource(agreeRes),
                onClick = onAgree,
                isPrimary = true,
            )
        },
    )
}
