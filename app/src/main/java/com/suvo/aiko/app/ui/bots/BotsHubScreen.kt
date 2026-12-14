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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.bots.AikoBotProfile
import com.suvo.aiko.app.bots.AikoBotRepository
import com.suvo.aiko.app.bots.AikoGroupThread
import com.suvo.aiko.app.demo.TeachByDemoRecorder
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.PageChromeMenuItem
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.nav.TopBarActionSpec
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoTheme
import com.suvo.aiko.app.ui.shell.AikoThemeTokens

private enum class HubFilter { ALL, BOTS, GROUPS }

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
    LaunchedEffect(Unit) {
        AikoBotRepository.ensureLoaded()
        TeachByDemoRecorder.ensureLoaded()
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

    val chrome = remember(onBack) {
        PageChromeContribution(
            titleContent = {
                Text(
                    text = "Aiko Bots & Groups",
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
                    key = "new_bot",
                    title = "New Custom Bot",
                    onClick = { showCreateBotDialog = true },
                ),
                PageChromeMenuItem(
                    key = "new_group",
                    title = "New Multi-Bot Group",
                    onClick = { showCreateGroupDialog = true },
                ),
                PageChromeMenuItem(
                    key = "teach_demo",
                    title = "Teach by Demo",
                    onClick = onOpenTeachByDemo,
                ),
            ),
        )
    }
    // Custom AikoFloatingTopBar handles header cleanly without outer screen chrome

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoThemeTokens.colors.canvas),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
            contentPadding = PaddingValues(
                top = 60.dp,
            bottom = 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search bots, @handles, or groups…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = filter == HubFilter.ALL,
                    onClick = { filter = HubFilter.ALL },
                    label = { Text("All") },
                )
                FilterChip(
                    selected = filter == HubFilter.BOTS,
                    onClick = { filter = HubFilter.BOTS },
                    label = { Text("Bots (${bots.size})") },
                )
                FilterChip(
                    selected = filter == HubFilter.GROUPS,
                    onClick = { filter = HubFilter.GROUPS },
                    label = { Text("Groups (${groups.size})") },
                )
            }
        }

        item {
            TeachByDemoBannerCard(
                isRecording = isRecordingDemo,
                demoCount = savedDemos.size,
                onClick = onOpenTeachByDemo,
            )
        }

        if (filter == HubFilter.ALL || filter == HubFilter.GROUPS) {
            item {
                SectionHeaderRow(
                    title = "Multi-Bot Group Chats",
                    actionLabel = "+ Group",
                    onAction = { showCreateGroupDialog = true },
                )
            }
            items(filteredGroups, key = { it.id }) { group ->
                GroupThreadCard(
                    group = group,
                    allBots = bots,
                    onClick = { onOpenGroup(group.id) },
                    onDelete = { AikoBotRepository.deleteGroup(group.id) },
                )
            }
        }

        if (filter == HubFilter.ALL || filter == HubFilter.BOTS) {
            item {
                SectionHeaderRow(
                    title = "Direct Message Bots",
                    actionLabel = "+ Bot",
                    onAction = { showCreateBotDialog = true },
                )
            }
            items(filteredBots, key = { it.id }) { bot ->
                BotDmCard(
                    bot = bot,
                    isActive = bot.id == activeBotId,
                    onClick = {
                        AikoBotRepository.selectActiveBotForDm(bot.id)
                        onOpenBotDm(bot)
                    },
                    onTogglePin = { AikoBotRepository.togglePinBot(bot.id) },
                    onDelete = if (bot.isBuiltIn) null else ({ AikoBotRepository.deleteBot(bot.id) }),
                )
            }
        }
    }

        AikoFloatingTopBar(
            modifier = Modifier.align(Alignment.TopCenter),
            left = {
                if (!embeddedInShell) {
                    AikoCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                } else {
                    Text(
                        text = "Bots & Groups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AikoThemeTokens.colors.textPrimary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            },
            center = {
                if (!embeddedInShell) {
                    Text(
                        text = "Bots & Groups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AikoThemeTokens.colors.textPrimary,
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
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.clickable(onClick = onAction),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = actionLabel.removePrefix("+ "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun TeachByDemoBannerCard(
    isRecording: Boolean,
    demoCount: Int,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isRecording) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.FiberManualRecord,
                contentDescription = null,
                tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRecording) "Recording Teach-by-Demo…" else "Teach by Demo Recorder",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (isRecording) {
                        "Tap to view captured steps or stop & save playbook"
                    } else {
                        "Record real taps & typing ($demoCount saved) and replay on Virtual Display"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BotDmCard(
    bot: AikoBotProfile,
    isActive: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val accent = Color(bot.accentHex)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp,
                color = if (isActive) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.5.dp, accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = bot.badgeLetter,
                    style = MaterialTheme.typography.titleMedium,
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = bot.handle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                    if (isActive) {
                        Text(
                            text = "· Active DM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Text(
                    text = bot.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pin",
                    tint = if (bot.isPinned) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete bot",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupThreadCard(
    group: AikoGroupThread,
    allBots: List<AikoBotProfile>,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val members = group.memberBotIds.mapNotNull { id -> allBots.firstOrNull { it.id == id } }
    val lastMsg = group.messages.lastOrNull()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = lastMsg?.let { "${it.senderName}: ${it.content}" } ?: group.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete group",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(members, key = { it.id }) { m ->
                    val c = Color(m.accentHex)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = m.handle,
                            style = MaterialTheme.typography.labelSmall,
                            color = c,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
        title = { Text("Create Custom Bot", style = MaterialTheme.typography.headlineSmall) },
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
                                .size(28.dp)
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
        title = { Text("New Multi-Bot Group", style = MaterialTheme.typography.headlineSmall) },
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
