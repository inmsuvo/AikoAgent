package com.suvo.aiko.app.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest
import com.suvo.aiko.app.bots.AikoGroupMessage
import com.suvo.aiko.app.bots.GroupChatViewModel
import com.suvo.aiko.app.bots.GroupStreamingBubble
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.app.ui.shell.InlineToolApprovalCard
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.infra.shape.G2BubbleShape
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.motion.springSquish

@Composable
internal fun GroupChatScreen(
    groupId: String,
    onBack: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val viewModel = pageViewModel<GroupChatViewModel>()
    LaunchedEffect(groupId) {
        viewModel.bindGroup(groupId)
    }

    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val messages = uiState.group?.messages.orEmpty()

    LaunchedEffect(messages.size, uiState.streamingBubble?.partialText?.length) {
        val count = messages.size + if (uiState.streamingBubble != null) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    val title = uiState.group?.title ?: "Group Chat"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        AikoFloatingTopBar(
            left = {
                AikoCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
            },
            center = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
        AikoHairlineDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                GroupMessageRow(msg)
            }
            uiState.streamingBubble?.let { streaming ->
                item(key = "streaming_${streaming.bot.id}") {
                    StreamingBotRow(streaming)
                }
            }
        }

        val toolReq = uiState.pendingApproval as? ApprovalRequest.ToolExecution
        if (toolReq != null) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                InlineToolApprovalCard(
                    request = toolReq,
                    botLabel = uiState.pendingApprovalBotName,
                    onAllow = { viewModel.resolveApproval(ApprovalDecision.Allow) },
                    onDeny = { viewModel.resolveApproval(ApprovalDecision.Deny) },
                )
            }
        }

        if (uiState.members.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.members, key = { it.id }) { member ->
                    val accent = Color(member.accentHex)
                    AikoLightPill(
                        containerColor = accent.copy(alpha = 0.14f),
                        onClick = { viewModel.insertMention(member.handle) },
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

        AikoHairlineDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(G2CapsuleShape())
                    .background(colors.surfacePill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (uiState.inputText.isEmpty()) {
                    Text(
                        text = "Message group or @mention a bot…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = uiState.inputText,
                    onValueChange = { viewModel.updateInput(it) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val sendInter = remember { MutableInteractionSource() }
            val canSend = uiState.inputText.isNotBlank()
            val ctaBg = when {
                uiState.isRunning -> colors.dangerContainer
                canSend -> colors.primaryCta
                else -> colors.surfacePill
            }
            val ctaFg = when {
                uiState.isRunning -> colors.danger
                canSend -> colors.onPrimaryCta
                else -> colors.textSecondary
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .springSquish(sendInter, 0.88f)
                    .clip(CircleShape)
                    .background(ctaBg)
                    .clickable(
                        interactionSource = sendInter,
                        indication = null,
                        enabled = uiState.isRunning || canSend,
                        onClick = { if (uiState.isRunning) viewModel.stopRun() else viewModel.sendMessage() },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (uiState.isRunning) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                    contentDescription = if (uiState.isRunning) "Stop" else "Send",
                    tint = ctaFg,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun GroupMessageRow(msg: AikoGroupMessage) {
    val colors = AikoThemeTokens.colors
    val accent = Color(msg.accentHex)
    if (msg.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .clip(G2BubbleShape(20.dp))
                    .background(colors.userBubble)
                    .border(0.6.dp, colors.border.copy(alpha = 0.6f), G2BubbleShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onUserBubble,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f)),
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
                    color = colors.textPrimary,
                )
                Text(
                    text = msg.senderHandle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            if (msg.isError) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(G2CardShape(12.dp))
                        .background(colors.dangerContainer)
                        .padding(12.dp),
                ) {
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger,
                    )
                }
            } else {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun StreamingBotRow(streaming: GroupStreamingBubble) {
    val colors = AikoThemeTokens.colors
    val accent = Color(streaming.bot.accentHex)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 2.dp,
                color = accent,
            )
            Text(
                text = "${streaming.bot.name} (${streaming.bot.handle}) · ${streaming.statusLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (streaming.partialText.isNotBlank()) {
            Text(
                text = streaming.partialText,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = colors.textPrimary,
            )
        }
    }
}
