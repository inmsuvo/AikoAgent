package com.suvo.aiko.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.core.AikoMiniAppsEngine
import com.suvo.aiko.core.AikoNetworkInspector
import com.suvo.aiko.core.AikoWorkspaceEngine
import com.suvo.aiko.ui.AikoViewModel
import com.suvo.aiko.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WorkspaceHubScreen(
    vm: AikoViewModel,
    petEnabled: Boolean,
    onTogglePet: (Boolean) -> Unit,
    onOpenCodeIde: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenMiniApps: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenNetworkInspector: () -> Unit,
    onOpenAgents: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsState()

    val miniAppCount = remember { AikoMiniAppsEngine.get().listApps(context).size }
    val notesCount = remember { AikoWorkspaceEngine.get().getNotes(context).size }
    val netCount = remember(state.isChatRunning) { AikoNetworkInspector.get().entries.size }
    var backingUp by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c)) {
        AikoTopBar(
            center = {
                Text("Aiko Workspace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Mic, "Aiko Voice", tint = c.accent, onClick = onOpenVoice)
            },
        )
        AikoDivider()

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "section_dev") {
                AikoSectionHeader("Build & Run on Device")
            }
            item(key = "row_1") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Code,
                        title = "Code IDE & Git",
                        subtitle = "Editor, files & diffs",
                        tint = c.accent,
                        onClick = onOpenCodeIde,
                    )
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Terminal,
                        title = "Terminal",
                        subtitle = "Multi-tab Linux shell",
                        tint = Color(0xFF10B981),
                        onClick = onOpenTerminal,
                    )
                }
            }
            item(key = "row_2") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Language,
                        title = "Aiko Browser",
                        subtitle = "Tabs + JS DevTools",
                        tint = Color(0xFF3B82F6),
                        onClick = onOpenBrowser,
                    )
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Apps,
                        title = "Mini Apps",
                        subtitle = "$miniAppCount apps installed",
                        tint = Color(0xFF8B5CF6),
                        onClick = onOpenMiniApps,
                    )
                }
            }
            item(key = "section_assist") {
                AikoSectionHeader("Assistant, Phone & Productivity")
            }
            item(key = "row_3") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.GraphicEq,
                        title = "Aiko Voice",
                        subtitle = "Hands-free voice orb",
                        tint = Color(0xFFEC4899),
                        onClick = onOpenVoice,
                    )
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Virtual Display",
                        subtitle = if (state.activeVirtualDisplayId > 0) "Active #${state.activeVirtualDisplayId}" else "Phone-Use sandbox",
                        tint = Color(0xFFF59E0B),
                        onClick = onOpenVirtualDisplay,
                    )
                }
            }
            item(key = "row_4") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.EditNote,
                        title = "Notes & To-Dos",
                        subtitle = "$notesCount saved items",
                        tint = Color(0xFF14B8A6),
                        onClick = onOpenNotes,
                    )
                    WorkspaceTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Groups,
                        title = "Agents & Teams",
                        subtitle = "${state.bots.size} bots · ${state.groups.size} groups",
                        tint = Color(0xFF6366F1),
                        onClick = onOpenAgents,
                    )
                }
            }
            item(key = "section_sys") {
                AikoSectionHeader("Diagnostics & Companion")
            }
            item(key = "net_inspector") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aikoCard(c)
                        .clickable(onClick = onOpenNetworkInspector)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(c.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Network Inspector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("$netCount captured HTTP requests · Inspect & Replay", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.textSecondary)
                }
            }
            item(key = "pet_and_backup") {
                Column(
                    modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reactive Aiko Pet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text("Animated companion badge reacting to agent state", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        AikoSwitch(checked = petEnabled, onCheckedChange = onTogglePet)
                    }
                    AikoDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Backup Workspace", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text("Export code, mini apps & notes to .zip", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        AikoPill(bg = c.accentContainer, onClick = {
                            if (backingUp) return@AikoPill
                            backingUp = true
                            scope.launch {
                                val zip = withContext(Dispatchers.IO) { AikoWorkspaceEngine.get().exportBackupZip(context) }
                                backingUp = false
                                if (zip != null) {
                                    Toast.makeText(context, "Saved backup: ${zip.name}", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Backup failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) {
                            Text(
                                if (backingUp) "Saving…" else "Export ZIP",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val c = LocalAikoPalette.current
    Column(
        modifier = modifier
            .aikoCard(c)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = if (c.isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
