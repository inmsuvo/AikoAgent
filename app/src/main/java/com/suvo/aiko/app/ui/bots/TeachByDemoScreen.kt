package com.suvo.aiko.app.ui.bots

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.api.AgentManager
import com.suvo.aiko.app.demo.DemoStep
import com.suvo.aiko.app.demo.RecordedDemo
import com.suvo.aiko.app.demo.TeachByDemoRecorder
import com.suvo.aiko.app.ui.PageChromeContribution
import com.suvo.aiko.app.ui.RegisterPageChrome
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.nav.TopBarActionSpec
import com.suvo.aiko.service.requireService
import com.suvo.aiko.uikit.screen.TopBarLoad
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import androidx.compose.foundation.layout.Box
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.screen.AikoLocalBackdropContainer

@Composable
internal fun TeachByDemoScreen(
    onBack: () -> Unit,
    onRunPlaybookInHome: () -> Unit,
) {
    LaunchedEffect(Unit) {
        TeachByDemoRecorder.ensureLoaded()
    }

    val context = LocalContext.current
    val isRecording by TeachByDemoRecorder.isRecording.collectAsState()
    val liveSteps by TeachByDemoRecorder.liveSteps.collectAsState()
    val savedDemos by TeachByDemoRecorder.savedDemos.collectAsState()
    var demoTitle by remember { mutableStateOf("") }

    val chrome = remember(onBack) {
        PageChromeContribution(
            titleContent = {
                Text(
                    text = "Teach by Demo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            actionsVisible = false,
            topBarLoad = TopBarLoad.None,
            leftAction = TopBarActionSpec(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
            ),
        )
    }
    // Custom AikoFloatingTopBar handles header

    AikoLocalBackdropContainer(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoThemeTokens.colors.canvas),
    ) { backdropMod ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(backdropMod)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    top = 84.dp,
            bottom = 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (isRecording) "Recording Live Actions (${liveSteps.size} steps)" else "Record a Real Phone Workflow",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Start recording, switch to any app and perform the steps once, then return here to save and replay via Aiko's Virtual Display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = demoTitle,
                        onValueChange = { demoTitle = it },
                        label = { Text("Workflow Name (e.g. Order Coffee / Check Balance)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!isRecording) {
                            Button(
                                onClick = { TeachByDemoRecorder.startRecording() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Recording")
                            }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("A11y Settings")
                            }
                        } else {
                            Button(
                                onClick = {
                                    val saved = TeachByDemoRecorder.stopAndSave(demoTitle)
                                    demoTitle = ""
                                    if (saved != null) {
                                        AikoToast.show("Saved \"${saved.title}\" (${saved.steps.size} steps)")
                                    } else {
                                        AikoToast.show("No steps captured yet")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop & Save")
                            }
                            OutlinedButton(
                                onClick = { TeachByDemoRecorder.cancelRecording() },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }

        if (liveSteps.isNotEmpty()) {
            item {
                Text(
                    text = "Live Captured Steps",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(liveSteps, key = { "${it.index}_${it.timestampMs}" }) { step ->
                DemoStepRow(step)
            }
        }

        item {
            Text(
                text = "Saved Playbooks (${savedDemos.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (savedDemos.isEmpty()) {
            item {
                Text(
                    text = "No demos saved yet. Record any multi-app flow once and Aiko can replay it on the Virtual Display.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(savedDemos, key = { it.id }) { demo ->
                SavedDemoCard(
                    demo = demo,
                    onRun = {
                        val prompt = TeachByDemoRecorder.compileToPlaybookPrompt(demo)
                        val mainAgent = requireService<AgentManager>().main
                        mainAgent.updateDraft { it.copy(text = prompt) }
                        mainAgent.stream("teach_by_demo:${demo.id}")
                        onRunPlaybookInHome()
                    },
                    onDelete = { TeachByDemoRecorder.deleteDemo(demo.id) },
                )
            }
        }
            }

            AikoFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                left = {
                    AikoCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                },
                center = {
                    Text(
                        text = "Teach by Demo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AikoThemeTokens.colors.textPrimary,
                    )
                },
            )
        }
    }
}

@Composable
private fun DemoStepRow(step: DemoStep) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "${step.index}. [${step.kind.name}] ${step.appLabel}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            if (step.targetText.isNotBlank() || step.viewId.isNotBlank()) {
                Text(
                    text = listOf(step.targetText, step.viewId, step.bounds).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SavedDemoCard(
    demo: RecordedDemo,
    onRun: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = demo.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${demo.steps.size} recorded steps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onRun,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete demo",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            demo.steps.take(3).forEach { step ->
                Text(
                    text = "• ${step.kind.name}: ${step.appLabel}${if (step.targetText.isNotBlank()) " — ${step.targetText}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
