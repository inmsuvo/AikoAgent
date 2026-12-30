package com.suvo.aiko.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.conversation.AikoCheckpoint
import com.suvo.aiko.conversation.AikoConversationBranchTree
import com.suvo.aiko.conversation.AikoConversationDb
import com.suvo.aiko.conversation.AikoConversationSearchResult
import com.suvo.aiko.conversation.AikoTurnBranchState
import com.suvo.aiko.core.llm.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AikoChatHubScreen(
    onOpenControl: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine by AikoEngine.state.collectAsState()
    var draft by rememberSaveable { mutableStateOf("") }
    var showConversations by remember { mutableStateOf(false) }
    var showCheckpoints by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<AikoConversationSearchResult>>(emptyList()) }
    var turnBranches by remember { mutableStateOf<Map<Int, AikoTurnBranchState>>(emptyMap()) }
    var checkpoints by remember { mutableStateOf<List<AikoCheckpoint>>(emptyList()) }
    var checkpointLabel by remember { mutableStateOf("") }
    var branchRefreshTick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    val activeTitle = engine.conversations
        .firstOrNull { it.id == engine.activeConversationId }
        ?.title
        ?.ifBlank { "Aiko" }
        ?: "Aiko"

    LaunchedEffect(engine.messages.size, engine.streamingText.length) {
        val total = engine.messages.size + if (engine.isRunning) 1 else 0
        if (total > 0) {
            listState.scrollToItem(total - 1)
        }
    }

    LaunchedEffect(engine.activeConversationId, engine.messages.size, engine.isRunning, branchRefreshTick) {
        val convId = engine.activeConversationId
        if (convId <= 0L) {
            turnBranches = emptyMap()
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.IO) {
            val db = AikoConversationDb.get(ctx)
            if (!engine.isRunning) {
                db.syncConversation(
                    conversationId = convId.toString(),
                    title = activeTitle,
                    messages = engine.messages
                )
            }
            val family = db.getFamily(convId.toString())
            AikoConversationBranchTree.computeTurnBranches(
                currentConversationId = convId.toString(),
                turnCount = engine.messages.size,
                family = family
            )
        }
        turnBranches = computed
    }

    LaunchedEffect(showConversations, searchQuery, engine.conversations.size, branchRefreshTick) {
        if (!showConversations) return@LaunchedEffect
        searchResults = withContext(Dispatchers.IO) {
            AikoConversationDb.get(ctx).search(searchQuery)
        }
    }

    LaunchedEffect(showCheckpoints, engine.activeConversationId, branchRefreshTick) {
        if (!showCheckpoints || engine.activeConversationId <= 0L) return@LaunchedEffect
        checkpoints = withContext(Dispatchers.IO) {
            AikoConversationDb.get(ctx).listCheckpoints(engine.activeConversationId.toString())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = { showConversations = true }) {
                    Icon(Icons.Outlined.Forum, contentDescription = "Chats")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = engine.activeProvider?.let { "${it.name} • ${it.model}" }
                        ?: "No provider configured"
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (engine.activeConversationId > 0L) {
                    IconButton(
                        onClick = { showCheckpoints = true },
                        enabled = !engine.isRunning
                    ) {
                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Checkpoints")
                    }
                }
                AssistChip(
                    onClick = onOpenSettings,
                    label = {
                        Text(if (engine.activeProvider != null) "Models" else "Add Key")
                    }
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = { AikoEngine.newConversation() },
                    enabled = !engine.isRunning
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New Chat")
                }
            }
        }

        if (engine.isRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else {
            HorizontalDivider()
        }

        // Error banner
        engine.lastError?.let { err ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    IconButton(onClick = { AikoEngine.clearError() }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Tool approval card
        engine.pendingApproval?.let { req ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Approve tool: ${req.toolName} (${req.risk.name})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    if (req.summary.isNotBlank()) {
                        Text(
                            text = req.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { AikoEngine.resolveApproval(true) }) { Text("Approve") }
                        OutlinedButton(onClick = { AikoEngine.resolveApproval(false) }) { Text("Deny") }
                    }
                }
            }
        }

        // Message stream
        if (engine.messages.isEmpty() && !engine.isRunning) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (engine.activeProvider == null) "Connect a model to start" else "Ready",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (engine.activeProvider == null) {
                            "Add an OpenAI-compatible API key (OpenAI, DeepSeek, Groq, OpenRouter, or local Ollama) in Settings."
                        } else {
                            "Tools ready: web search, HTTP fetch, device time, and SQLite memory (${engine.memories.size} saved)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (engine.activeProvider == null) {
                            Button(onClick = onOpenSettings) { Text("Configure Provider") }
                        }
                        OutlinedButton(onClick = onOpenControl) { Text("Permissions") }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(engine.messages) { index, msg ->
                    ChatMessageBubble(
                        msg = msg,
                        branchState = turnBranches[index],
                        canFork = !engine.isRunning && engine.activeConversationId > 0L,
                        onFork = {
                            AikoEngine.forkConversationAtTurn(index) { newId ->
                                if (newId != null) {
                                    scope.launch(Dispatchers.Main) {
                                        branchRefreshTick++
                                        Toast.makeText(ctx, "Forked branch #$newId", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        onSwitchBranch = { targetId ->
                            targetId.toLongOrNull()?.let { id ->
                                AikoEngine.selectConversation(id)
                                branchRefreshTick++
                            }
                        }
                    )
                }

                if (engine.isRunning) {
                    item(key = "live_stream") {
                        LiveStreamingCard(
                            reasoning = engine.streamingReasoning,
                            text = engine.streamingText,
                            toolStatus = engine.activeToolStatus,
                            isPaused = engine.isPaused
                        )
                    }
                }
            }
        }

        // Composer bar
        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message Aiko...") },
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    enabled = !engine.isRunning
                )

                if (engine.isRunning) {
                    FilledIconButton(
                        onClick = {
                            if (engine.isPaused) AikoEngine.resumeRun() else AikoEngine.pauseRun()
                        }
                    ) {
                        Icon(
                            if (engine.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = if (engine.isPaused) "Resume" else "Pause"
                        )
                    }
                    FilledIconButton(onClick = { AikoEngine.stopRun() }) {
                        Icon(Icons.Outlined.Stop, contentDescription = "Stop")
                    }
                } else {
                    FilledIconButton(
                        onClick = {
                            val toSend = draft.trim()
                            if (toSend.isNotEmpty()) {
                                draft = ""
                                AikoEngine.sendMessage(toSend)
                            }
                        },
                        enabled = draft.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    if (showConversations) {
        val snippetById = remember(searchResults) {
            searchResults.associateBy { it.summary.id }
        }
        val displayedConversations = remember(engine.conversations, searchQuery, searchResults) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                engine.conversations
            } else {
                val matchedIds = searchResults.map { it.summary.id }.toSet()
                engine.conversations.filter { conv ->
                    conv.id.toString() in matchedIds ||
                        conv.title.contains(q, ignoreCase = true)
                }
            }
        }

        AlertDialog(
            onDismissRequest = {
                showConversations = false
                searchQuery = ""
            },
            title = { Text("Conversations (${engine.conversations.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                        placeholder = { Text("Search titles or messages...") }
                    )

                    if (displayedConversations.isEmpty()) {
                        Text(
                            text = if (searchQuery.isBlank()) "No saved conversations yet." else "No matching conversations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(displayedConversations, key = { it.id }) { conv ->
                                val selected = conv.id == engine.activeConversationId
                                val matchInfo = snippetById[conv.id.toString()]
                                val isBranch = matchInfo?.summary?.parentId != null
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            AikoEngine.selectConversation(conv.id)
                                            showConversations = false
                                            searchQuery = ""
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = conv.title.ifBlank { "Untitled" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = buildString {
                                                append("${conv.messageCount} messages")
                                                if (isBranch) append(" • branch")
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            val snippet = matchInfo?.matchedSnippet.orEmpty()
                                            if (searchQuery.isNotBlank() && snippet.isNotBlank()) {
                                                Text(
                                                    text = "...$snippet...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                AikoEngine.togglePinConversation(conv.id, !conv.pinned)
                                                branchRefreshTick++
                                            },
                                            enabled = !engine.isRunning
                                        ) {
                                            Icon(
                                                imageVector = if (conv.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (conv.pinned) "Unpin chat" else "Pin chat"
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                AikoEngine.deleteConversation(conv.id)
                                                branchRefreshTick++
                                            },
                                            enabled = !engine.isRunning
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chat")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AikoEngine.newConversation()
                        showConversations = false
                        searchQuery = ""
                    },
                    enabled = !engine.isRunning
                ) { Text("New Chat") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showConversations = false
                        searchQuery = ""
                    }
                ) { Text("Close") }
            }
        )
    }

    if (showCheckpoints && engine.activeConversationId > 0L) {
        AlertDialog(
            onDismissRequest = { showCheckpoints = false },
            title = { Text("Checkpoints (${checkpoints.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = checkpointLabel,
                            onValueChange = { checkpointLabel = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Checkpoint label...") }
                        )
                        Button(
                            onClick = {
                                val convId = engine.activeConversationId.toString()
                                val label = checkpointLabel.trim()
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        val db = AikoConversationDb.get(ctx)
                                        db.syncConversation(convId, activeTitle, engine.messages)
                                        db.saveCheckpoint(convId, label)
                                    }
                                    if (saved != null) {
                                        checkpointLabel = ""
                                        branchRefreshTick++
                                        Toast.makeText(ctx, "Saved checkpoint", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !engine.isRunning
                        ) { Text("Save") }
                    }

                    if (checkpoints.isEmpty()) {
                        Text(
                            text = "No checkpoints saved for this chat yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(checkpoints, key = { it.id }) { ckpt ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ckpt.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${ckpt.turnCount} turns",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                AikoEngine.restoreCheckpoint(ckpt.id) { ok ->
                                                    scope.launch(Dispatchers.Main) {
                                                        if (ok) {
                                                            branchRefreshTick++
                                                            showCheckpoints = false
                                                            Toast.makeText(ctx, "Restored checkpoint", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(ctx, "Restore failed", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !engine.isRunning
                                        ) { Text("Restore") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCheckpoints = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    msg: ChatMessage,
    branchState: AikoTurnBranchState?,
    canFork: Boolean,
    onFork: () -> Unit,
    onSwitchBranch: (String) -> Unit
) {
    val isUser = msg.role == ChatMessage.Role.USER
    val isTool = msg.role == ChatMessage.Role.TOOL
    var showReasoning by remember { mutableStateOf(false) }

    val container = when {
        isUser -> MaterialTheme.colorScheme.primaryContainer
        isTool -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val label = when {
                isUser -> "You"
                isTool -> "Tool • ${msg.name.orEmpty()}"
                else -> "Aiko"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!msg.reasoning.isNullOrBlank()) {
                TextButton(
                    onClick = { showReasoning = !showReasoning },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(if (showReasoning) "Hide thinking" else "Show thinking")
                }
                if (showReasoning) {
                    Text(
                        text = msg.reasoning,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val body = msg.contentOrEmpty()
            if (body.isNotBlank()) {
                Text(
                    text = if (isTool && body.length > 800) body.take(800) + "\n..." else body,
                    style = if (isTool) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    fontFamily = if (isTool) FontFamily.Monospace else FontFamily.Default
                )
            }

            if (msg.hasToolCalls()) {
                val names = msg.toolCalls.joinToString(", ") { it.name }
                Text(
                    text = "Called: $names",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!isTool) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isUser && body.isNotBlank()) {
                        TextButton(
                            onClick = { AikoEngine.speakMessage(body) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Speak")
                        }
                    }
                    if (canFork) {
                        TextButton(
                            onClick = onFork,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Fork")
                        }
                    }
                    if (branchState != null && branchState.total > 1) {
                        val prevIdx = branchState.current - 2
                        val nextIdx = branchState.current
                        TextButton(
                            onClick = {
                                branchState.variantConversationIds.getOrNull(prevIdx)?.let(onSwitchBranch)
                            },
                            enabled = prevIdx >= 0,
                            contentPadding = PaddingValues(0.dp)
                        ) { Text("<") }
                        Text(
                            text = "${branchState.current}/${branchState.total}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = {
                                branchState.variantConversationIds.getOrNull(nextIdx)?.let(onSwitchBranch)
                            },
                            enabled = nextIdx < branchState.variantConversationIds.size,
                            contentPadding = PaddingValues(0.dp)
                        ) { Text(">") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveStreamingCard(
    reasoning: String,
    text: String,
    toolStatus: String,
    isPaused: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isPaused) "Aiko (paused)" else "Aiko (working...)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (toolStatus.isNotBlank()) {
                Text(
                    text = toolStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (reasoning.isNotBlank()) {
                Text(
                    text = reasoning.takeLast(400),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (text.isNotBlank()) {
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
