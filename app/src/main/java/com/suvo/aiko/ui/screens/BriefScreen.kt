package com.suvo.aiko.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.core.AikoModels.BriefArtifact
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*

@Composable
fun BriefScreen(
    vm: AikoViewModel,
    onOpenVirtualDisplay: () -> Unit = {},
    onOpenTeachByDemo: () -> Unit = {},
    onLaunchOperatorTask: (String) -> Unit = {},
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()

    var subTab by remember { mutableStateOf("Phone Use") }
    var viewingBrief by remember { mutableStateOf<BriefArtifact?>(null) }
    var showAddRoutine by remember { mutableStateOf(false) }
    var showAddRule by remember { mutableStateOf(false) }
    var showAddMemory by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding()) {
        AikoTopBar(
            center = { Text("Automate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Sync, "Sync Memory & Rules", onClick = {
                    vm.refreshState()
                    Toast.makeText(context, "Synced ${state.memories.size} memories & ${state.rules.count { it.enabled }} active rules", Toast.LENGTH_SHORT).show()
                })
            },
        )
        AikoDivider()

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Phone Use", "Brief", "Routines", "Chronicle", "Projects", "Rules", "Memory").forEach { tab ->
                val sel = subTab == tab
                AikoPill(bg = if (sel) c.primaryCta else c.surfacePill, onClick = { subTab = tab }) {
                    Text(tab, style = MaterialTheme.typography.labelMedium, color = if (sel) c.onPrimaryCta else c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (subTab) {
                "Phone Use" -> {
                    item(key = "vd_hub_card") {
                        var opTask by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Virtual Display & Phone Automation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text(
                                "Display: ${if (state.activeVirtualDisplayId > 0) "#${state.activeVirtualDisplayId} Active" else "Idle"} · Playbooks: ${state.playbooks.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AikoPill(bg = c.primaryCta, onClick = onOpenVirtualDisplay) {
                                    Text("Open Virtual Display", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                                AikoPill(bg = c.surfacePill, onClick = onOpenTeachByDemo) {
                                    Text("Teach by Demo", style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                            }
                            AikoDivider()
                            Text("Run Autonomous Task via @operator", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AikoTextField(
                                    value = opTask,
                                    onValueChange = { opTask = it },
                                    placeholder = "e.g. Open YouTube and play lofi…",
                                    modifier = Modifier.weight(1f),
                                )
                                AikoCircleIconBtn(
                                    icon = Icons.Rounded.PlayArrow,
                                    contentDescription = "Run Operator Task",
                                    tint = c.onPrimaryCta,
                                    bg = c.primaryCta,
                                    onClick = {
                                        val clean = opTask.trim()
                                        if (clean.isNotEmpty()) {
                                            opTask = ""
                                            onLaunchOperatorTask("Virtual Display task: $clean")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                "Brief" -> {
                    item(key = "gen_btn") {
                        AikoPill(
                            modifier = Modifier.fillMaxWidth(),
                            bg = c.primaryCta,
                            onClick = { vm.generateMorningBrief(context) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.onPrimaryCta, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.isBriefGenerating) "Generating Brief…" else "Generate Morning Brief", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryCta)
                            }
                        }
                    }
                    items(state.briefs.sortedByDescending { it.pinned }, key = { it.id }) { br ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aikoCard(c)
                                .clickable { viewingBrief = br }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(br.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                Text(br.body, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { vm.togglePinBrief(br.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (br.pinned) c.accent else c.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { vm.deleteBrief(br.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }

                "Chronicle" -> {
                    item(key = "checkin_btn") {
                        var noteText by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Living Companion Chronicle", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text("Auto-distills preferences & milestones from your chats, plus daily companion check-ins.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AikoPill(bg = c.primaryCta, onClick = { vm.generateCompanionCheckIn(context) }) {
                                    Text("Daily Check-In", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                            AikoTextField(value = noteText, onValueChange = { noteText = it }, placeholder = "Add moment or goal…")
                            AikoPill(bg = c.surfacePill, onClick = {
                                if (noteText.isNotBlank()) { vm.addChronicleEntry("Moment", noteText); noteText = "" }
                            }) {
                                Text("Log Moment", style = MaterialTheme.typography.labelMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                    items(state.chronicle, key = { it.id }) { ce ->
                        Row(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ce.tag, style = MaterialTheme.typography.labelSmall, color = c.accent, fontWeight = FontWeight.SemiBold)
                                Text(ce.summary, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                            }
                            IconButton(onClick = { vm.deleteChronicleEntry(ce.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                "Projects" -> {
                    item(key = "add_proj") {
                        var pName by remember { mutableStateOf("") }
                        var pInstr by remember { mutableStateOf("") }
                        var pKnow by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Project Workspaces (${state.projects.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            AikoTextField(value = pName, onValueChange = { pName = it }, placeholder = "Project Name")
                            AikoTextField(value = pInstr, onValueChange = { pInstr = it }, placeholder = "Custom Project Instructions", singleLine = false, minLines = 2, maxLines = 4)
                            AikoTextField(value = pKnow, onValueChange = { pKnow = it }, placeholder = "Pinned Knowledge / Context", singleLine = false, minLines = 2, maxLines = 4)
                            AikoPill(bg = c.primaryCta, onClick = {
                                if (pName.isNotBlank()) { vm.createProject(pName, pInstr, pKnow); pName = ""; pInstr = ""; pKnow = "" }
                            }) {
                                Text("Create & Activate Project", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                    items(state.projects, key = { it.id }) { prj ->
                        val active = prj.id == state.activeProjectId
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (active) c.accentContainer else c.surface).clickable { vm.selectProject(prj.id) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (active) "${prj.name} · Active" else prj.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (active) c.accent else c.textPrimary)
                                if (prj.instructions.isNotBlank()) Text(prj.instructions, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { vm.deleteProject(prj.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Project", tint = c.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                "Routines" -> {
                    item(key = "add_rt") {
                        AikoPill(bg = c.accentContainer, onClick = { showAddRoutine = true }) {
                            Text("+ New Routine", style = MaterialTheme.typography.labelLarge, color = c.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                    items(state.routines, key = { it.id }) { rt ->
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rt.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                    Text("Every ${rt.intervalMinutes} min", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                }
                                AikoSwitch(checked = rt.enabled, onCheckedChange = { vm.toggleRoutine(rt.id) })
                            }
                            Text(rt.prompt, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AikoPill(bg = c.primaryCta, onClick = { vm.runRoutineNow(context, rt) }) {
                                    Text("Run Now", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                                AikoPill(bg = c.dangerContainer, onClick = { vm.deleteRoutine(rt.id) }) {
                                    Text("Delete", style = MaterialTheme.typography.labelMedium, color = c.danger, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                    }
                }

                "Rules" -> {
                    item(key = "add_rule") {
                        AikoPill(bg = c.accentContainer, onClick = { showAddRule = true }) {
                            Text("+ New Standing Rule", style = MaterialTheme.typography.labelLarge, color = c.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                    items(state.rules, key = { it.id }) { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                Text(r.instruction, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            AikoSwitch(checked = r.enabled, onCheckedChange = { vm.toggleRule(r.id) })
                            IconButton(onClick = { vm.deleteRule(r.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }

                else -> {
                    item(key = "add_mem") {
                        AikoPill(bg = c.accentContainer, onClick = { showAddMemory = true }) {
                            Text("+ Add Companion Memory", style = MaterialTheme.typography.labelLarge, color = c.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                    items(state.memories.sortedByDescending { it.pinned }, key = { it.id }) { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("[${m.category}] ${m.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                Text(m.content, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            IconButton(onClick = { vm.togglePinMemory(m.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (m.pinned) c.accent else c.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { vm.deleteMemory(m.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    viewingBrief?.let { br ->
        AikoDialog(
            title = br.title,
            onDismiss = { viewingBrief = null },
            dismissText = "Close",
        ) {
            Text(br.body, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
        }
    }

    if (showAddRoutine) {
        var title by remember { mutableStateOf("") }
        var prompt by remember { mutableStateOf("") }
        var mins by remember { mutableStateOf("60") }
        AikoDialog(
            title = "New Scheduled Routine",
            onDismiss = { showAddRoutine = false },
            confirmText = "Save",
            onConfirm = {
                vm.addRoutine(title, prompt, mins.toIntOrNull() ?: 60)
                showAddRoutine = false
            },
        ) {
            AikoTextField(value = title, onValueChange = { title = it }, placeholder = "Routine Title")
            AikoTextField(value = prompt, onValueChange = { prompt = it }, placeholder = "Autonomous Prompt", singleLine = false, minLines = 2, maxLines = 4)
            AikoTextField(value = mins, onValueChange = { mins = it }, placeholder = "Interval (minutes)")
        }
    }

    if (showAddRule) {
        var title by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("") }
        var instr by remember { mutableStateOf("") }
        AikoDialog(
            title = "New Standing Rule",
            onDismiss = { showAddRule = false },
            confirmText = "Save",
            onConfirm = {
                vm.addRule(title, trigger, instr)
                showAddRule = false
            },
        ) {
            AikoTextField(value = title, onValueChange = { title = it }, placeholder = "Rule Title")
            AikoTextField(value = trigger, onValueChange = { trigger = it }, placeholder = "Trigger (e.g. Always / Coding)")
            AikoTextField(value = instr, onValueChange = { instr = it }, placeholder = "Instruction", singleLine = false, minLines = 2, maxLines = 4)
        }
    }

    if (showAddMemory) {
        var category by remember { mutableStateOf("Preference") }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        AikoDialog(
            title = "Add Companion Memory",
            onDismiss = { showAddMemory = false },
            confirmText = "Save",
            onConfirm = {
                vm.addMemory(category, title, content, false)
                showAddMemory = false
            },
        ) {
            AikoTextField(value = category, onValueChange = { category = it }, placeholder = "Category")
            AikoTextField(value = title, onValueChange = { title = it }, placeholder = "Title")
            AikoTextField(value = content, onValueChange = { content = it }, placeholder = "Detail to remember", singleLine = false, minLines = 2, maxLines = 4)
        }
    }
}
