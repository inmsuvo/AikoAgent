package com.suvo.aiko.app.ui.duet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.duet.AikoArtifact
import com.suvo.aiko.app.duet.DuetHermesRepository
import com.suvo.aiko.app.duet.DuetRoutineRunner
import com.suvo.aiko.app.duet.HermesMemoryEntry
import com.suvo.aiko.app.duet.MemoryCategory
import com.suvo.aiko.app.duet.RuleScope
import com.suvo.aiko.app.duet.ScheduledRoutine
import com.suvo.aiko.app.duet.StandingRule
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.PageChromeMenuItem
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.nav.TopBarActionSpec
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import androidx.compose.foundation.layout.Box
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoThemeTokens

private enum class DuetTab(val label: String) {
    BRIEF("Brief"),
    ROUTINES("Routines"),
    RULES("Rules"),
    MEMORY("Memory & Artifacts"),
}

@Composable
internal fun DuetHubContent() {
    DuetHubScreen(onBack = {}, embeddedInShell = true)
}

@Composable
internal fun DuetHubScreen(
    onBack: () -> Unit,
    embeddedInShell: Boolean = false,
) {
    LaunchedEffect(Unit) {
        DuetHermesRepository.ensureLoaded()
        DuetRoutineRunner.startHeartbeatIfNeeded()
    }

    val briefState by DuetRoutineRunner.briefState.collectAsState()
    val runningRoutineId by DuetRoutineRunner.runningRoutineId.collectAsState()
    val routines by DuetHermesRepository.routines.collectAsState()
    val rules by DuetHermesRepository.rules.collectAsState()
    val memories by DuetHermesRepository.memories.collectAsState()
    val artifacts by DuetHermesRepository.artifacts.collectAsState()

    var selectedTab by remember { mutableStateOf(DuetTab.BRIEF) }
    var showAddRoutineDialog by remember { mutableStateOf(false) }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var viewingArtifact by remember { mutableStateOf<AikoArtifact?>(null) }

    val chrome = remember(onBack) {
        PageChromeContribution(
            titleContent = {
                Text(
                    text = "Brief, Rules & Memory",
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
                    key = "sync_hermes",
                    title = "Sync Rules & Memory to Aiko",
                    onClick = {
                        DuetHermesRepository.syncPromptToActiveAgent()
                        AikoToast.show("Synced Standing Rules & Hermes Memory to active bot")
                    },
                ),
                PageChromeMenuItem(
                    key = "add_routine",
                    title = "New Scheduled Routine",
                    onClick = { showAddRoutineDialog = true },
                ),
                PageChromeMenuItem(
                    key = "add_rule",
                    title = "New Standing Rule",
                    onClick = { showAddRuleDialog = true },
                ),
                PageChromeMenuItem(
                    key = "add_memory",
                    title = "New Hermes Memory",
                    onClick = { showAddMemoryDialog = true },
                ),
            ),
        )
    }
    // Custom AikoFloatingTopBar handles header cleanly without outer screen chrome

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
            bottom = 28.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DuetTab.entries, key = { it.name }) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                    )
                }
            }
        }

        when (selectedTab) {
            DuetTab.BRIEF -> {
                item {
                    MorningBriefHeroCard(
                        headline = briefState.headline,
                        content = briefState.contentMarkdown,
                        isGenerating = briefState.isGenerating,
                        error = briefState.lastError,
                        onGenerate = { DuetRoutineRunner.generateMorningBrief() },
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent Artifacts (${artifacts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (artifacts.isEmpty()) {
                    item {
                        Text(
                            text = "Generate your Morning Brief or run any Routine to produce saved Markdown artifacts here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(artifacts.take(10), key = { it.id }) { art ->
                        ArtifactCard(
                            artifact = art,
                            onOpen = { viewingArtifact = art },
                            onTogglePin = { DuetHermesRepository.togglePinArtifact(art.id) },
                            onDelete = { DuetHermesRepository.deleteArtifact(art.id) },
                        )
                    }
                }
            }

            DuetTab.ROUTINES -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Scheduled Check-Ins (${routines.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            onClick = { showAddRoutineDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Routine")
                        }
                    }
                }
                items(routines, key = { it.id }) { rt ->
                    RoutineCard(
                        routine = rt,
                        isRunning = runningRoutineId == rt.id,
                        onRunNow = {
                            DuetRoutineRunner.runRoutineNow(rt.id) { ok, msg ->
                                AikoToast.show(if (ok) "${rt.title}: Saved to Artifacts" else msg)
                            }
                        },
                        onToggleEnabled = { DuetHermesRepository.toggleRoutineEnabled(rt.id) },
                        onToggleComplete = { DuetHermesRepository.toggleRoutineCompleted(rt.id) },
                        onDelete = { DuetHermesRepository.deleteRoutine(rt.id) },
                    )
                }
            }

            DuetTab.RULES -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showAddRuleDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Rule")
                        }
                        OutlinedButton(
                            onClick = {
                                DuetHermesRepository.syncPromptToActiveAgent()
                                AikoToast.show("Standing Rules synced to Aiko")
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                }
                items(rules, key = { it.id }) { rule ->
                    StandingRuleCard(
                        rule = rule,
                        onToggleEnabled = { DuetHermesRepository.toggleRuleEnabled(rule.id) },
                        onDelete = { DuetHermesRepository.deleteRule(rule.id) },
                    )
                }
            }

            DuetTab.MEMORY -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showAddMemoryDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Memory")
                        }
                        OutlinedButton(
                            onClick = {
                                DuetHermesRepository.syncPromptToActiveAgent()
                                AikoToast.show("Hermes Memory synced to active bot")
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                }
                item {
                    Text(
                        text = "Hermes Persistent Memory (${memories.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(memories.sortedByDescending { it.pinned }, key = { it.id }) { mem ->
                    HermesMemoryCard(
                        entry = mem,
                        onTogglePin = { DuetHermesRepository.togglePinMemory(mem.id) },
                        onDelete = { DuetHermesRepository.deleteMemory(mem.id) },
                    )
                }
                if (artifacts.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Saved Artifacts (${artifacts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(artifacts, key = { "mem_art_${it.id}" }) { art ->
                        ArtifactCard(
                            artifact = art,
                            onOpen = { viewingArtifact = art },
                            onTogglePin = { DuetHermesRepository.togglePinArtifact(art.id) },
                            onDelete = { DuetHermesRepository.deleteArtifact(art.id) },
                        )
                    }
                }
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
                        text = "Brief & Memory",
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
                        text = "Brief & Memory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AikoThemeTokens.colors.textPrimary,
                    )
                }
            },
            right = {
                AikoCircleIconButton(
                    icon = Icons.Rounded.Sync,
                    contentDescription = "Sync Hermes Memory",
                    onClick = {
                        DuetHermesRepository.syncPromptToActiveAgent()
                        AikoToast.show("Synced Standing Rules & Hermes Memory to active bot")
                    },
                )
            },
        )
    }

    if (showAddRoutineDialog) {
        AddRoutineDialog(
            onDismiss = { showAddRoutineDialog = false },
            onAdd = { title, prompt, mins ->
                DuetHermesRepository.addRoutine(title, prompt, mins)
                showAddRoutineDialog = false
            },
        )
    }

    if (showAddRuleDialog) {
        AddRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onAdd = { title, trigger, instr, scope ->
                DuetHermesRepository.addStandingRule(title, trigger, instr, scope)
                DuetHermesRepository.syncPromptToActiveAgent()
                showAddRuleDialog = false
            },
        )
    }

    if (showAddMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showAddMemoryDialog = false },
            onAdd = { cat, title, content, pinned ->
                DuetHermesRepository.addMemory(cat, title, content, pinned)
                DuetHermesRepository.syncPromptToActiveAgent()
                showAddMemoryDialog = false
            },
        )
    }

    viewingArtifact?.let { art ->
        AikoDialog(
            visible = true,
            onDismissRequest = { viewingArtifact = null },
            title = { Text(art.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "${art.kind.name} · by ${art.sourceBotName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = art.contentMarkdown,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            actions = {
                AikoDialogButton(text = "Close", onClick = { viewingArtifact = null }, isPrimary = true)
            },
        )
    }
}

@Composable
private fun MorningBriefHeroCard(
    headline: String,
    content: String,
    isGenerating: Boolean,
    error: String?,
    onGenerate: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Button(
                    onClick = onGenerate,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Generating…")
                    } else {
                        Text("Generate")
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (content.isBlank()) {
                Text(
                    text = "Tap Generate to synthesize today's priorities, active routines, and pinned Hermes memory into a fresh Morning Brief.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun RoutineCard(
    routine: ScheduledRoutine,
    isRunning: Boolean,
    onRunNow: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(checked = routine.isCompleted, onCheckedChange = { onToggleComplete() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(routine.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Every ${routine.intervalMinutes} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Switch(checked = routine.enabled, onCheckedChange = { onToggleEnabled() })
            }
            Text(
                text = routine.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            if (routine.lastResultSummary.isNotBlank()) {
                Text(
                    text = "Last: ${routine.lastResultSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onRunNow,
                    enabled = !isRunning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Running…")
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run Now")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StandingRuleCard(
    rule: StandingRule,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(rule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${rule.scope.name} · When: ${rule.triggerCondition}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = { onToggleEnabled() })
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                text = rule.instruction,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HermesMemoryCard(
    entry: HermesMemoryEntry,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "[${entry.category.name}] ${entry.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = entry.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pin",
                    tint = if (entry.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtifactCard(
    artifact: AikoArtifact,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(artifact.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = artifact.contentMarkdown.replace("\n", " "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pin",
                    tint = if (artifact.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun AddRoutineDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, prompt: String, intervalMinutes: Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var minsText by remember { mutableStateOf("60") }

    AikoDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("New Scheduled Routine", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Task Prompt") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = minsText, onValueChange = { minsText = it }, label = { Text("Interval (minutes, min 15)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        actions = {
            AikoDialogButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
            AikoDialogButton(
                text = "Save",
                onClick = { onAdd(title, prompt, minsText.toIntOrNull() ?: 60) },
                isPrimary = true,
            )
        },
    )
}

@Composable
private fun AddRuleDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, trigger: String, instruction: String, scope: RuleScope) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(RuleScope.ALL_BOTS) }

    AikoDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("New Standing Rule", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Rule Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("When / Trigger") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instruction, onValueChange = { instruction = it }, label = { Text("Standing Instruction") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RuleScope.entries, key = { it.name }) { s ->
                        FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.name) })
                    }
                }
            }
        },
        actions = {
            AikoDialogButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
            AikoDialogButton(
                text = "Save & Sync",
                onClick = { onAdd(title, trigger, instruction, scope) },
                isPrimary = true,
            )
        },
    )
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onAdd: (category: MemoryCategory, title: String, content: String, pinned: Boolean) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MemoryCategory.PREFERENCE) }
    var pinned by remember { mutableStateOf(true) }

    AikoDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("Add Hermes Memory", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryCategory.entries, key = { it.name }) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.name) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Remembered Fact / Workflow") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("Pin to active agent context", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        actions = {
            AikoDialogButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
            AikoDialogButton(
                text = "Save & Sync",
                onClick = { onAdd(category, title, content, pinned) },
                isPrimary = true,
            )
        },
    )
}
