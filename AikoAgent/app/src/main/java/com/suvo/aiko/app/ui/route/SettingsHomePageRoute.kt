package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.content.SettingsHomePageContent
import com.suvo.aiko.app.ui.nav.PageTitleSpec
import com.suvo.aiko.app.ui.nav.ResTitle
import com.suvo.aiko.app.ui.nav.SettingsDetailPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup

@Composable
internal fun SettingsHomePageRoute(
    onPush: (AikoPage) -> Unit,
) {
    SettingsHomePageContent(
        onOpenGroup = { group ->
            onPush(
                SettingsDetailPage(
                    group = group,
                    explicitTitleSpec = settingsDetailTitleSpec(group),
                )
            )
        },
    )
}

private fun settingsDetailTitleSpec(group: AikoSettingsGroup): PageTitleSpec? {
    return when (group) {
        AikoSettingsGroup.Mcp -> ResTitle(R.string.ui_settings_mcp_config)
        else -> null
    }
}
