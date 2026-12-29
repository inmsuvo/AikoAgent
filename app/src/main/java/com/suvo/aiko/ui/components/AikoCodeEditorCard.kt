package com.suvo.aiko.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.terminal.AikoPtySession
import java.io.File

/**
 * In-app multi-file workspace Code Editor (F10) backed by filesDir/workspace.
 */
@Composable
fun AikoCodeEditorCard() {
    val ctx = LocalContext.current
    val workspaceDir = remember(ctx) { File(ctx.filesDir, "workspace").apply { mkdirs() } }
    var fileName by rememberSaveable { mutableStateOf("hello.sh") }
    var fileContent by rememberSaveable { mutableStateOf("#!/system/bin/sh\necho \"Hello from Aiko Workspace!\"\nuname -a\n") }
    var statusMsg by remember { mutableStateOf("") }
    var fileList by remember { mutableStateOf<List<String>>(emptyList()) }

    fun refreshFiles() {
        fileList = workspaceDir.listFiles()
            ?.filter { it.isFile }
            ?.map { it.name }
            ?.sorted()
            .orEmpty()
    }

    LaunchedEffect(Unit) {
        val sample = File(workspaceDir, "hello.sh")
        if (!sample.exists()) {
            sample.writeText(fileContent)
        }
        refreshFiles()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Workspace Code Editor (F10)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (fileList.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fileList.take(4).forEach { name ->
                        FilterChip(
                            selected = name == fileName,
                            onClick = {
                                fileName = name
                                val f = File(workspaceDir, name)
                                if (f.exists()) {
                                    fileContent = f.readText()
                                    statusMsg = "Loaded $name (${f.length()} bytes)"
                                }
                            },
                            label = { Text(name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("Filename (in workspace/)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = fileContent,
                onValueChange = { fileContent = it },
                label = { Text("Source Code") },
                minLines = 5,
                maxLines = 12,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = fileName.isNotBlank(),
                    onClick = {
                        val safeName = fileName.trim().replace("/", "_")
                        val target = File(workspaceDir, safeName)
                        target.writeText(fileContent)
                        refreshFiles()
                        statusMsg = "Saved $safeName (${target.length()} bytes)"
                    }
                ) { Text("Save") }

                OutlinedButton(
                    enabled = fileName.isNotBlank(),
                    onClick = {
                        val safeName = fileName.trim().replace("/", "_")
                        val target = File(workspaceDir, safeName)
                        target.writeText(fileContent)
                        refreshFiles()
                        if (!AikoPtySession.state.value.running) {
                            AikoPtySession.start(ctx)
                        }
                        AikoPtySession.writeLine("sh '${target.absolutePath}'")
                        statusMsg = "Running $safeName in Native PTY..."
                    }
                ) { Text("Run in PTY") }
            }

            if (statusMsg.isNotBlank()) {
                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
