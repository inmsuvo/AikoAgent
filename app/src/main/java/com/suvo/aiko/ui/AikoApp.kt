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
    data object Agents : AikoRoute
    data object CodeIde : AikoRoute
    data object Terminal : AikoRoute
    data object Browser : AikoRoute
    data object MiniApps : AikoRoute
    data object Notes : AikoRoute
    data object Voice : AikoRoute
    data object NetworkInspector : AikoRoute
    data object TeachByDemo : AikoRoute
    data object VirtualDisplay : AikoRoute
    data object Models : AikoRoute
    data object Engine : AikoRoute
}

@Composable
fun AikoApp(vm: AikoViewModel) {
    val state by vm.state.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var petEnabled by rememberSaveable { mutableStateOf(false) }
    val backStack = remember { mutableStateListOf<AikoRoute>(AikoRoute.Shell) }

    fun push(route: AikoRoute) { backStack.add(route) }
    fun pop() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    BackHandler(enabled = backStack.size > 1) { pop() }

    AikoTheme(mode = state.themeMode, style = state.uiStyle) {
        val c = LocalAikoPalette.current
        Box(modifier = Modifier.fillMaxSize()) {
            when (val current = backStack.last()) {
                AikoRoute.Shell -> {
                    val dockItems = listOf(
                        DockItem("Chat", Icons.Rounded.ChatBubbleOutline),
                        DockItem("Workspace", Icons.Rounded.GridView),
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
                                    onLeftAction = { selectedTab = 1 },
                                    onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                                    onOpenGroups = { push(AikoRoute.Agents) },
                                    onOpenBrief = { selectedTab = 2 },
                                    onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                                )
                                1 -> WorkspaceHubScreen(
                                    vm = vm,
                                    petEnabled = petEnabled,
                                    onTogglePet = { petEnabled = it },
                                    onOpenCodeIde = { push(AikoRoute.CodeIde) },
                                    onOpenTerminal = { push(AikoRoute.Terminal) },
                                    onOpenBrowser = { push(AikoRoute.Browser) },
                                    onOpenMiniApps = { push(AikoRoute.MiniApps) },
                                    onOpenNotes = { push(AikoRoute.Notes) },
                                    onOpenVoice = { push(AikoRoute.Voice) },
                                    onOpenVirtualDisplay = { push(AikoRoute.VirtualDisplay) },
                                    onOpenNetworkInspector = { push(AikoRoute.NetworkInspector) },
                                    onOpenAgents = { push(AikoRoute.Agents) },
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

                AikoRoute.Agents -> BotsScreen(
                    vm = vm,
                    onOpenBotDm = { botId -> push(AikoRoute.BotDm(botId)) },
                    onOpenGroup = { grpId -> push(AikoRoute.GroupChat(grpId)) },
                    onOpenTeachByDemo = { push(AikoRoute.TeachByDemo) },
                )

                AikoRoute.CodeIde -> CodeIdeScreen(
                    onBack = { pop() },
                    onAskCoder = { prompt -> push(AikoRoute.BotDm("aiko_coder", initialPrompt = prompt)) },
                )

                AikoRoute.Terminal -> TerminalScreen(onBack = { pop() })

                AikoRoute.Browser -> BrowserScreen(
                    onBack = { pop() },
                    onAskAikoPage = { prompt -> push(AikoRoute.BotDm(state.activeBotId, initialPrompt = prompt)) },
                )

                AikoRoute.MiniApps -> MiniAppsScreen(
                    onBack = { pop() },
                    onBuildWithAiko = { prompt -> push(AikoRoute.BotDm("aiko_coder", initialPrompt = prompt)) },
                )

                AikoRoute.Notes -> NotesScreen(onBack = { pop() })

                AikoRoute.Voice -> VoiceAssistantScreen(vm = vm, onBack = { pop() })

                AikoRoute.NetworkInspector -> NetworkInspectorScreen(onBack = { pop() })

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

            if (petEnabled && backStack.last() != AikoRoute.Voice) {
                AikoCompanionPet(
                    isRunning = state.isChatRunning || state.isGroupRunning,
                    activeTool = state.activeToolLabel,
                    hasApproval = state.pendingApproval != null,
                    onClick = { push(AikoRoute.Voice) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 56.dp, end = 12.dp),
                )
            }
        }
    }
}
