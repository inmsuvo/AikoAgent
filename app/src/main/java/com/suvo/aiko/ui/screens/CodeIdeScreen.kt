package com.suvo.aiko.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.core.AikoWorkspaceEngine
import com.suvo.aiko.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CodeIdeScreen(
    onBack: () -> Unit,
    onAskCoder: (String) -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val engine = remember { AikoWorkspaceEngine.get() }

    var tab by remember { mutableIntStateOf(0) }
    var currentDir by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    val files = remember(currentDir, refreshTick) { engine.listDir(context, currentDir) }

    var activeFilePath by remember { mutableStateOf("README.md") }
    var editorText by remember { mutableStateOf(engine.readFile(context, "README.md")) }
    var isDirty by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var createIsFolder by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }

    var commitMsg by remember { mutableStateOf("") }
    val gitDiff = remember(refreshTick, tab) { engine.getGitDiffStatus(context) }
    val gitLog = remember(refreshTick, tab) { engine.getGitLog(context) }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Aiko Code IDE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Add, "New File", tint = c.accent, onClick = {
                    createIsFolder = false
                    createName = ""
                    showCreateDialog = true
                })
            },
        )
        AikoDivider()

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            AikoSegmentedTabs(
                tabs = listOf("Files", "Editor", "Git"),
                selectedIndex = tab,
                onSelect = { tab = it },
            )
        }

        when (tab) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "/workspace" + if (currentDir.isEmpty()) "" else "/$currentDir",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (currentDir.isNotEmpty()) {
                            AikoPill(onClick = {
                                currentDir = currentDir.substringBeforeLast("/", "")
                            }) {
                                Text("↑ Up", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                        AikoPill(bg = c.accentContainer, onClick = {
                            createIsFolder = true
                            createName = ""
                            showCreateDialog = true
                        }) {
                            Text("+ Folder", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(files, key = { it.relativePath }) { node ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aikoCard(c)
                                .clickable {
                                    if (node.isDirectory) {
                                        currentDir = node.relativePath
                                    } else {
                                        activeFilePath = node.relativePath
                                        editorText = engine.readFile(context, node.relativePath)
                                        isDirty = false
                                        tab = 1
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (node.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (node.isDirectory) Color(0xFFF59E0B) else c.accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(node.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.textPrimary)
                                Text(
                                    if (node.isDirectory) "Directory" else "${node.sizeBytes} bytes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                            IconButton(onClick = {
                                engine.deletePath(context, node.relativePath)
                                refreshTick++
                                Toast.makeText(context, "Deleted ${node.name}", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = activeFilePath + if (isDirty) " ●" else "",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDirty) c.accent else c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    AikoPill(bg = c.primaryCta, onClick = {
                        engine.saveFile(context, activeFilePath, editorText)
                        isDirty = false
                        refreshTick++
                        Toast.makeText(context, "Saved $activeFilePath", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Save", style = MaterialTheme.typography.labelSmall, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    AikoPill(bg = c.accentContainer, onClick = {
                        engine.saveFile(context, activeFilePath, editorText)
                        isDirty = false
                        onAskCoder("Review and improve @$activeFilePath in my workspace.")
                    }) {
                        Text("Ask @coder", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }

                val linesCount = remember(editorText) { editorText.count { it == '\n' } + 1 }
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A0D14))
                        .verticalScroll(vScroll)
                        .padding(12.dp),
                ) {
                    Column(modifier = Modifier.padding(end = 10.dp)) {
                        for (ln in 1..linesCount) {
                            Text(
                                text = ln.toString().padStart(3, ' '),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp),
                                color = Color(0xFF475569),
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                        BasicTextField(
                            value = editorText,
                            onValueChange = {
                                editorText = it
                                isDirty = true
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = Color(0xFFE2E8F0),
                            ),
                            cursorBrush = SolidColor(Color(0xFF60A5FA)),
                            modifier = Modifier.fillMaxWidth().widthIn(min = 320.dp),
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "commit_box") {
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Create Commit Snapshot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            AikoTextField(value = commitMsg, onValueChange = { commitMsg = it }, placeholder = "Commit message (e.g. Add login screen)…")
                            AikoPill(bg = c.primaryCta, onClick = {
                                val res = engine.commitWorkspace(context, commitMsg)
                                commitMsg = ""
                                refreshTick++
                                Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Commit All Changes", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            }
                        }
                    }
                    item(key = "diff_box") {
                        Column(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Working Tree Diff", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A0D14)).padding(10.dp),
                            ) {
                                Text(
                                    text = gitDiff,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 18.sp),
                                    color = Color(0xFFCBD5E1),
                                )
                            }
                        }
                    }
                    item(key = "log_hdr") {
                        AikoSectionHeader("Commit History (${gitLog.size})")
                    }
                    items(gitLog, key = { it.hash + it.timestamp }) { gc ->
                        val ts = remember(gc.timestamp) { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(gc.timestamp)) }
                        Row(
                            modifier = Modifier.fillMaxWidth().aikoCard(c).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                gc.hash,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = c.accent,
                                fontWeight = FontWeight.Bold,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(gc.message, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                Text("${gc.fileCount} files · $ts", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AikoDialog(
            title = if (createIsFolder) "New Folder" else "New File",
            onDismiss = { showCreateDialog = false },
            actions = {
                AikoPill(onClick = { showCreateDialog = false }) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                AikoPill(bg = c.primaryCta, onClick = {
                    val clean = createName.trim()
                    if (clean.isNotEmpty()) {
                        val rel = if (currentDir.isEmpty()) clean else "$currentDir/$clean"
                        if (createIsFolder) {
                            engine.createFolder(context, rel)
                        } else {
                            engine.saveFile(context, rel, "")
                            activeFilePath = rel
                            editorText = ""
                            isDirty = false
                            tab = 1
                        }
                        refreshTick++
                    }
                    showCreateDialog = false
                }) {
                    Text("Create", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            },
        ) {
            AikoTextField(
                value = createName,
                onValueChange = { createName = it },
                placeholder = if (createIsFolder) "Folder name (e.g. src)" else "File name (e.g. main.kt)",
            )
        }
    }
}
