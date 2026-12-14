package com.suvo.aiko.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.app.brief.AikoMemoryRepository
import com.suvo.aiko.app.safety.AikoSafetyRepository
import com.suvo.aiko.app.ui.bots.AikoHomeChatPane
import com.suvo.aiko.app.ui.bots.BotsHubContent
import com.suvo.aiko.app.ui.brief.AikoBriefContent
import com.suvo.aiko.app.ui.safety.AikoSafetyContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AikoShellScreen(
    activeConversationId: String?,
    onOpenBotDm: (AikoBotProfile, String?) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onOpenVirtualDisplayPicker: (String) -> Unit,
    onOpenModelConfig: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
) {
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            AikoBotRepository.ensureLoaded()
            AikoMemoryRepository.ensureLoaded()
            AikoSafetyRepository.ensureLoaded()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val dockItems = listOf(
        AikoDockItem("Chat", Icons.Rounded.ChatBubbleOutline),
        AikoDockItem("Bots", Icons.Rounded.Groups),
        AikoDockItem("Brief", Icons.Rounded.AutoAwesome),
        AikoDockItem("Studio", Icons.Rounded.Tune),
    )

    val vdConvId = activeConversationId ?: "aiko_vd_session"

    AikoTheme {
        val colors = AikoThemeTokens.colors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (selectedTab) {
                    0 -> AikoHomeChatPane(
                        onOpenVirtualDisplay = { onOpenVirtualDisplayPicker(vdConvId) },
                        onOpenGroupsTab = { selectedTab = 1 },
                        onOpenBriefTab = { selectedTab = 2 },
                        onOpenTeachByDemo = onOpenTeachByDemo,
                        onOpenStudioTab = { selectedTab = 3 },
                    )

                    1 -> BotsHubContent(
                        onOpenBotDm = { bot -> onOpenBotDm(bot, null) },
                        onOpenGroup = onOpenGroup,
                        onOpenTeachByDemo = onOpenTeachByDemo,
                    )

                    2 -> AikoBriefContent()

                    else -> AikoSafetyContent(
                        onOpenVirtualDisplay = { onOpenVirtualDisplayPicker(vdConvId) },
                        onOpenTeachByDemo = onOpenTeachByDemo,
                        onOpenModelConfig = onOpenModelConfig,
                        onOpenAdvancedSettings = onOpenAdvancedSettings,
                        onLaunchMouseTask = { taskPrompt ->
                            AikoSafetyRepository.recordAudit(
                                actor = "Aiko Studio",
                                action = "VIRTUAL_DISPLAY_TASK",
                                target = taskPrompt.take(56),
                                verdict = "LAUNCHED",
                            )
                            val operator = AikoBotRepository.getBot("aiko_operator")
                                ?: AikoBotRepository.getActiveBot()
                            onOpenBotDm(operator, taskPrompt)
                        },
                    )
                }
            }

            AikoBottomDock(
                items = dockItems,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
            )
        }
    }
}
