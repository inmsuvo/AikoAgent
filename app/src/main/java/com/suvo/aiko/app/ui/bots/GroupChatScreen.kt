package com.suvo.aiko.app.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest
import com.suvo.aiko.app.bots.AikoGroupMessage
import com.suvo.aiko.app.bots.GroupChatViewModel
import com.suvo.aiko.app.bots.GroupStreamingBubble
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.PageChromeMenuItem
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.home.InlineToolApprovalCard
import com.suvo.aiko.app.ui.nav.TopBarActionSpec
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import androidx.compose.material.icons.rounded.DeleteOutline
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.screen.AikoLocalBackdropContainer

@Composable
internal fun GroupChatScreen(
    groupId: String,
    onBack: () -> Unit,
) {
    val viewModel = pageViewModel<GroupChatViewModel>()
    LaunchedEffect(groupId) {
        viewModel.bindGroup(groupId)
    }

    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val messages = uiState.group?.messages.orEmpty()

    LaunchedEffect(messages.size, uiState.streamingBubble?.partialText?.length) {
        val target = (messages.size + if (uiState.streamingBubble != null) 1 else 0).coerceAtLeast(1) - 1
        listState.animateScrollToItem(target)
    }

    val title = uiState.group?.title ?: "Group Chat"
    val chrome = remember(title, onBack) {
        PageChromeContribution(
            titleContent = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            actionsVisible = true,
            topBarLoad = TopBarLoad.None,
            leftAction = TopBarActionSpec(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
            ),
            menuItems = listOf(
                PageChromeMenuItem(
                    key = "clear_group",
                    title = "Clear Thread",
                    onClick = { viewModel.clearHistory() },
                ),
            ),
        )
    }
    // Custom AikoFloatingTopBar handles header

    AikoLocalBackdropContainer(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoThemeTokens.colors.canvas),
    ) { backdropMod ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(backdropMod)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
        // Message stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                top = 84.dp,
                bottom = 12.dp,
                start = 14.dp,
                end = 14.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                GroupMessageBubble(msg)
            }
            uiState.streamingBubble?.let { streaming ->
                item(key = "streaming_${streaming.bot.id}") {
                    StreamingBotBubble(streaming)
                }
            }
        }

        // Inline Allow / Deny approval card when a group bot requests tool execution
        val toolReq = uiState.pendingApproval as? ApprovalRequest.ToolExecution
        InlineToolApprovalCard(
            request = toolReq,
            botLabel = uiState.pendingApprovalBotName,
            onAllow = { viewModel.resolveApproval(ApprovalDecision.Allow) },
            onDeny = { viewModel.resolveApproval(ApprovalDecision.Deny) },
        )

        // Quick @mention chips bar
        if (uiState.members.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.members, key = { it.id }) { member ->
                    val accent = Color(member.accentHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.14f),
                        modifier = Modifier.clickable { viewModel.insertMention(member.handle) },
                    ) {
                        Text(
                            text = member.handle,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        // Composer row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = { viewModel.updateInput(it) },
                placeholder = { Text("Message group or @mention a bot…") },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f),
            )
            if (uiState.isRunning) {
                FilledIconButton(
                    onClick = { viewModel.stopRun() },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                }
            } else {
                FilledIconButton(
                    onClick = { viewModel.sendMessage() },
                    enabled = uiState.inputText.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }
            AikoFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                left = {
                    AikoCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                },
                center = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AikoThemeTokens.colors.textPrimary,
                    )
                },
                right = {
                    AikoCircleIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear Thread",
                        onClick = { viewModel.clearHistory() },
                    )
                },
            )
        }
    }
}

@Composable
private fun GroupMessageBubble(msg: AikoGroupMessage) {
    val accent = Color(msg.accentHex)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
    ) {
        if (!msg.isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f))
                        .border(1.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = msg.senderName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = msg.senderName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = msg.senderHandle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = if (msg.isUser) 18.dp else 6.dp,
                topEnd = if (msg.isUser) 6.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            ),
            color = when {
                msg.isError -> MaterialTheme.colorScheme.errorContainer
                msg.isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    msg.isError -> MaterialTheme.colorScheme.onErrorContainer
                    msg.isUser -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun StreamingBotBubble(streaming: GroupStreamingBubble) {
    val accent = Color(streaming.bot.accentHex)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accent,
                )
                Text(
                    text = "${streaming.bot.name} (${streaming.bot.handle}) · ${streaming.statusLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (streaming.partialText.isNotBlank()) {
                Text(
                    text = streaming.partialText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
