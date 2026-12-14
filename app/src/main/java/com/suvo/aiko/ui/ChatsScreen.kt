package com.suvo.aiko.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.harness.AgentModel

@Composable
fun ChatsInboxScreen(
    state: AikoUiState,
    onOpenBot: (String) -> Unit,
    onResolveApproval: (String, AgentModel.ApprovalChoice) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoDesign.BgCanvas),
        contentPadding = PaddingValues(AikoDesign.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(AikoDesign.SpaceSm)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AikoDesign.SpaceXs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Aiko", style = MaterialTheme.typography.headlineSmall)
                StatusPill(
                    text = if (state.virtualDisplayId > 0) "VD #${state.virtualDisplayId}" else "Idle",
                    active = state.virtualDisplayId > 0
                )
            }
        }

        if (state.pendingApprovals.isNotEmpty()) {
            items(state.pendingApprovals, key = { it.id }) { approval ->
                ApprovalCard(approval = approval, onResolve = onResolveApproval)
            }
        }

        items(state.bots, key = { it.id }) { bot ->
            val interaction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .springSquish(interaction)
                    .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                    .background(AikoDesign.BgSurface)
                    .border(1.dp, AikoDesign.BorderSubtle, RoundedCornerShape(AikoDesign.RadiusMd))
                    .clickable(interactionSource = interaction, indication = null) {
                        onOpenBot(bot.id)
                    }
                    .padding(AikoDesign.SpaceMd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (bot.pinned) AikoDesign.AccentPrimary else AikoDesign.BgElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (bot.pinned) Icons.Rounded.AutoAwesome else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (bot.pinned) AikoDesign.BgCanvas else AikoDesign.AccentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(AikoDesign.SpaceSm))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bot.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(8.dp))
                        Text(bot.roleTag, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = bot.lastPreview ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ChatDetailScreen(
    bot: AgentModel.BotProfile,
    messages: List<AgentModel.AgentMessage>,
    approvals: List<AgentModel.PendingApproval>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onResolveApproval: (String, AgentModel.ApprovalChoice) -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoDesign.BgCanvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AikoDesign.TopBarHeight)
                .background(AikoDesign.BgSurface)
                .padding(horizontal = AikoDesign.SpaceXs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = AikoDesign.TextPrimary)
            }
            Column {
                Text(bot.name, style = MaterialTheme.typography.titleMedium)
                Text(bot.roleTag, style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(AikoDesign.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(AikoDesign.SpaceSm)
        ) {
            items(approvals.filter { it.botId == bot.id }, key = { it.id }) { approval ->
                ApprovalCard(approval = approval, onResolve = onResolveApproval)
            }

            items(messages, key = { it.id }) { msg ->
                MessageBubble(msg)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AikoDesign.BgSurface)
                .padding(AikoDesign.SpaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message ${bot.name}...", style = MaterialTheme.typography.labelMedium) },
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(AikoDesign.RadiusLg),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AikoDesign.AccentPrimary,
                    unfocusedBorderColor = AikoDesign.BorderSubtle,
                    focusedContainerColor = AikoDesign.BgCanvas,
                    unfocusedContainerColor = AikoDesign.BgCanvas
                )
            )
            Spacer(Modifier.width(AikoDesign.SpaceXs))
            val sendInteraction = remember { MutableInteractionSource() }
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSend(draft)
                        draft = ""
                    }
                },
                modifier = Modifier
                    .size(AikoDesign.ButtonHeight)
                    .springSquish(sendInteraction)
                    .clip(CircleShape)
                    .background(AikoDesign.AccentPrimary)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = AikoDesign.BgCanvas)
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: AgentModel.AgentMessage) {
    val isUser = msg.role == AgentModel.Role.USER
    val isTool = msg.role == AgentModel.Role.TOOL

    if (isTool) {
        var expanded by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AikoDesign.RadiusSm))
                .background(AikoDesign.BgElevated)
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Tool: ${msg.toolName ?: "exec"}",
                style = MaterialTheme.typography.labelSmall,
                color = AikoDesign.AccentPrimary
            )
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                .background(if (isUser) AikoDesign.AccentPrimary else AikoDesign.BgSurface)
                .border(
                    width = if (isUser) 0.dp else 1.dp,
                    color = AikoDesign.BorderSubtle,
                    shape = RoundedCornerShape(AikoDesign.RadiusMd)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) AikoDesign.BgCanvas else AikoDesign.TextPrimary
            )
        }
    }
}

@Composable
fun ApprovalCard(
    approval: AgentModel.PendingApproval,
    onResolve: (String, AgentModel.ApprovalChoice) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AikoDesign.RadiusMd))
            .background(AikoDesign.BgElevated)
            .border(1.dp, AikoDesign.AccentWarn, RoundedCornerShape(AikoDesign.RadiusMd))
            .padding(AikoDesign.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = AikoDesign.AccentWarn, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Approval Required: ${approval.toolName}", style = MaterialTheme.typography.titleMedium)
        }
        Text(approval.payloadPreview, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text("Recommendation: ${approval.recommendation}", style = MaterialTheme.typography.labelMedium, color = AikoDesign.AccentOk)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onResolve(approval.id, AgentModel.ApprovalChoice.ALLOW_ONCE) },
                colors = ButtonDefaults.buttonColors(containerColor = AikoDesign.AccentPrimary)
            ) {
                Text("Allow once", color = AikoDesign.BgCanvas)
            }
            OutlinedButton(onClick = { onResolve(approval.id, AgentModel.ApprovalChoice.ALWAYS_ALLOW) }) {
                Text("Always")
            }
            OutlinedButton(onClick = { onResolve(approval.id, AgentModel.ApprovalChoice.DENY) }) {
                Text("Deny", color = AikoDesign.AccentDanger)
            }
        }
    }
}

@Composable
fun StatusPill(text: String, active: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AikoDesign.RadiusPill))
            .background(if (active) AikoDesign.AccentOk.copy(alpha = 0.16f) else AikoDesign.BgElevated)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) AikoDesign.AccentOk else AikoDesign.TextSecondary
        )
    }
}
