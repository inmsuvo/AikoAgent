package com.suvo.aiko.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.suvo.aiko.ui.screens.*
import com.suvo.aiko.ui.theme.*

sealed interface AikoRoute {
    data object Shell : AikoRoute
    data class BotDm(val botId: String, val initialPrompt: String? = null) : AikoRoute
    data class GroupChat(val groupId: String) : AikoRoute
    data object TeachByDemo : AikoRoute
    data object VirtualDisplay : AikoRoute
    data object Models : AikoRoute
    data object Engine : AikoRoute
}

@Composable
fun AikoApp(vm: AikoViewModel) {
    val state by vm.state.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val backStack = remember { mutableStateListOf<AikoRoute>(AikoRoute.Shell) }

    fun push(route: AikoRoute) { backStack.add(route) }
    fun pop() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    BackHandler(enabled = backStack.size > 1) { pop() }

    AikoTheme(mode = state.themeMode, style = state.uiStyle) {
        val c = LocalAikoPalette.current
        when (val current = backStack.last()) {
            AikoRoute.Shell -> {
                val dockItems = listOf(
                    DockItem("Chat", Icons.Rounded.ChatBubbleOutline),
                    DockItem("Agents", Icons.Rounded.Groups),
                    DockItem("Automate", Icons.Rounded.Bolt),
                    DockItem("Settings", Icons.Rounded.Tune),
                )
                val shellBackdrop = rememberLayerBackdrop()
                val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                Box(modifier = Modifier.fillMaxSize().aikoCanvas(c)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(shellBackdrop),
                    ) {
                        when (selectedTab) {
                            0 -> ChatScreen(
                                vm = vm,
                                botId = state.activeBotId,
                                initialPrompt = null,
                                isHomeTab = true,
                                bottomDockClearance = if (imeVisible) 0.dp else 84.dp,
                                onLeftAction = { selectedTab = 3 },
                                onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                                onOpenGroups = { selectedTab = 1 },
                                onOpenBrief = { selectedTab = 2 },
                                onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                            )
                            1 -> BotsScreen(
                                vm = vm,
                                onOpenBotDm = { botId -> push(AikoRoute.BotDm(botId)) },
                                onOpenGroup = { grpId -> push(AikoRoute.GroupChat(grpId)) },
                                onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                            )
                            2 -> BriefScreen(
                                vm = vm,
                                onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                                onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                                onLaunchOperatorTask = { task ->
                                    push(AikoRoute.BotDm("aiko_operator", initialPrompt = task))
                                },
                            )
                            else -> StudioScreen(
                                vm = vm,
                                onOpenModels = { push(AikoRoute.Models) },
                                onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                                onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                                onOpenEngine = { push(AikoRoute.Engine) },
                                onLaunchOperatorTask = { task ->
                                    push(AikoRoute.BotDm("aiko_operator", initialPrompt = task))
                                },
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = !imeVisible,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        AikoBottomDock(
                            items = dockItems,
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            backdrop = shellBackdrop,
                        )
                    }
                }
            }

            is AikoRoute.BotDm -> ChatScreen(
                vm = vm,
                botId = current.botId,
                initialPrompt = current.initialPrompt,
                isHomeTab = false,
                bottomDockClearance = 0.dp,
                onLeftAction = { pop() },
                onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                onOpenGroups = null,
                onOpenBrief = null,
                onOpenTeachByDemo = null,
            )

            is AikoRoute.GroupChat -> GroupChatScreen(
                vm = vm,
                groupId = current.groupId,
                onBack = { pop() },
            )

            AikoRoute.TeachByDemo -> TeachByDemoScreen(
                vm = vm,
                onBack = { pop() },
                onRunPlaybook = { prompt ->
                    push(AikoRoute.BotDm("aiko_operator", initialPrompt = prompt))
                },
            )

            AikoRoute.VirtualDisplay -> VirtualDisplayScreen(
                vm = vm,
                onBack = { pop() },
            )

            AikoRoute.Models -> ModelsScreen(
                vm = vm,
                onBack = { pop() },
            )

            AikoRoute.Engine -> EngineScreen(
                vm = vm,
                onBack = { pop() },
                onOpenModels = { push(AikoRoute.Models) },
                onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
            )
        }
    }
}
