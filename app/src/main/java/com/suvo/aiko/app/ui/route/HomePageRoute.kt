package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.home.HomePageContent
import com.suvo.aiko.app.ui.nav.ConversationHistoryPage
import com.suvo.aiko.app.ui.nav.SettingsHomePage
import com.suvo.aiko.app.ui.nav.BotsHubPage
import com.suvo.aiko.app.ui.nav.DuetHubPage
import com.suvo.aiko.app.ui.nav.TeachByDemoPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage
import com.suvo.aiko.app.ui.nav.AikoPage

@Composable
internal fun HomePageRoute(
    isCurrentPage: Boolean = true,
    onPush: (AikoPage) -> Unit,
    onPushFromLeft: (AikoPage) -> Unit,
    selectedConversationId: String?,
    onConversationSelectionConsumed: (String) -> Unit,
    onActiveConversationChanged: (String?) -> Unit,
) {
    HomePageContent(
        isCurrentPage = isCurrentPage,
        selectedConversationId = selectedConversationId,
        onConversationSelectionConsumed = onConversationSelectionConsumed,
        onActiveConversationChanged = onActiveConversationChanged,
        onOpenHistory = {
            onPushFromLeft(ConversationHistoryPage)
        },
        onOpenVirtualDisplay = { conversationId ->
            onPush(VirtualDisplayPage(conversationId))
        },
        onOpenBotsHub = {
            onPush(BotsHubPage)
        },
        onOpenTeachByDemo = {
            onPush(TeachByDemoPage)
        },
        onOpenDuetHub = {
            onPush(DuetHubPage)
        },
        onOpenSettings = {
            onPush(SettingsHomePage)
        },
    )
}
