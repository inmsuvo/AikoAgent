package com.suvo.aiko.app.ui.shell

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.app.duet.DuetHermesRepository
import com.suvo.aiko.app.safety.MuseSafetyRepository
import com.suvo.aiko.app.ui.bots.AikoHomeChatPane
import com.suvo.aiko.app.ui.bots.BotsHubContent
import com.suvo.aiko.app.ui.duet.DuetHubContent
import com.suvo.aiko.app.ui.safety.MuseSafetyContent
import com.suvo.aiko.uikit.screen.AikoLocalBackdropContainer

@Composable
internal fun AikoShellScreen(
    activeConversationId: String?,
    onOpenBotDm: (AikoBotProfile) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onOpenVirtualDisplayPicker: (String) -> Unit,
    onOpenModelConfig: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onLaunchHomeChat: () -> Unit,
) {
    LaunchedEffect(Unit) {
        AikoBotRepository.ensureLoaded()
        DuetHermesRepository.ensureLoaded()
        MuseSafetyRepository.ensureLoaded()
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
        AikoLocalBackdropContainer(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas),
        ) { backdropMod ->
            Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(220),
                    label = "aikoShellTab",
                    modifier = Modifier.fillMaxSize(),
                ) { tab ->
                    when (tab) {
                        0 -> AikoHomeChatPane(
                            backdropModifier = backdropMod,
                            onOpenVirtualDisplay = { onOpenVirtualDisplayPicker(vdConvId) },
                            onOpenGroupsTab = { selectedTab = 1 },
                            onOpenBriefTab = { selectedTab = 2 },
                            onOpenTeachByDemo = onOpenTeachByDemo,
                            onOpenStudioTab = { selectedTab = 3 },
                        )

                        1 -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(backdropMod)
                                .padding(bottom = 78.dp),
                        ) {
                            BotsHubContent(
                                onOpenBotDm = onOpenBotDm,
                                onOpenGroup = onOpenGroup,
                                onOpenTeachByDemo = onOpenTeachByDemo,
                            )
                        }

                        2 -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(backdropMod)
                                .padding(bottom = 78.dp),
                        ) {
                            DuetHubContent()
                        }

                        else -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(backdropMod)
                                .padding(bottom = 78.dp),
                        ) {
                            MuseSafetyContent(
                                onOpenVirtualDisplay = { onOpenVirtualDisplayPicker(vdConvId) },
                                onOpenTeachByDemo = onOpenTeachByDemo,
                                onOpenModelConfig = onOpenModelConfig,
                                onOpenAdvancedSettings = onOpenAdvancedSettings,
                                onLaunchMouseTask = { taskPrompt ->
                                    MuseSafetyRepository.recordAudit(
                                        actor = "MouseStudio",
                                        action = "VIRTUAL_DISPLAY_TASK",
                                        target = taskPrompt.take(56),
                                        verdict = "LAUNCHED",
                                    )
                                    val operator = AikoBotRepository.getBot("aiko_operator")
                                        ?: AikoBotRepository.getActiveBot()
                                    onOpenBotDm(operator)
                                },
                            )
                        }
                    }
                }

                // Minimal 4-icon floating bottom dock (83641.jpg style) with live Liquid Glass / Material / Flat Minimal surface
                AikoBottomDock(
                    items = dockItems,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
