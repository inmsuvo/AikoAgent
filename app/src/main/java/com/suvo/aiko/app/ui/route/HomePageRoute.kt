package com.suvo.aiko.app.ui.route

import androidx.compose.runtime.Composable
import com.suvo.aiko.app.ui.nav.AikoEnginePage
import com.suvo.aiko.app.ui.nav.AikoModelsPage
import com.suvo.aiko.app.ui.nav.AikoPage
import com.suvo.aiko.app.ui.nav.AikoBotDmPage
import com.suvo.aiko.app.ui.nav.GroupChatPage
import com.suvo.aiko.app.ui.nav.TeachByDemoPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage
import com.suvo.aiko.app.ui.shell.AikoShellScreen

@Composable
internal fun HomePageRoute(
    isCurrentPage: Boolean,
    onPush: (AikoPage) -> Unit,
    onPushFromLeft: (AikoPage) -> Unit,
    selectedConversationId: String?,
    onConversationSelectionConsumed: (String) -> Unit,
    onActiveConversationChanged: (String?) -> Unit,
) {
    AikoShellScreen(
        activeConversationId = selectedConversationId,
        onOpenBotDm = { bot, prompt -> onPush(AikoBotDmPage(bot.id, initialPrompt = prompt)) },
        onOpenGroup = { groupId -> onPush(GroupChatPage(groupId)) },
        onOpenTeachByDemo = { onPush(TeachByDemoPage) },
        onOpenVirtualDisplayPicker = { convId -> onPush(VirtualDisplayPage(convId)) },
        onOpenModelConfig = { onPush(AikoModelsPage) },
        onOpenAdvancedSettings = { onPush(AikoEnginePage) },
    )
}
