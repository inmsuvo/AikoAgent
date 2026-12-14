package com.suvo.aiko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.suvo.aiko.harness.AgentModel
import com.suvo.aiko.nativebridge.AikoNativeEngine

@Composable
fun VaultScreen(
    state: AikoUiState,
    onSaveProvider: (AgentModel.ProviderType, String, String, String, String) -> Unit,
    onRemoveRule: (String) -> Unit
) {
    val cfg = state.providerConfig
    var selectedType by remember(cfg) { mutableStateOf(cfg?.providerType ?: AgentModel.ProviderType.GEMINI) }
    var baseUrl by remember(cfg) { mutableStateOf(cfg?.baseUrl ?: "https://generativelanguage.googleapis.com") }
    var apiKey by remember(cfg) { mutableStateOf(cfg?.apiKey ?: "") }
    var fastModel by remember(cfg) { mutableStateOf(cfg?.fastModel ?: "gemini-2.5-flash") }
    var reasoningModel by remember(cfg) { mutableStateOf(cfg?.reasoningModel ?: "gemini-2.5-pro") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoDesign.BgCanvas),
        contentPadding = PaddingValues(AikoDesign.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(AikoDesign.SpaceSm)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Vault & Brain", style = MaterialTheme.typography.headlineSmall)
                StatusPill("C++ Engine", AikoNativeEngine.isLoaded())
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
                Text("BYOK Model Router", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgentModel.ProviderType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = {
                                selectedType = t
                                baseUrl = when (t) {
                                    AgentModel.ProviderType.ANTHROPIC -> "https://api.anthropic.com"
                                    AgentModel.ProviderType.GEMINI -> "https://generativelanguage.googleapis.com"
                                    AgentModel.ProviderType.OPENAI_COMPAT -> "https://api.openai.com"
                                }
                            },
                            label = { Text(t.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Base URL") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API Key") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = fastModel,
                    onValueChange = { fastModel = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Fast model (heartbeats & routing)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = reasoningModel,
                    onValueChange = { reasoningModel = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Reasoning model (planning & coding)") },
                    singleLine = true
                )
                Button(onClick = { onSaveProvider(selectedType, baseUrl, apiKey, fastModel, reasoningModel) }) {
                    Text("Save BYOK Config", color = AikoDesign.BgCanvas)
                }
            }
        }

        item {
            Text("Standing Rules (${state.standingRules.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(state.standingRules, key = { it.id }) { rule ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusSm))
                    .background(AikoDesign.BgSurface)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(rule.label, style = MaterialTheme.typography.bodyMedium)
                    Text("${rule.toolName} -> ${rule.decision.name}", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { onRemoveRule(rule.id) }) {
                    Text("Remove", color = AikoDesign.AccentDanger)
                }
            }
        }

        item {
            Text("3-Tier Memory (${state.memories.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(state.memories.take(15), key = { it.id }) { mem ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusSm))
                    .background(AikoDesign.BgSurface)
                    .padding(12.dp)
            ) {
                Text(mem.tier.name, style = MaterialTheme.typography.labelSmall, color = AikoDesign.AccentPrimary)
                Text(mem.content, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            Text("Audit Trail (${state.auditEntries.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(state.auditEntries.take(20), key = { it.id }) { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AikoDesign.RadiusSm))
                    .background(AikoDesign.BgSurface)
                    .padding(10.dp)
            ) {
                Text("${entry.action} [${entry.outcome}]", style = MaterialTheme.typography.labelSmall, color = AikoDesign.AccentOk)
                Text(entry.detail, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
