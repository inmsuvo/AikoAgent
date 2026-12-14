package com.suvo.aiko.app.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.api.AgentManager
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.safety.MuseSafetyRepository
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.bots.BotsHubScreen
import com.suvo.aiko.app.ui.duet.DuetHubScreen
import com.suvo.aiko.app.ui.safety.MuseSafetyScreen
import com.suvo.aiko.service.requireService
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding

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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabTitle = when (selectedTab) {
        0 -> "Aiko"
        1 -> "Brief & Memory"
        2 -> "Phone-Use & Mouse"
        else -> "Muse Safety"
    }

    val chrome = remember(tabTitle) {
        PageChromeContribution(
            titleContent = {
                Text(
                    text = tabTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            },
            actionsVisible = false,
            topBarLoad = TopBarLoad.None,
            leftAction = null,
            menuItems = emptyList(),
        )
    }
    RegisterPageChrome(chrome)

    val topPad = aikoScreenTopPadding()

    AikoGrokTheme {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding(),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Chats") },
                    label = { Text("Chats") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Brief") },
                    label = { Text("Brief") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Phone-Use") },
                    label = { Text("Phone-Use") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Shield, contentDescription = "Safety") },
                    label = { Text("Safety") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "AikoShellTabs",
            ) { tab ->
                when (tab) {
                    0 -> BotsHubScreen(
                        onBack = {},
                        onOpenBotDm = onOpenBotDm,
                        onOpenGroup = onOpenGroup,
                        onOpenTeachByDemo = onOpenTeachByDemo,
                        embeddedInShell = true,
                    )

                    1 -> DuetHubScreen(
                        onBack = {},
                        embeddedInShell = true,
                    )

                    2 -> PhoneUseAndMouseTab(
                        topPadding = PaddingValues(
                            top = topPad + 8.dp,
                            bottom = 24.dp,
                            start = 16.dp,
                            end = 16.dp,
                        ),
                        onOpenVirtualDisplayPicker = {
                            onOpenVirtualDisplayPicker(activeConversationId ?: "aiko_vd_session")
                        },
                        onOpenTeachByDemo = onOpenTeachByDemo,
                        onRunMouseTask = { taskPrompt ->
                            MuseSafetyRepository.recordAudit(
                                actor = "Aiko Operator",
                                action = "MOUSE_TASK",
                                target = taskPrompt.take(60),
                                verdict = "DISPATCHED",
                            )
                            val mainAgent = requireService<AgentManager>().main
                            mainAgent.updateDraft { it.copy(text = taskPrompt) }
                            mainAgent.stream("mouse_task")
                            onLaunchHomeChat()
                        },
                    )

                    else -> MuseSafetyScreen(
                        topPadding = PaddingValues(
                            top = topPad + 8.dp,
                            bottom = 24.dp,
                            start = 16.dp,
                            end = 16.dp,
                        ),
                        onOpenModelConfig = onOpenModelConfig,
                        onOpenAdvancedSettings = onOpenAdvancedSettings,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun PhoneUseAndMouseTab(
    topPadding: PaddingValues,
    onOpenVirtualDisplayPicker: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
    onRunMouseTask: (String) -> Unit,
) {
    var mouseTaskInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = topPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Shizuku Virtual Display & 4-Column App Picker",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Launch any installed app inside Aiko's isolated background Virtual Display with live floating PiP overlay & pointer control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenVirtualDisplayPicker,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open App Picker")
                        }
                        OutlinedButton(
                            onClick = onOpenTeachByDemo,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Teach by Demo")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Mouse-Type Pointer Task Studio",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Describe a precise UI/pointer workflow (tap, scroll, type, navigate across apps) and Aiko Operator will execute it step-by-step on the Virtual Display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = mouseTaskInput,
                        onValueChange = { mouseTaskInput = it },
                        placeholder = { Text("e.g. Open YouTube on Virtual Display, search lofi beats, play top result") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val clean = mouseTaskInput.trim()
                            if (clean.isNotEmpty()) {
                                mouseTaskInput = ""
                                onRunMouseTask(
                                    "[MOUSE-TYPE PHONE-USE TASK]\nExecute on the Shizuku Virtual Display using precise pointer taps, scrolls, and UI tree verification:\n$clean"
                                )
                            }
                        },
                        enabled = mouseTaskInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Mouse Task on Virtual Display")
                    }
                }
            }
        }
    }
}
