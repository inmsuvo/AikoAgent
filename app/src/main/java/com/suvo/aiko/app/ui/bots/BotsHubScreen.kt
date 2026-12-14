package com.suvo.aiko.app.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.app.bots.AikoGroupThread
import com.suvo.aiko.app.demo.TeachByDemoRecorder
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class HubFilter(val label: String) {
    ALL("All"),
    BOTS("Bots"),
    GROUPS("Groups"),
}

@Composable
internal fun BotsHubContent(
    onOpenBotDm: (AikoBotProfile) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenTeachByDemo: () -> Unit,
) {
    BotsHubScreen(
        onBack = {},
        onOpenBotDm = onOpenBotDm,
        onOpenGroup = onOpenGroup,
        onOpenTeachByDemo = onOpenTeachByDemo,
        embeddedInShell = true,
    )
}

@Composable
internal fun BotsHubScreen(
    onBack: () -> Unit,
    onOpenBotDm: (AikoBotProfile) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenTeachByDemo: () -> Unit,
    embeddedInShell: Boolean = false,
) {
    val colors = AikoThemeTokens.colors
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            AikoBotRepository.ensureLoaded()
            TeachByDemoRecorder.ensureLoaded()
        }
    }

    val bots by AikoBotRepository.bots.collectAsState()
    val activeBotId by AikoBotRepository.activeBotId.collectAsState()
    val groups by AikoBotRepository.groups.collectAsState()
    val isRecordingDemo by TeachByDemoRecorder.isRecording.collectAsState()
    val savedDemos by TeachByDemoRecorder.savedDemos.collectAsState()

    var filter by remember { mutableStateOf(HubFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateBotDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()
    val filteredBots = remember(bots, q) {
        bots.filter {
            q.isEmpty() || it.name.lowercase().contains(q) ||
                it.handle.lowercase().contains(q) || it.tagline.lowercase().contains(q)
        }.sortedByDescending { it.isPinned }
    }
    val filteredGroups = remember(groups, q) {
        groups.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.description.lowercase().contains(q)
        }.sortedByDescending { it.updatedAtMs }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
    ) {
        AikoFloatingTopBar(
            left = {
                if (!embeddedInShell) {
                    AikoCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                } else {
                    Text(
                        text = "Bots & Groups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            },
            center = {
                if (!embeddedInShell) {
                    Text(
                        text = "Bots & Groups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                }
            },
            right = {
                AikoCircleIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "New Bot",
                    onClick = { showCreateBotDialog = true },
                )
            },
        )
        AikoHairlineDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "search_and_filter") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(G2CapsuleShape())
                            .background(colors.surfacePill)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search bots, @handles, or groups…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HubFilter.entries.forEach { tab ->
                            val selected = filter == tab
                            val label = when (tab) {
                                HubFilter.ALL -> "All"
                                HubFilter.BOTS -> "Bots (${bots.size})"
                                HubFilter.GROUPS -> "Groups (${groups.size})"
                            }
                            AikoLightPill(
                                containerColor = if (selected) colors.primaryCta else colors.surfacePill,
                                onClick = { filter = tab },
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) colors.onPrimaryCta else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
                AikoHairlineDivider()
            }

            item(key = "teach_demo_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTeachByDemo)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingDemo) colors.dangerContainer else colors.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = if (isRecordingDemo) colors.danger else colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRecordingDemo) "Recording Teach-by-Demo…" else "Teach by Demo Recorder",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = if (isRecordingDemo) {
                                "Tap to view captured steps or stop & save"
                            } else {
                                "Record taps & typing (${savedDemos.size} saved) for Virtual Display replay"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                AikoHairlineDivider()
            }

            if (filter == HubFilter.ALL || filter == HubFilter.GROUPS) {
                item(key = "groups_hdr") {
                    FlatSectionHeader(
                        title = "Multi-Bot Group Chats",
                        actionLabel = "Group",
                        onAction = { showCreateGroupDialog = true },
                    )
                }
                items(filteredGroups, key = { it.id }) { group ->
                    GroupThreadFlatRow(
                        group = group,
                        allBots = bots,
                        onClick = { onOpenGroup(group.id) },
                        onDelete = { AikoBotRepository.deleteGroup(group.id) },
                    )
                    AikoHairlineDivider()
                }
            }

            if (filter == HubFilter.ALL || filter == HubFilter.BOTS) {
                item(key = "bots_hdr") {
                    FlatSectionHeader(
                        title = "Direct Message Bots",
                        actionLabel = "Bot",
                        onAction = { showCreateBotDialog = true },
                    )
                }
                items(filteredBots, key = { it.id }) { bot ->
                    BotDmFlatRow(
                        bot = bot,
                        isActive = bot.id == activeBotId,
                        onClick = {
                            AikoBotRepository.selectActiveBotForDm(bot.id)
                            onOpenBotDm(bot)
                        },
                        onTogglePin = { AikoBotRepository.togglePinBot(bot.id) },
                        onDelete = if (bot.isBuiltIn) null else ({ AikoBotRepository.deleteBot(bot.id) }),
                    )
                    AikoHairlineDivider()
                }
            }
        }
    }

    if (showCreateBotDialog) {
        CreateBotDialog(
            onDismiss = { showCreateBotDialog = false },
            onCreate = { name, handle, tagline, prompt, accent ->
                AikoBotRepository.upsertBot(name, handle, tagline, prompt, accent)
                showCreateBotDialog = false
            },
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            bots = bots,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { title, desc, memberIds ->
                val created = AikoBotRepository.createGroup(title, desc, memberIds)
                showCreateGroupDialog = false
                onOpenGroup(created.id)
            },
        )
    }
}

@Composable
private fun FlatSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
        )
        AikoLightPill(
            containerColor = colors.accentContainer,
            onClick = onAction,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = colors.onAccentContainer,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onAccentContainer,
                )
            }
        }
    }
}

@Composable
private fun BotDmFlatRow(
    bot: AikoBotProfile,
    isActive: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = AikoThemeTokens.colors
    val accent = Color(bot.accentHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(if (isActive) 1.5.dp else 0.7.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = bot.badgeLetter,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = bot.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = bot.handle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
                if (isActive) {
                    Text(
                        text = "· Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Text(
                text = bot.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pin",
                tint = if (bot.isPinned) accent else colors.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp),
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete bot",
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun GroupThreadFlatRow(
    group: AikoGroupThread,
    allBots: List<AikoBotProfile>,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    val members = group.memberBotIds.mapNotNull { id -> allBots.firstOrNull { it.id == id } }
    val lastMsg = group.messages.lastOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = lastMsg?.let { "${it.senderName}: ${it.content}" } ?: group.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete group",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (members.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(members, key = { it.id }) { m ->
                    val c = Color(m.accentHex)
                    AikoLightPill(containerColor = c.copy(alpha = 0.14f)) {
                        Text(
                            text = m.handle,
                            style = MaterialTheme.typography.labelSmall,
                            color = c,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateBotDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, handle: String, tagline: String, prompt: String, accentHex: Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    val palette = listOf(0xFF7C4DFFL, 0xFF00BFA5L, 0xFF2979FFL, 0xFFFF9100L, 0xFFE91E63L)
    var selectedAccent by remember { mutableStateOf(palette.first()) }

    AikoDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Bot", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bot Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("@handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Short Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val selected = selectedAccent == hex
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { selectedAccent = hex },
                        )
                    }
                }
            }
        },
        actions = {
            AikoDialogButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
            AikoDialogButton(
                text = "Create",
                onClick = { onCreate(name, handle, tagline, prompt, selectedAccent) },
                isPrimary = true,
            )
        },
    )
}

@Composable
private fun CreateGroupDialog(
    bots: List<AikoBotProfile>,
    onDismiss: () -> Unit,
    onCreate: (title: String, description: String, memberIds: List<String>) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf("aiko_core", "aiko_operator") }

    AikoDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("New Multi-Bot Group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp))
                Text("Select Bots:", style = MaterialTheme.typography.labelLarge)
                bots.forEach { bot ->
                    val checked = selectedIds.contains(bot.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(bot.id) else selectedIds.add(bot.id)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (!selectedIds.contains(bot.id)) selectedIds.add(bot.id)
                                } else {
                                    selectedIds.remove(bot.id)
                                }
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = Color(bot.accentHex),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("${bot.name} (${bot.handle})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        actions = {
            AikoDialogButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
            AikoDialogButton(
                text = "Create Group",
                onClick = { onCreate(title, desc, selectedIds.toList()) },
                isPrimary = true,
            )
        },
    )
}
