package com.suvo.aiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*

@Composable
fun BotsScreen(
    vm: AikoViewModel,
    onOpenBotDm: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenTeachByDemo: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val state by vm.state.collectAsState()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var showCreateBot by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }

    val filteredBots = remember(state.bots, query) {
        state.bots.filter {
            query.isBlank() || it.name.contains(query, true) || it.handle.contains(query, true)
        }.sortedByDescending { it.pinned }
    }
    val filteredGroups = remember(state.groups, query) {
        state.groups.filter {
            query.isBlank() || it.title.contains(query, true) || it.description.contains(query, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.canvas).imePadding()) {
        AikoTopBar(
            center = { Text("Bots & Groups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = { AikoCircleIconBtn(Icons.Rounded.Add, "Create Bot", onClick = { showCreateBot = true }) },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "search") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfacePill)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Search bots or groups…", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                            cursorBrush = SolidColor(c.accent),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "filters") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Bots", "Groups").forEach { tab ->
                        val sel = filter == tab
                        AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { filter = tab }) {
                            Text(tab, style = MaterialTheme.typography.labelMedium, color = if (sel) c.onPrimaryCta else c.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                    }
                }
            }

            item(key = "teach_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accentContainer)
                        .clickable(onClick = onOpenTeachByDemo)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Teach by Demo", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("${state.playbooks.size} recorded playbooks ready for Virtual Display", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.accent)
                }
            }

            if (filter == "All" || filter == "Groups") {
                item(key = "groups_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Group Chats (${filteredGroups.size})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        AikoPill(onClick = { showCreateGroup = true }) {
                            Text("+ Group", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                items(filteredGroups, key = { it.id }) { grp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surface)
                            .clickable { onOpenGroup(grp.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(grp.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text("${grp.memberBotIds.size} bots · ${grp.description}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.deleteGroup(grp.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Group", tint = c.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (filter == "All" || filter == "Bots") {
                item(key = "bots_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Bot Roster (${filteredBots.size})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        AikoPill(onClick = { showCreateBot = true }) {
                            Text("+ Bot", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                items(filteredBots, key = { it.id }) { bot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surface)
                            .clickable { onOpenBotDm(bot.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(bot.accentHex).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bot.name.take(1).uppercase(), color = Color(bot.accentHex), fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${bot.name} ${bot.handle}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text(bot.tagline, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.togglePinBot(bot.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (bot.pinned) c.accent else c.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        if (!bot.builtIn) {
                            IconButton(onClick = { vm.deleteBot(bot.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateBot) {
        var name by remember { mutableStateOf("") }
        var handle by remember { mutableStateOf("") }
        var tagline by remember { mutableStateOf("") }
        var prompt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateBot = false },
            title = { Text("Create Custom Bot") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("@handle") }, singleLine = true)
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true)
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("System Prompt") }, maxLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createBot(name, handle, tagline, prompt, 0xFF06B6D4L)
                    showCreateBot = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateBot = false }) { Text("Cancel") } },
        )
    }

    if (showCreateGroup) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        val selected = remember { mutableStateListOf("aiko_core", "aiko_operator") }
        AlertDialog(
            onDismissRequest = { showCreateGroup = false },
            title = { Text("Create Multi-Bot Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Group Title") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    state.bots.forEach { b ->
                        val checked = b.id in selected
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) selected.remove(b.id) else selected.add(b.id)
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { if (it) selected.add(b.id) else selected.remove(b.id) })
                            Text("${b.name} (${b.handle})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createGroup(title, desc, selected.toList())
                    showCreateGroup = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateGroup = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun GroupChatScreen(
    vm: AikoViewModel,
    groupId: String,
    onBack: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val state by vm.state.collectAsState()
    val group = state.groups.firstOrNull { it.id == groupId }
    val members = state.bots.filter { b -> group?.memberBotIds?.contains(b.id) == true }
    val messages = state.groupMessages[groupId].orEmpty()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(group?.title ?: "Group Chat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    Text("${members.size} bots", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
            },
            right = { AikoCircleIconBtn(Icons.Rounded.DeleteOutline, "Clear", onClick = { vm.clearGroup(groupId) }) },
        )
        AikoDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(messages, key = { it.id }) { msg -> ChatMessageBubble(msg) }
            if (state.isGroupRunning) {
                item(key = "grp_running") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = c.accent)
                            Text(
                                state.activeToolLabel.ifBlank { "Bots responding…" },
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                            )
                        }
                        if (state.streamingText.isNotBlank()) {
                            Box(
                                modifier = Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).padding(12.dp),
                            ) {
                                Text(state.streamingText, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        state.pendingApproval?.let { req ->
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                InlineApprovalCard(req, onAllow = { vm.resolveApproval(true) }, onDeny = { vm.resolveApproval(false) })
            }
        }
        state.pendingQuestion?.let { uq ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("${uq.botName} asks:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.accent)
                Text(uq.question, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uq.options.forEach { opt ->
                        AikoPill(bg = c.surfacePill, onClick = { vm.resolveUserQuestion(opt) }) {
                            Text(opt, style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }

        if (members.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(members, key = { it.id }) { m ->
                    val accent = Color(m.accentHex)
                    AikoPill(bg = accent.copy(alpha = 0.15f), onClick = { input = "$input${m.handle} " }) {
                        Text(m.handle, style = MaterialTheme.typography.labelMedium, color = accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }

        AikoDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).background(c.surfacePill).padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (input.isEmpty()) Text("Message group or @mention a bot…", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(c.accent),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val canSend = input.isNotBlank()
            AikoCircleIconBtn(
                icon = if (state.isGroupRunning) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                contentDescription = if (state.isGroupRunning) "Stop" else "Send",
                tint = if (state.isGroupRunning) c.danger else if (canSend) c.onPrimaryCta else c.textSecondary,
                bg = if (state.isGroupRunning) c.dangerContainer else if (canSend) c.primaryCta else c.surfacePill,
                onClick = {
                    if (state.isGroupRunning) vm.stopGroup()
                    else if (canSend) {
                        val txt = input
                        input = ""
                        vm.sendGroupMessage(groupId, txt)
                    }
                },
            )
        }
    }
}
