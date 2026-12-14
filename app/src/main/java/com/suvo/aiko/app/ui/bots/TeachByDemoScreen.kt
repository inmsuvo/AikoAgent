package com.suvo.aiko.app.ui.bots

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.demo.DemoStep
import com.suvo.aiko.app.demo.RecordedDemo
import com.suvo.aiko.app.demo.TeachByDemoRecorder
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.shell.AikoCircleIconButton
import com.suvo.aiko.app.ui.shell.AikoFloatingTopBar
import com.suvo.aiko.app.ui.shell.AikoHairlineDivider
import com.suvo.aiko.app.ui.shell.AikoLightPill
import com.suvo.aiko.app.ui.shell.AikoThemeTokens
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TeachByDemoScreen(
    onBack: () -> Unit,
    onRunPlaybook: (String) -> Unit,
) {
    val colors = AikoThemeTokens.colors
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            TeachByDemoRecorder.ensureLoaded()
        }
    }

    val context = LocalContext.current
    val isRecording by TeachByDemoRecorder.isRecording.collectAsState()
    val liveSteps by TeachByDemoRecorder.liveSteps.collectAsState()
    val savedDemos by TeachByDemoRecorder.savedDemos.collectAsState()
    var demoTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding(),
    ) {
        AikoFloatingTopBar(
            left = {
                AikoCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
            },
            center = {
                Text(
                    text = "Teach by Demo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
            },
        )
        AikoHairlineDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "recorder_controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (isRecording) "Recording Live Actions (${liveSteps.size} steps)" else "Record a Real Phone Workflow",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRecording) colors.danger else colors.textPrimary,
                    )
                    Text(
                        text = "Enable Aiko Accessibility, start recording, perform the steps in any app, then return here to save & replay on Virtual Display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(G2CapsuleShape())
                            .background(colors.surfacePill)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (demoTitle.isEmpty()) {
                            Text(
                                text = "Workflow Name (e.g. Check Balance)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        BasicTextField(
                            value = demoTitle,
                            onValueChange = { demoTitle = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!isRecording) {
                            AikoLightPill(
                                modifier = Modifier.weight(1f),
                                containerColor = colors.primaryCta,
                                onClick = {
                                    TeachByDemoRecorder.startRecording()
                                    AikoToast.show("Recording started — switch to any app to capture steps")
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FiberManualRecord,
                                        contentDescription = null,
                                        tint = colors.onPrimaryCta,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Start Recording",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                            AikoLightPill(
                                containerColor = colors.surfacePill,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }.onFailure {
                                        AikoToast.show("Could not open Accessibility Settings")
                                    }
                                },
                            ) {
                                Text(
                                    text = "A11y Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        } else {
                            AikoLightPill(
                                modifier = Modifier.weight(1f),
                                containerColor = colors.danger,
                                onClick = {
                                    val saved = TeachByDemoRecorder.stopAndSave(demoTitle)
                                    demoTitle = ""
                                    if (saved != null) {
                                        AikoToast.show("Saved \"${saved.title}\" (${saved.steps.size} steps)")
                                    } else {
                                        AikoToast.show("No steps captured — verify Aiko Accessibility is enabled")
                                    }
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        tint = colors.onPrimaryCta,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Stop & Save",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                            AikoLightPill(
                                containerColor = colors.surfacePill,
                                onClick = { TeachByDemoRecorder.cancelRecording() },
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
                AikoHairlineDivider()
            }

            if (liveSteps.isNotEmpty()) {
                item(key = "live_steps_hdr") {
                    Text(
                        text = "Live Captured Steps",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    )
                }
                items(liveSteps, key = { "${it.index}_${it.timestampMs}" }) { step ->
                    DemoStepRow(step)
                    AikoHairlineDivider()
                }
            }

            item(key = "saved_hdr") {
                Text(
                    text = "Saved Playbooks (${savedDemos.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
            }

            if (savedDemos.isEmpty()) {
                item(key = "saved_empty") {
                    Text(
                        text = "No demos saved yet. Record any multi-app flow once and Aiko can replay it live on the Virtual Display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(savedDemos, key = { it.id }) { demo ->
                    SavedDemoFlatRow(
                        demo = demo,
                        onRun = {
                            val prompt = TeachByDemoRecorder.compileToPlaybookPrompt(demo)
                            onRunPlaybook(prompt)
                        },
                        onDelete = { TeachByDemoRecorder.deleteDemo(demo.id) },
                    )
                    AikoHairlineDivider()
                }
            }
        }
    }
}

@Composable
private fun DemoStepRow(step: DemoStep) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "${step.index}. [${step.kind.name}] ${step.appLabel}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
        if (step.targetText.isNotBlank() || step.viewId.isNotBlank()) {
            Text(
                text = listOf(step.targetText, step.viewId, step.bounds)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun SavedDemoFlatRow(
    demo: RecordedDemo,
    onRun: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = demo.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = "${demo.steps.size} recorded steps",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AikoLightPill(
                    containerColor = colors.primaryCta,
                    onClick = onRun,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = colors.onPrimaryCta,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Run",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryCta,
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete demo",
                        tint = colors.danger,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        demo.steps.take(3).forEach { step ->
            Text(
                text = "• ${step.kind.name}: ${step.appLabel}${if (step.targetText.isNotBlank()) " — ${step.targetText}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}
