package com.suvo.aiko.app.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.ui.model.ProviderSpec
import com.suvo.aiko.app.ui.model.ProviderSpecs
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup

private data class SettingsSection(
    val header: String,
    val groups: List<AikoSettingsGroup>,
)

private val AikoSettingsSections = listOf(
    SettingsSection(
        header = "Models & Intelligence",
        groups = listOf(
            AikoSettingsGroup.ModelConfig,
            AikoSettingsGroup.Memory,
            AikoSettingsGroup.ContextInjection,
            AikoSettingsGroup.RuntimeControl,
        ),
    ),
    SettingsSection(
        header = "Tools, Skills & MCP",
        groups = listOf(
            AikoSettingsGroup.Tools,
            AikoSettingsGroup.Skills,
            AikoSettingsGroup.Mcp,
            AikoSettingsGroup.McpService,
            AikoSettingsGroup.QuickPrompts,
            AikoSettingsGroup.Actions,
        ),
    ),
    SettingsSection(
        header = "Automation & Safety Rules",
        groups = listOf(
            AikoSettingsGroup.Takeover,
            AikoSettingsGroup.ExecutionRules,
            AikoSettingsGroup.MaskingRules,
            AikoSettingsGroup.Hook,
        ),
    ),
    SettingsSection(
        header = "System & Storage",
        groups = listOf(
            AikoSettingsGroup.GeneralSettings,
            AikoSettingsGroup.Backup,
            AikoSettingsGroup.Storage,
            AikoSettingsGroup.About,
        ),
    ),
)

@Composable
internal fun AikoSettingsScreen(
    onBack: () -> Unit,
    onOpenGroup: (AikoSettingsGroup) -> Unit,
) {
    AikoTheme {
        val colors = AikoThemeTokens.colors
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
                        text = "Aiko Settings",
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                item(key = "aiko_appearance_top") {
                    AikoAppearanceSwitcher(modifier = Modifier.padding(bottom = 16.dp))
                    AikoHairlineDivider()
                }

                AikoSettingsSections.forEach { section ->
                    item(key = "sec_${section.header}") {
                        Text(
                            text = section.header,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                        )
                    }
                    items(section.groups, key = { it.name }) { group ->
                        val title = stringResource(group.titleRes)
                        val summary = group.summaryRes?.let { stringResource(it) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenGroup(group) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                )
                                if (!summary.isNullOrBlank()) {
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        AikoHairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
internal fun AikoProviderPickerScreen(
    onBack: () -> Unit,
    onSelectProvider: (ProviderSpec) -> Unit,
) {
    AikoTheme {
        val colors = AikoThemeTokens.colors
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
                        text = "Choose Provider",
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                item(key = "provider_intro") {
                    Text(
                        text = "Connect your LLM provider API key (BYOK) to power Aiko and all multi-bot agents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    AikoHairlineDivider()
                }

                items(ProviderSpecs.all, key = { it.id }) { spec ->
                    val summary = spec.summaryRes?.let { stringResource(it) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProvider(spec) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.surfacePill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(spec.iconRes),
                                contentDescription = spec.brandName,
                                colorFilter = if (spec.tintIcon) ColorFilter.tint(colors.textPrimary) else null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.brandName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                            )
                            if (!summary.isNullOrBlank()) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    AikoHairlineDivider()
                }
            }
        }
    }
}

@Composable
internal fun AikoAppearanceScreen(
    onBack: () -> Unit,
) {
    AikoTheme {
        val colors = AikoThemeTokens.colors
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
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                },
            )
            AikoHairlineDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AikoAppearanceSwitcher()
                AikoHairlineDivider()
                Text(
                    text = "Switch instantly between Day / Night / Auto and Liquid Glass / Material / Flat Minimal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}
