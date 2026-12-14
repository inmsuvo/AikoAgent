package com.suvo.aiko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.suvo.aiko.harness.AgentModel

@Composable
fun TasksScreen(
    state: AikoUiState,
    onCreateRoutine: (String, String, Int) -> Unit,
    onToggleComplete: (String, Boolean) -> Unit,
    onToggleDemo: (String) -> Unit,
    onResolveApproval: (String, AgentModel.ApprovalChoice) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var demoName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoDesign.BgCanvas),
        contentPadding = PaddingValues(AikoDesign.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(AikoDesign.SpaceSm)
    ) {
        item {
            Text("Tasks & Routines", style = MaterialTheme.typography.headlineSmall)
        }

        if (state.pendingApprovals.isNotEmpty()) {
            items(state.pendingApprovals, key = { it.id }) { approval ->
                ApprovalCard(approval = approval, onResolve = onResolveApproval)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                    .background(AikoDesign.BgSurface)
                    .border(1.dp, AikoDesign.BorderSubtle, RoundedCornerShape(AikoDesign.RadiusMd))
                    .padding(AikoDesign.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Teach-by-Demo Recorder", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Record taps once across apps and save them as a reusable Markdown skill.",
                    style = MaterialTheme.typography.labelMedium
                )
                OutlinedTextField(
                    value = demoName,
                    onValueChange = { demoName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Skill name") },
                    singleLine = true
                )
                Button(
                    onClick = { onToggleDemo(demoName) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.demoRecording) AikoDesign.AccentDanger else AikoDesign.AccentPrimary
                    )
                ) {
                    Text(
                        if (state.demoRecording) "Stop & Save Skill" else "Start Recording Demo",
                        color = AikoDesign.BgCanvas
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                    .background(AikoDesign.BgSurface)
                    .border(1.dp, AikoDesign.BorderSubtle, RoundedCornerShape(AikoDesign.RadiusMd))
                    .padding(AikoDesign.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("New Scheduled Routine", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Routine title") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("What should Aiko do?") }
                )
                Button(
                    onClick = {
                        onCreateRoutine(title, prompt, 60)
                        title = ""
                        prompt = ""
                    }
                ) {
                    Text("Schedule (Every 60m)", color = AikoDesign.BgCanvas)
                }
            }
        }

        items(state.routines, key = { it.id }) { task ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                    .background(AikoDesign.BgSurface)
                    .border(1.dp, AikoDesign.BorderSubtle, RoundedCornerShape(AikoDesign.RadiusMd))
                    .padding(AikoDesign.SpaceSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = task.userMarkedComplete,
                    onCheckedChange = { onToggleComplete(task.id, it) }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                    Text(task.prompt, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(2.dp))
                    Text("${task.statusText} • ${task.intervalMinutes}m", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
