package com.suvo.aiko.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.model.ProviderSpec
import com.suvo.aiko.app.ui.model.ProviderSpecs
import com.suvo.aiko.repo.AvailableModelItem
import com.suvo.aiko.repo.AvailableModelSource
import com.suvo.aiko.repo.SavedLlmConfig
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.uikit.infra.shape.G2CapsuleShape
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
internal fun AikoModelsScreen(
    onBack: () -> Unit,
) {
    AikoTheme {
        val colors = AikoThemeTokens.colors
        val scope = rememberCoroutineScope()

        var configs by remember { mutableStateOf<List<SavedLlmConfig>>(emptyList()) }
        var activeId by remember { mutableStateOf<String?>(null) }
        var showEditor by remember { mutableStateOf(false) }

        var editingId by remember { mutableStateOf<String?>(null) }
        var selectedProvider by remember { mutableStateOf<ProviderSpec>(ProviderSpecs.all.first()) }
        var nameInput by remember { mutableStateOf("") }
        var apiKeyInput by remember { mutableStateOf("") }
        var modelInput by remember { mutableStateOf("") }
        var endpointInput by remember { mutableStateOf("") }
        var protocolInput by remember { mutableStateOf("openai-responses") }
        var showApiKey by remember { mutableStateOf(false) }
        var isSaving by remember { mutableStateOf(false) }

        fun reloadConfigs() {
            scope.launch {
                val doc = withContext(Dispatchers.IO) {
                    runCatching { XRepo.llmConfigs.document() }.getOrNull()
                }
                if (doc != null) {
                    configs = doc.configs.sortedByDescending { it.updatedAt }
                    activeId = doc.activeId
                    if (doc.configs.isEmpty() && !showEditor) {
                        val first = ProviderSpecs.all.first()
                        selectedProvider = first
                        editingId = null
                        nameInput = first.brandName
                        endpointInput = first.officialEndpoint
                        modelInput = first.initialModelId ?: first.exampleModelId
                        protocolInput = first.defaultProtocol
                        apiKeyInput = ""
                        showEditor = true
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            reloadConfigs()
        }

        fun openNewEditor(spec: ProviderSpec = ProviderSpecs.all.first()) {
            editingId = null
            selectedProvider = spec
            nameInput = spec.brandName
            endpointInput = spec.officialEndpoint
            modelInput = spec.initialModelId ?: spec.exampleModelId
            protocolInput = spec.defaultProtocol
            apiKeyInput = ""
            showApiKey = false
            showEditor = true
        }

        fun openEditConfig(cfg: SavedLlmConfig) {
            editingId = cfg.id
            selectedProvider = ProviderSpecs.find(cfg.provider)
            nameInput = cfg.name
            endpointInput = cfg.endpoint
            modelInput = cfg.model
            protocolInput = cfg.protocol
            apiKeyInput = cfg.apiKey
            showApiKey = false
            showEditor = true
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .navigationBarsPadding()
                .imePadding(),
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
                        text = "Models & API Keys",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                },
                right = {
                    AikoCircleIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add API Key",
                        onClick = { openNewEditor() },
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
                if (showEditor) {
                    item(key = "model_editor") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (editingId == null) "Connect LLM Provider" else "Edit Provider Config",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                )
                                if (configs.isNotEmpty()) {
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier
                                            .clickable { showEditor = false }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ProviderSpecs.all, key = { it.id }) { spec ->
                                    val selected = spec.id == selectedProvider.id
                                    AikoLightPill(
                                        containerColor = if (selected) colors.primaryCta else colors.surfacePill,
                                        onClick = {
                                            selectedProvider = spec
                                            if (editingId == null) {
                                                nameInput = spec.brandName
                                            }
                                            endpointInput = spec.officialEndpoint
                                            modelInput = spec.initialModelId ?: spec.exampleModelId
                                            protocolInput = spec.defaultProtocol
                                        },
                                    ) {
                                        Text(
                                            text = spec.brandName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) colors.onPrimaryCta else colors.textPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }

                            FlatLabeledField(
                                label = "API Key",
                                value = apiKeyInput,
                                placeholder = "Paste your ${selectedProvider.brandName} API key…",
                                onValueChange = { apiKeyInput = it },
                                isSecret = !showApiKey,
                                trailing = {
                                    IconButton(
                                        onClick = { showApiKey = !showApiKey },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle Key Visibility",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                },
                            )

                            FlatLabeledField(
                                label = "Model ID",
                                value = modelInput,
                                placeholder = selectedProvider.exampleModelId,
                                onValueChange = { modelInput = it },
                            )

                            FlatLabeledField(
                                label = "API Endpoint",
                                value = endpointInput,
                                placeholder = selectedProvider.officialEndpoint,
                                onValueChange = { endpointInput = it },
                            )

                            FlatLabeledField(
                                label = "Config Name",
                                value = nameInput,
                                placeholder = selectedProvider.brandName,
                                onValueChange = { nameInput = it },
                            )

                            Spacer(Modifier.height(4.dp))

                            AikoLightPill(
                                modifier = Modifier.fillMaxWidth(),
                                shape = G2CapsuleShape(),
                                containerColor = colors.primaryCta,
                                onClick = {
                                    if (isSaving) return@AikoLightPill
                                    val cleanKey = apiKeyInput.trim()
                                    val cleanModel = modelInput.trim()
                                    val cleanEndpoint = endpointInput.trim().trimEnd('/')
                                    if (cleanKey.isEmpty()) {
                                        AikoToast.show("Please enter an API key")
                                        return@AikoLightPill
                                    }
                                    if (cleanModel.isEmpty()) {
                                        AikoToast.show("Please enter a Model ID")
                                        return@AikoLightPill
                                    }
                                    if (cleanEndpoint.isEmpty()) {
                                        AikoToast.show("Please enter an API Endpoint")
                                        return@AikoLightPill
                                    }
                                    isSaving = true
                                    scope.launch {
                                        try {
                                            val now = System.currentTimeMillis()
                                            val id = editingId ?: "cfg_${UUID.randomUUID().toString().take(8)}"
                                            val cfg = SavedLlmConfig(
                                                id = id,
                                                name = nameInput.trim().ifBlank { selectedProvider.brandName },
                                                provider = selectedProvider.id,
                                                endpoint = cleanEndpoint,
                                                apiKey = cleanKey,
                                                model = cleanModel,
                                                availableModels = listOf(
                                                    AvailableModelItem(cleanModel, AvailableModelSource.Custom),
                                                ),
                                                protocol = protocolInput.ifBlank { selectedProvider.defaultProtocol },
                                                supportsImages = true,
                                                prompt = "",
                                                proxy = "",
                                                createdAt = now,
                                                updatedAt = now,
                                            )
                                            val savedId = withContext(Dispatchers.IO) {
                                                val resultId = XRepo.llmConfigs.upsert(cfg) ?: id
                                                XRepo.llmConfigs.setActive(resultId)
                                                resultId
                                            }
                                            showEditor = false
                                            activeId = savedId
                                            reloadConfigs()
                                            AikoToast.show("Saved & activated ${cfg.name} (${cfg.model})")
                                        } catch (e: Throwable) {
                                            AikoToast.show("Failed to save config: ${e.message ?: "unknown error"}")
                                        } finally {
                                            isSaving = false
                                        }
                                    }
                                },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isSaving) "Saving…" else "Save & Activate",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onPrimaryCta,
                                    )
                                }
                            }
                        }
                        AikoHairlineDivider()
                    }
                }

                item(key = "saved_header") {
                    Text(
                        text = "Saved Configurations (${configs.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                    )
                }

                if (configs.isEmpty()) {
                    item(key = "empty_configs") {
                        Text(
                            text = "No API keys saved yet. Add one above to chat with Aiko and run agents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                } else {
                    items(configs, key = { it.id }) { cfg ->
                        val isActive = cfg.id == activeId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            XRepo.llmConfigs.setActive(cfg.id)
                                        }
                                        activeId = cfg.id
                                        AikoToast.show("Active model: ${cfg.name} (${cfg.model})")
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = cfg.name.ifBlank { cfg.provider },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isActive) {
                                        Text(
                                            text = "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent,
                                        )
                                    }
                                }
                                Text(
                                    text = "${cfg.model} · ${cfg.provider}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            IconButton(
                                onClick = { openEditConfig(cfg) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            XRepo.llmConfigs.delete(cfg.id)
                                        }
                                        reloadConfigs()
                                        AikoToast.show("Deleted ${cfg.name}")
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = colors.danger,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                        AikoHairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun FlatLabeledField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    isSecret: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = AikoThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.textSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2CardShape(12.dp))
                .background(colors.surfacePill)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    visualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailing?.invoke()
        }
    }
}
