package com.suvo.aiko.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.core.AikoTerminalEngine
import com.suvo.aiko.core.VirtualDisplayController
import com.suvo.aiko.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TerminalScreen(
    onBack: () -> Unit,
) {
    val c = LocalAikoPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { AikoTerminalEngine.get(context) }

    var tick by remember { mutableIntStateOf(0) }
    val sessions = remember(tick) { engine.sessions }
    var activeIdx by remember { mutableIntStateOf(0) }
    val safeIdx = activeIdx.coerceIn(0, (sessions.size - 1).coerceAtLeast(0))
    val activeSession = sessions.getOrNull(safeIdx)

    var cmdInput by remember { mutableStateOf("") }
    var historyCursor by remember { mutableIntStateOf(-1) }
    var running by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val lines = remember(tick, activeSession?.id) { activeSession?.lines?.toList().orEmpty() }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    fun execute(raw: String) {
        val session = activeSession ?: return
        val cmd = raw.trim()
        if (cmd.isEmpty() || running) return
        cmdInput = ""
        historyCursor = -1
        running = true
        scope.launch {
            withContext(Dispatchers.IO) { engine.runCommand(context, session, cmd) }
            running = false
            tick++
        }
    }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Aiko Terminal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                AikoCircleIconBtn(Icons.Rounded.Add, "New Tab", tint = c.accent, onClick = {
                    engine.createSession(context)
                    tick++
                    activeIdx = engine.sessions.lastIndex
                })
            },
        )
        AikoDivider()

        // Multi-tab bar + Shizuku elevated toggle
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sessions.size) { i ->
                    val s = sessions[i]
                    val selected = i == safeIdx
                    AikoPill(
                        bg = if (selected) c.primaryCta else c.surfacePill,
                        onClick = { activeIdx = i },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(s.title, style = MaterialTheme.typography.labelSmall, color = if (selected) c.onPrimaryCta else c.textPrimary)
                            if (sessions.size > 1) {
                                Text(
                                    "✕",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) c.onPrimaryCta else c.textSecondary,
                                    modifier = Modifier.clickable {
                                        engine.closeSession(s.id)
                                        tick++
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (activeSession != null) {
                val shizReady = VirtualDisplayController.get().isShizukuReady
                AikoPill(
                    bg = if (activeSession.useShizuku && shizReady) c.accentContainer else c.surfacePill,
                    onClick = {
                        if (!shizReady) {
                            Toast.makeText(context, "Grant Shizuku in Virtual Display first", Toast.LENGTH_SHORT).show()
                        } else {
                            activeSession.useShizuku = !activeSession.useShizuku
                            tick++
                        }
                    },
                ) {
                    Text(
                        if (activeSession.useShizuku && shizReady) "Shizuku ON" else "Local sh",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeSession.useShizuku && shizReady) c.accent else c.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // OLED Terminal Output
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF070A10)),
        ) {
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(lines.size) { i ->
                        val line = lines[i]
                        val color = when {
                            line.startsWith("$ ") -> Color(0xFF38BDF8)
                            line.startsWith("Aiko Shell") -> Color(0xFF4ADE80)
                            line.contains("error", ignoreCase = true) -> Color(0xFFF87171)
                            else -> Color(0xFFE2E8F0)
                        }
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp),
                            color = color,
                        )
                    }
                }
            }
        }

        // Virtual Touch Keys Bar
        val quickKeys = listOf("ls -la", "pwd", "clear", "/", "~", "|", "..", "↑", "↓")
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(quickKeys) { key ->
                AikoPill(onClick = {
                    when (key) {
                        "ls -la", "pwd", "clear" -> execute(key)
                        "↑" -> {
                            val h = activeSession?.history.orEmpty()
                            if (h.isNotEmpty()) {
                                historyCursor = if (historyCursor < 0) h.lastIndex else (historyCursor - 1).coerceAtLeast(0)
                                cmdInput = h[historyCursor]
                            }
                        }
                        "↓" -> {
                            val h = activeSession?.history.orEmpty()
                            if (h.isNotEmpty() && historyCursor >= 0) {
                                historyCursor = (historyCursor + 1).coerceAtMost(h.lastIndex)
                                cmdInput = h[historyCursor]
                            }
                        }
                        else -> cmdInput += key
                    }
                }) {
                    Text(
                        key,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = c.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Command Input Row
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AikoTextField(value = cmdInput, onValueChange = { cmdInput = it }, placeholder = "Enter shell command…")
            }
            AikoPill(bg = c.primaryCta, onClick = { execute(cmdInput) }) {
                Text(
                    if (running) "…" else "Run",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onPrimaryCta,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}
