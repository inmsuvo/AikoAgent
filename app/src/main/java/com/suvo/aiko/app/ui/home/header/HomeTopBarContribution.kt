package com.suvo.aiko.app.ui.home.header

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.PageChromeMenuItem
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.nav.TopBarActionSpec

@Composable
internal fun HomeTopBarContribution(
    isConfigMenuVisible: Boolean,
    isTitleOccluded: Boolean,
    onDismissConfigMenu: () -> Unit,
    onOpenHistory: () -> Unit,
    onNewConversation: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenBotsHub: () -> Unit = {},
    onOpenTeachByDemo: () -> Unit = {},
    onOpenDuetHub: () -> Unit = {},
    onOpenSettings: () -> Unit,
    titleContent: @Composable () -> Unit,
) {
    val newConversationMenuLabel = stringResource(R.string.ui_home_menu_new_conversation)
    val virtualDisplayMenuLabel = stringResource(R.string.ui_home_menu_virtual_display)
    val settingsMenuLabel = stringResource(R.string.ui_settings_menu_entry)

    val pageChromeContribution = remember(
        newConversationMenuLabel,
        virtualDisplayMenuLabel,
        settingsMenuLabel,
        titleContent,
        isConfigMenuVisible,
        isTitleOccluded,
    ) {
        PageChromeContribution(
            titleContent = titleContent,
            isTitleOccluded = isTitleOccluded,
            actionsVisible = true,
            topBarLoad = TopBarLoad.None,
            leftAction = TopBarActionSpec(
                icon = Icons.Default.History,
                onClick = {
                    if (isConfigMenuVisible) {
                        onDismissConfigMenu()
                    }
                    onOpenHistory()
                },
                contentDescription = "History Button",
            ),
            menuItems = listOf(
                PageChromeMenuItem(
                    key = "new_conversation",
                    title = newConversationMenuLabel,
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onNewConversation()
                    },
                ),
                PageChromeMenuItem(
                    key = "virtual_display",
                    title = virtualDisplayMenuLabel,
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onOpenVirtualDisplay()
                    },
                ),
                PageChromeMenuItem(
                    key = "bots_hub",
                    title = "Bots & Groups",
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onOpenBotsHub()
                    },
                ),
                PageChromeMenuItem(
                    key = "teach_by_demo",
                    title = "Teach by Demo",
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onOpenTeachByDemo()
                    },
                ),
                PageChromeMenuItem(
                    key = "duet_hub",
                    title = "Brief, Rules & Memory",
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onOpenDuetHub()
                    },
                ),
                PageChromeMenuItem(
                    key = "settings",
                    title = settingsMenuLabel,
                    onClick = {
                        if (isConfigMenuVisible) {
                            onDismissConfigMenu()
                        }
                        onOpenSettings()
                    },
                ),
            ),
        )
    }

    RegisterPageChrome(pageChromeContribution)
}
