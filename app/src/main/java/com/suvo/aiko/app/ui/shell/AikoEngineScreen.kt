package com.suvo.aiko.app.ui.shell

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.brief.AikoMemoryRepository
import com.suvo.aiko.app.ui.helper.AikoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AikoEngineScreen(
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenVirtualDisplay: () -> Unit,
    onOpenTeachByDemo: () -> Unit,
) {
    AikoTheme {
        val colors = AikoThemeTokens.colors
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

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
                        text = "Engine & Runtime",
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
            ) {
                item(key = "engine_appearance") {
                    AikoAppearanceSwitcher(modifier = Modifier.padding(bottom = 16.dp))
                    AikoHairlineDivider()
                }

                item(key = "sec_core") {
                    SectionLabel("Core Agent OS")
                    EngineFlatRow(
                        icon = Icons.Rounded.Key,
                        title = "Models & API Keys",
                        subtitle = "Add, switch, or edit LLM providers (BYOK)",
                        onClick = onOpenModels,
                    )
                    AikoHairlineDivider()
                    EngineFlatRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Phone Use · Virtual Display",
                        subtitle = "4-column app picker & floating PiP overlay",
                        onClick = onOpenVirtualDisplay,
                    )
                    AikoHairlineDivider()
                    EngineFlatRow(
                        icon = Icons.Rounded.FiberManualRecord,
                        title = "Teach by Demo",
                        subtitle = "Record taps & typing into replayable playbooks",
                        onClick = onOpenTeachByDemo,
                    )
                    AikoHairlineDivider()
                    EngineFlatRow(
                        icon = Icons.Rounded.Sync,
                        title = "Sync Standing Rules & Memory",
                        subtitle = "Inject saved memory into active Aiko agent",
                        onClick = {
                            AikoMemoryRepository.syncPromptToActiveAgent()
                            AikoToast.show("Synced Rules & Memory")
                        },
                    )
                    AikoHairlineDivider()
                }

                item(key = "sec_permissions") {
                    SectionLabel("Android System Permissions")
                    EngineFlatRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service",
                        subtitle = "Required for Phone-Use UI tree & Teach by Demo",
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
                    )
                    AikoHairlineDivider()
                    EngineFlatRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps",
                        subtitle = "Required for Floating PiP & Pointer Overlay",
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }.onFailure {
                                AikoToast.show("Could not open Overlay Permission Settings")
                            }
                        },
                    )
                    AikoHairlineDivider()
                }

                item(key = "sec_storage") {
                    SectionLabel("Storage & System")
                    EngineFlatRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = "Clear Local Cache",
                        subtitle = "Remove temporary files without touching bots or keys",
                        onClick = {
                            scope.launch {
                                val freedKb = withContext(Dispatchers.IO) {
                                    val dir = context.cacheDir
                                    val before = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                    dir.listFiles()?.forEach { it.deleteRecursively() }
                                    (before / 1024L).coerceAtLeast(0L)
                                }
                                AikoToast.show("Cleared ${freedKb} KB of cache")
                            }
                        },
                    )
                    AikoHairlineDivider()
                    Column(modifier = Modifier.padding(top = 18.dp, bottom = 12.dp)) {
                        Text(
                            text = "Aiko Agent OS",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Package: ${context.packageName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = AikoThemeTokens.colors.textSecondary,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun EngineFlatRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = AikoThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(17.dp),
        )
    }
}
