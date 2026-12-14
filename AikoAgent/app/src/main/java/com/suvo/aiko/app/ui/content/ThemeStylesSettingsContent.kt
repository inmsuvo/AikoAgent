package com.suvo.aiko.app.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.button.AikoButton
import com.suvo.aiko.uikit.button.AikoTonalButton
import com.suvo.aiko.uikit.control.AikoLoadingIndicator
import com.suvo.aiko.uikit.control.AikoSlider
import com.suvo.aiko.uikit.control.AikoSwitch
import com.suvo.aiko.uikit.infra.LiquidScreenTitle
import com.suvo.aiko.uikit.infra.LocalScreenBackdrop
import com.suvo.aiko.uikit.infra.component.SettingsConnectedGroup
import com.suvo.aiko.uikit.infra.component.SettingsListPageContent
import com.suvo.aiko.uikit.infra.component.settings.item.SettingCardItem
import com.suvo.aiko.uikit.infra.component.settings.item.SettingTrailingSlot
import com.suvo.aiko.uikit.infra.component.settings.item.SettingsTokens
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.screen.TitleDirection
import com.suvo.aiko.uikit.screen.AikoTopBar
import com.suvo.aiko.uikit.screen.AikoTopBarDefaults
import com.suvo.aiko.uikit.textfield.AikoOutlinedTextField
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.home.composer.AikoChatComposer
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.app.ui.model.ThemeStylesIntent
import com.suvo.aiko.app.ui.model.ThemeStylesViewModel

@Composable
fun ThemeStylesSettingsContent(
    viewModel: ThemeStylesViewModel = pageViewModel(),
) {
    val uiState by viewModel.uiStateFlow.collectAsState()

    val styleOptions = listOf(
        ThemeStyleOption(ThemeStyle.LiquidGlass, stringResource(R.string.ui_theme_style_liquid)),
        ThemeStyleOption(ThemeStyle.Material3, stringResource(R.string.ui_theme_style_md3)),
        ThemeStyleOption(ThemeStyle.Material3Expressive, stringResource(R.string.ui_theme_style_md3e)),
    )

    @Composable
    fun styleLabel(style: ThemeStyle): String = when (style) {
        ThemeStyle.LiquidGlass -> stringResource(R.string.ui_theme_style_liquid)
        ThemeStyle.Material3 -> stringResource(R.string.ui_theme_style_md3)
        ThemeStyle.Material3Expressive -> stringResource(R.string.ui_theme_style_md3e)
    }

    val unifiedStyle = ThemeController.unifiedThemeStyleOrNull()
    val unifiedLabel = unifiedStyle?.let { styleLabel(it) }
        ?: stringResource(R.string.ui_theme_style_custom)

    @Composable
    fun partStyleLabel(part: UiStylePart): String =
        styleLabel(ThemeController.resolvedStyle(part))

    CompositionLocalProvider(
        LocalScreenBackdrop provides null,
    ) {
        SettingsListPageContent {
            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    SettingCardItem(
                        title = stringResource(R.string.ui_theme_style_unified),
                        summary = null,
                        trailingSlot = SettingTrailingSlot.Preview(
                            text = unifiedLabel,
                            showChevron = true,
                        ),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenUnifiedDialog) },
                    )
                }
            }

            BareComponentDivider()

            SettingsConnectedGroup(title = stringResource(R.string.ui_theme_group_layout)) {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_top_bar_plate),
                        currentStyleText = partStyleLabel(UiStylePart.TopBarPlate),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.TopBarPlate)) },
                    )
                }
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_top_bar_buttons),
                        currentStyleText = partStyleLabel(UiStylePart.TopBarButtons),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.TopBarButtons)) },
                    )
                }
            }

            BareComponentDivider()

            var searchQuery by remember { mutableStateOf("") }
            var searchActive by remember { mutableStateOf(false) }

            val searchBarTitle = remember(searchActive, searchQuery) {
                LiquidScreenTitle.Content(
                    key = "theme_styles_search_bar",
                    content = {
                        AikoSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            isActive = searchActive,
                            onActiveChange = { searchActive = it },
                            onClearQuery = { searchQuery = "" },
                            onExitSearch = {
                                searchActive = false
                                searchQuery = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                )
            }

            AikoTopBar(
                title = searchBarTitle,
                titleDirection = TitleDirection.None,
                baseTitleAlpha = 1f,
                topInset = 0.dp,
                leftButton = if (!searchActive) {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                        )
                    }
                } else null,
                rightButton = if (!searchActive) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                        )
                    }
                } else null,
                onLeftClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.TopBarButtons)) },
                onRightClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.TopBarButtons)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AikoTopBarDefaults.ButtonSlotHeight),
            )

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_search),
                        currentStyleText = partStyleLabel(UiStylePart.Search),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Search)) },
                    )
                }
            }

            BareComponentDivider()

            var composerText by remember { mutableStateOf("") }
            AikoChatComposer(
                value = composerText,
                onValueChange = { composerText = it },
                onSendClick = {},
                onStopClick = {},
                isGenerating = false,
                modifier = Modifier.fillMaxWidth(),
            )

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_composer),
                        currentStyleText = partStyleLabel(UiStylePart.Composer),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Composer)) },
                    )
                }
            }

            BareComponentDivider()

            var switchChecked by remember { mutableStateOf(true) }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AikoSwitch(
                    checked = switchChecked,
                    onCheckedChange = { switchChecked = it },
                )
            }

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_switch),
                        currentStyleText = partStyleLabel(UiStylePart.Switch),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Switch)) },
                    )
                }
            }

            BareComponentDivider()

            var sliderValue by remember { mutableFloatStateOf(0.6f) }
            AikoSlider(
                value = { sliderValue },
                onValueChange = { sliderValue = it },
                modifier = Modifier.fillMaxWidth(),
            )

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_slider),
                        currentStyleText = partStyleLabel(UiStylePart.Slider),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Slider)) },
                    )
                }
            }

            BareComponentDivider()

            var sampleText by remember { mutableStateOf("Aiko") }
            AikoOutlinedTextField(
                value = sampleText,
                onValueChange = { sampleText = it },
                placeholder = stringResource(R.string.ui_theme_preview_input_hint),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_text_field),
                        currentStyleText = partStyleLabel(UiStylePart.TextField),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.TextField)) },
                    )
                }
            }

            BareComponentDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AikoButton(
                    text = stringResource(R.string.ui_theme_preview_primary_btn),
                    onClick = {},
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                AikoTonalButton(
                    text = stringResource(R.string.ui_theme_preview_tonal_btn),
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
            }

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_button),
                        currentStyleText = partStyleLabel(UiStylePart.Button),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Button)) },
                    )
                }
            }

            BareComponentDivider()

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AikoLoadingIndicator(size = 36.dp)
            }

            SettingsConnectedGroup {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_loading),
                        currentStyleText = partStyleLabel(UiStylePart.Loading),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Loading)) },
                    )
                }
            }

            BareComponentDivider()

            SettingsConnectedGroup(title = stringResource(R.string.ui_theme_group_system)) {
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_page_scroll),
                        currentStyleText = partStyleLabel(UiStylePart.PageScroll),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.PageScroll)) },
                    )
                }
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_dialog),
                        currentStyleText = partStyleLabel(UiStylePart.Dialog),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Dialog)) },
                    )
                }
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_menu),
                        currentStyleText = partStyleLabel(UiStylePart.Menu),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Menu)) },
                    )
                }
                item { shape, isStandalone, _ ->
                    ComponentSettingRow(
                        title = stringResource(R.string.ui_theme_part_settings),
                        currentStyleText = partStyleLabel(UiStylePart.Settings),
                        shape = shape,
                        isStandaloneCard = isStandalone,
                        onClick = { viewModel.sendIntent(ThemeStylesIntent.OpenPartDialog(UiStylePart.Settings)) },
                    )
                }
            }
        }
    }

    ThemeStylesDialogs(
        uiState = uiState,
        viewModel = viewModel,
        styleOptions = styleOptions,
        unifiedStyle = unifiedStyle,
    )
}

@Composable
private fun BareComponentDivider(
    modifier: Modifier = Modifier,
) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun ComponentSettingRow(
    title: String,
    currentStyleText: String,
    onClick: () -> Unit,
    shape: Shape = G2CardShape(SettingsTokens.CardCornerRadius),
    isStandaloneCard: Boolean = false,
) {
    SettingCardItem(
        title = title,
        summary = null,
        trailingSlot = SettingTrailingSlot.Preview(
            text = currentStyleText,
            showChevron = true,
        ),
        shape = shape,
        isStandaloneCard = isStandaloneCard,
        onClick = onClick,
    )
}

