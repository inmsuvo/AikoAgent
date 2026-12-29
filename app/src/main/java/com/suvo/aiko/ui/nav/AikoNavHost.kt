package com.suvo.aiko.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.suvo.aiko.crash.AikoCrashBreadcrumbs
import com.suvo.aiko.data.AikoSettingsState
import com.suvo.aiko.ui.screens.AikoAutomateHubScreen
import com.suvo.aiko.ui.screens.AikoChatHubScreen
import com.suvo.aiko.ui.screens.AikoControlHubScreen
import com.suvo.aiko.ui.screens.AikoLabHubScreen
import com.suvo.aiko.ui.screens.AikoSettingsHubScreen

enum class AikoHub(val label: String, val icon: ImageVector) {
    CHAT("Chat", Icons.Outlined.ChatBubbleOutline),
    CONTROL("Control", Icons.Outlined.Devices),
    LAB("Lab", Icons.Outlined.Terminal),
    AUTOMATE("Automate", Icons.Outlined.AutoAwesome),
    SETTINGS("Settings", Icons.Outlined.Settings)
}

@Composable
fun AikoNavHost(
    settings: AikoSettingsState,
    onRequestNotifications: () -> Unit
) {
    var activeHub by rememberSaveable { mutableStateOf(AikoHub.CHAT) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(activeHub) {
        AikoCrashBreadcrumbs.add("hub: ${activeHub.label}")
    }

    BackHandler(enabled = activeHub != AikoHub.CHAT) {
        activeHub = AikoHub.CHAT
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                AikoHub.entries.forEach { hub ->
                    NavigationBarItem(
                        selected = activeHub == hub,
                        onClick = {
                            if (activeHub != hub) {
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                activeHub = hub
                            }
                        },
                        icon = { Icon(hub.icon, contentDescription = hub.label) },
                        label = { Text(hub.label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            when (activeHub) {
                AikoHub.CHAT -> AikoChatHubScreen(
                    onOpenControl = { activeHub = AikoHub.CONTROL },
                    onOpenSettings = { activeHub = AikoHub.SETTINGS }
                )
                AikoHub.CONTROL -> AikoControlHubScreen(
                    onRequestNotifications = onRequestNotifications
                )
                AikoHub.LAB -> AikoLabHubScreen()
                AikoHub.AUTOMATE -> AikoAutomateHubScreen()
                AikoHub.SETTINGS -> AikoSettingsHubScreen(
                    settings = settings,
                    onRequestNotifications = onRequestNotifications
                )
            }
        }
    }
}
