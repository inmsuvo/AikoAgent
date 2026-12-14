package com.suvo.aiko.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

@Composable
fun AikoApp(viewModel: AikoViewModel) {
    val state by viewModel.state.collectAsState()

    AikoTheme {
        Scaffold(
            containerColor = AikoDesign.BgCanvas,
            bottomBar = {
                if (state.activeBotId == null) {
                    NavigationBar(containerColor = AikoDesign.BgSurface) {
                        val tabs = listOf(
                            Triple("Chats", Icons.Rounded.ChatBubbleOutline, 0),
                            Triple("Tasks", Icons.Rounded.Checklist, 1),
                            Triple("Screen", Icons.Rounded.PhoneAndroid, 2),
                            Triple("Vault", Icons.Rounded.Shield, 3)
                        )
                        tabs.forEach { (label, icon, idx) ->
                            NavigationBarItem(
                                selected = state.selectedTab == idx,
                                onClick = { viewModel.selectTab(idx) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                val activeBot = state.activeBotId?.let { id -> state.bots.firstOrNull { it.id == id } }
                AnimatedContent(
                    targetState = activeBot?.id ?: "tab_${state.selectedTab}",
                    transitionSpec = {
                        val goingIntoChat = targetState != "tab_0" && initialState == "tab_0"
                        zafiroDirectionalTransition(forward = goingIntoChat)
                    },
                    label = "AikoRootNav"
                ) { target ->
                    if (activeBot != null && target == activeBot.id) {
                        ChatDetailScreen(
                            bot = activeBot,
                            messages = state.messages,
                            approvals = state.pendingApprovals,
                            onBack = { viewModel.closeBotChat() },
                            onSend = { viewModel.sendMessage(it) },
                            onResolveApproval = { id, choice -> viewModel.resolveApproval(id, choice) }
                        )
                    } else {
                        when (state.selectedTab) {
                            0 -> ChatsInboxScreen(
                                state = state,
                                onOpenBot = { viewModel.openBotChat(it) },
                                onResolveApproval = { id, choice -> viewModel.resolveApproval(id, choice) }
                            )
                            1 -> TasksScreen(
                                state = state,
                                onCreateRoutine = { t, p, mins -> viewModel.createRoutine(t, p, mins) },
                                onToggleComplete = { id, done -> viewModel.toggleRoutineComplete(id, done) },
                                onToggleDemo = { name -> viewModel.toggleTeachByDemo(name) },
                                onResolveApproval = { id, choice -> viewModel.resolveApproval(id, choice) }
                            )
                            2 -> VirtualScreenTab(
                                state = state,
                                onRequestShizuku = { viewModel.requestShizuku() },
                                onAttachSurface = { s, w, h, dpi -> viewModel.attachVirtualDisplaySurface(s, w, h, dpi) },
                                onReleaseDisplay = { viewModel.releaseVirtualDisplay() },
                                onLaunchApp = { pkg -> viewModel.launchOnVirtualDisplay(pkg) },
                                onToggleTakeover = { viewModel.toggleTakeover() },
                                onDispatchTouch = { ev -> viewModel.dispatchTakeoverTouch(ev) }
                            )
                            else -> VaultScreen(
                                state = state,
                                onSaveProvider = { type, url, key, fast, reason ->
                                    viewModel.saveProviderConfig(type, url, key, fast, reason)
                                },
                                onRemoveRule = { id -> viewModel.removeStandingRule(id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
