package com.suvo.aiko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.core.llm.ProviderConfig
import kotlinx.coroutines.launch

private data class ProviderPreset(val name: String, val baseUrl: String, val defaultModel: String)

private val presets = listOf(
    ProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    ProviderPreset("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    ProviderPreset("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    ProviderPreset("OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"),
    ProviderPreset("Ollama", "http://127.0.0.1:11434/v1", "llama3.2")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AikoProviderDialog(
    initial: ProviderConfig?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: "") }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "") }
    var contextWindow by remember { mutableStateOf((initial?.contextWindowTokens ?: 32000).toString()) }
    var supportsTools by remember { mutableStateOf(initial?.supportsTools ?: true) }
    var stream by remember { mutableStateOf(initial?.stream ?: true) }
    var setDefault by remember { mutableStateOf(initial?.isDefault ?: true) }
    var showKey by remember { mutableStateOf(false) }

    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }

    fun buildConfig(): ProviderConfig = (initial?.copy() ?: ProviderConfig()).apply {
        this.name = name.trim().ifEmpty { "Custom" }
        this.baseUrl = baseUrl.trim()
        this.apiKey = apiKey.trim()
        this.model = model.trim()
        this.contextWindowTokens = contextWindow.toIntOrNull()?.coerceIn(4096, 1_000_000) ?: 32_000
        this.supportsTools = supportsTools
        this.stream = stream
        this.enabled = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add LLM Provider" else "Edit Provider") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        AssistChip(
                            onClick = {
                                name = preset.name
                                baseUrl = preset.baseUrl
                                if (model.isBlank()) model = preset.defaultModel
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL (OpenAI-compatible)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API key (stored encrypted)") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !busy && baseUrl.isNotBlank(),
                        onClick = {
                            busy = true
                            statusMsg = "Fetching models..."
                            scope.launch {
                                val res = AikoEngine.fetchModels(buildConfig())
                                busy = false
                                res.onSuccess { list ->
                                    fetchedModels = list.take(12)
                                    if (model.isBlank() && list.isNotEmpty()) model = list.first()
                                    statusMsg = "Found ${list.size} models."
                                }.onFailure { err ->
                                    statusMsg = "Fetch failed: ${err.message}"
                                }
                            }
                        }
                    ) { Text("Fetch Models") }

                    OutlinedButton(
                        enabled = !busy && baseUrl.isNotBlank() && model.isNotBlank(),
                        onClick = {
                            busy = true
                            statusMsg = "Testing connection..."
                            scope.launch {
                                val res = AikoEngine.testProvider(buildConfig())
                                busy = false
                                res.onSuccess { reply ->
                                    statusMsg = "OK: ${reply.take(80)}"
                                }.onFailure { err ->
                                    statusMsg = "Test failed: ${err.message}"
                                }
                            }
                        }
                    ) { Text("Test") }
                }

                if (fetchedModels.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        fetchedModels.forEach { m ->
                            AssistChip(
                                onClick = { model = m },
                                label = { Text(m) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = contextWindow,
                    onValueChange = { contextWindow = it.filter(Char::isDigit) },
                    label = { Text("Context window (tokens)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tool calling", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = supportsTools, onCheckedChange = { supportsTools = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Streaming SSE", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = stream, onCheckedChange = { stream = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Set as default", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = setDefault, onCheckedChange = { setDefault = it })
                }

                statusMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val cfg = buildConfig()
                    val err = cfg.validate()
                    if (err != null) {
                        statusMsg = err
                    } else {
                        AikoEngine.saveProvider(cfg, setDefault)
                        onSaved()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
