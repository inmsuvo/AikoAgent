package com.suvo.aiko.app.ui.duet

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.dialog.AikoDialog
import com.suvo.aiko.uikit.dialog.AikoDialogButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class DuetTab(val label: String) {
    BRIEF("Brief"),
    ROUTINES("Routines"),
    RULES("Rules"),
    MEMORY("Memory"),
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
    val colors = AikoThemeTokens.colors
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            DuetHermesRepository.ensureLoaded()
        }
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
                        text = "Brief & Memory",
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
                        text = "Brief & Memory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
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
        AikoHairlineDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "duet_tabs") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    items(DuetTab.entries, key = { it.name }) { tab ->
                        val selected = selectedTab == tab
                        AikoLightPill(
                            containerColor = if (selected) colors.primaryCta else colors.surfacePill,
                            onClick = { selectedTab = tab },
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) colors.onPrimaryCta else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                AikoHairlineDivider()
            }

            when (selectedTab) {
                DuetTab.BRIEF -> {
                    item(key = "brief_hero") {
                        MorningBriefFlatSection(
                            headline = briefState.headline,
                            content = briefState.contentMarkdown,
                            isGenerating = briefState.isGenerating,
                            error = briefState.lastError,
                            onGenerate = { DuetRoutineRunner.generateMorningBrief() },
                        )
                        AikoHairlineDivider()
                    }
                    item(key = "artifacts_hdr") {
                        Text(
                            text = "Recent Artifacts (${artifacts.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                        )
                    }
                    if (artifacts.isEmpty()) {
                        item(key = "artifacts_empty") {
                            Text(
                                text = "Generate your Morning Brief or run any Routine to save Markdown artifacts here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(artifacts.take(12), key = { it.id }) { art ->
                            ArtifactFlatRow(
                                artifact = art,
                                onOpen = { viewingArtifact = art },
                                onTogglePin = { DuetHermesRepository.togglePinArtifact(art.id) },
                                onDelete = { DuetHermesRepository.deleteArtifact(art.id) },
                            )
                            AikoHairlineDivider()
                        }
                    }
                }

                DuetTab.ROUTINES -> {
                    item(key = "routines_hdr") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Scheduled Check-Ins (${routines.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary,
                            )
                            AikoLightPill(
                                containerColor = colors.primaryCta,
                                onClick = { showAddRoutineDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.onPrimaryCta,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Routine",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                        }
                        AikoHairlineDivider()
                    }
                    items(routines, key = { it.id }) { rt ->
                        RoutineFlatRow(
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
                        AikoHairlineDivider()
                    }
                }

                DuetTab.RULES -> {
                    item(key = "rules_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AikoLightPill(
                                modifier = Modifier.weight(1f),
                                containerColor = colors.primaryCta,
                                onClick = { showAddRuleDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.onPrimaryCta,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "New Rule",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                            AikoLightPill(
                                containerColor = colors.surfacePill,
                                onClick = {
                                    DuetHermesRepository.syncPromptToActiveAgent()
                                    AikoToast.show("Standing Rules synced to Aiko")
                                },
                            ) {
                                Text(
                                    text = "Sync",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                        AikoHairlineDivider()
                    }
                    items(rules, key = { it.id }) { rule ->
                        StandingRuleFlatRow(
                            rule = rule,
                            onToggleEnabled = { DuetHermesRepository.toggleRuleEnabled(rule.id) },
                            onDelete = { DuetHermesRepository.deleteRule(rule.id) },
                        )
                        AikoHairlineDivider()
                    }
                }

                DuetTab.MEMORY -> {
                    item(key = "mem_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AikoLightPill(
                                modifier = Modifier.weight(1f),
                                containerColor = colors.primaryCta,
                                onClick = { showAddMemoryDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.onPrimaryCta,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Add Memory",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                            AikoLightPill(
                                containerColor = colors.surfacePill,
                                onClick = {
                                    DuetHermesRepository.syncPromptToActiveAgent()
                                    AikoToast.show("Hermes Memory synced to active bot")
                                },
                            ) {
                                Text(
                                    text = "Sync",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                        AikoHairlineDivider()
                    }
                    item(key = "mem_hdr") {
                        Text(
                            text = "Hermes Persistent Memory (${memories.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(memories.sortedByDescending { it.pinned }, key = { it.id }) { mem ->
                        HermesMemoryFlatRow(
                            entry = mem,
                            onTogglePin = { DuetHermesRepository.togglePinMemory(mem.id) },
                            onDelete = { DuetHermesRepository.deleteMemory(mem.id) },
                        )
                        AikoHairlineDivider()
                    }
                    if (artifacts.isNotEmpty()) {
                        item(key = "mem_art_hdr") {
                            Text(
                                text = "Saved Artifacts (${artifacts.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                            )
                        }
                        items(artifacts, key = { "mem_art_${it.id}" }) { art ->
                            ArtifactFlatRow(
                                artifact = art,
                                onOpen = { viewingArtifact = art },
                                onTogglePin = { DuetHermesRepository.togglePinArtifact(art.id) },
                                onDelete = { DuetHermesRepository.deleteArtifact(art.id) },
                            )
                            AikoHairlineDivider()
                        }
                    }
                }
            }
        }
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
                        color = colors.accent,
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
private fun MorningBriefFlatSection(
    headline: String,
    content: String,
    isGenerating: Boolean,
    error: String?,
    onGenerate: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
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
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AikoLightPill(
                containerColor = colors.primaryCta,
                onClick = if (isGenerating) null else onGenerate,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimaryCta,
                        )
                        Text("Generating…", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryCta)
                    } else {
                        Text("Generate", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryCta)
                    }
                }
            }
        }

        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
            )
        } else if (content.isBlank()) {
            Text(
                text = "Tap Generate to synthesize today's priorities, active routines, and pinned Hermes memory into a fresh Morning Brief.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        } else {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun RoutineFlatRow(
    routine: ScheduledRoutine,
    isRunning: Boolean,
    onRunNow: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Checkbox(checked = routine.isCompleted, onCheckedChange = { onToggleComplete() })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Every ${routine.intervalMinutes} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                )
            }
            Switch(checked = routine.enabled, onCheckedChange = { onToggleEnabled() })
        }
        Text(
            text = routine.prompt,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (routine.lastResultSummary.isNotBlank()) {
            Text(
                text = "Last: ${routine.lastResultSummary}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AikoLightPill(
                containerColor = colors.surfacePill,
                onClick = if (isRunning) null else onRunNow,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = colors.accent)
                        Text("Running…", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                        Text("Run Now", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.danger, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun StandingRuleFlatRow(
    rule: StandingRule,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rule.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text(
                    text = "${rule.scope.name} · When: ${rule.triggerCondition}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                )
            }
            Switch(checked = rule.enabled, onCheckedChange = { onToggleEnabled() })
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.danger, modifier = Modifier.size(17.dp))
            }
        }
        Text(
            text = rule.instruction,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun HermesMemoryFlatRow(
    entry: HermesMemoryEntry,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "[${entry.category.name}] ${entry.title}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pin",
                tint = if (entry.pinned) colors.accent else colors.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete",
                tint = colors.danger,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ArtifactFlatRow(
    artifact: AikoArtifact,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(artifact.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(
                text = artifact.contentMarkdown.replace("\n", " "),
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
                tint = if (artifact.pinned) colors.accent else colors.textSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.danger, modifier = Modifier.size(16.dp))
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
        title = { Text("New Scheduled Routine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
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
        title = { Text("New Standing Rule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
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
        title = { Text("Add Hermes Memory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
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
