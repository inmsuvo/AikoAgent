package com.suvo.aiko.app.ui.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.uikit.base.BaseTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.suvo.aiko.uikit.control.AikoSlider
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.infra.shape.G2CardShape
import com.suvo.aiko.uikit.screen.ProvideAikoScreenContentForPreview
import com.suvo.aiko.uikit.screen.ReportTitleBarCollapsed
import com.suvo.aiko.uikit.screen.aikoActionButtonBottomPadding
import com.suvo.aiko.uikit.screen.aikoScreenBottomPadding
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import com.suvo.aiko.uikit.scroll.AikoScrollableContainer
import com.suvo.aiko.uikit.scroll.rememberAikoOverscrollController
import com.suvo.aiko.uikit.scroll.rememberAikoScrollStateAdapter
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.chat.composable.text.AssistantMarkdownPreviewText
import com.suvo.aiko.app.ui.chat.composable.text.AssistantOutputText
import com.suvo.aiko.app.ui.chat.composable.text.LocalMarkdownScale
import com.suvo.aiko.app.ui.model.MarkdownScaleIntent
import com.suvo.aiko.app.ui.model.MarkdownScaleViewModel
import com.suvo.aiko.app.ui.model.MaxScaleRatio
import com.suvo.aiko.app.ui.model.MinScaleRatio

@Composable
fun MarkdownScalePageContent(
    modifier: Modifier = Modifier,
    viewModel: MarkdownScaleViewModel = pageViewModel(),
) {
    val uiState by viewModel.uiStateFlow.collectAsState()
    val scrollState = rememberScrollState()
    val overscrollController = rememberAikoOverscrollController()
    val scrollbarState = rememberAikoScrollStateAdapter(scrollState, overscrollController)

    ReportTitleBarCollapsed {
        scrollState.value > 0 || overscrollController.overscrollOffset.value < 0f
    }

    LaunchedEffect(Unit) {
        viewModel.sendIntent(MarkdownScaleIntent.Load)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AikoScrollableContainer(
            state = scrollbarState,
            overscrollController = overscrollController,
            topClearance = aikoScreenTopPadding(16.dp),
            bottomClearance = aikoScreenBottomPadding(168.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        top = aikoScreenTopPadding(16.dp),
                        bottom = aikoScreenBottomPadding(168.dp),
                    )
                    .padding(horizontal = 16.dp),
            ) {
                CompositionLocalProvider(LocalMarkdownScale provides uiState.previewScale) {
                    AssistantOutputText(
                        text = AssistantMarkdownPreviewText.trim(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        val cardShape = G2CardShape(28.dp)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = aikoActionButtonBottomPadding(8.dp))
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, cardShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            val displayedPercent = uiState.scalePercent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ui_settings_markdown_scale_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$displayedPercent%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "A",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 20.dp),
                )

                AikoSlider(
                    value = { uiState.scale },
                    onValueChange = { newScale ->
                        viewModel.sendIntent(MarkdownScaleIntent.ChangeScale(newScale))
                    },
                    onValueChangeFinished = {
                        viewModel.sendIntent(MarkdownScaleIntent.CommitScale())
                    },
                    valueRange = MinScaleRatio..MaxScaleRatio,
                    modifier = Modifier.weight(1f),
                )

                Text(
                    text = "A",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp),
                )
            }
        }
    }
}

@Preview(
    name = "Markdown Scale Page Preview",
    showBackground = true,
    widthDp = 420,
    heightDp = 840,
)
@Composable
private fun MarkdownScalePagePreview() {
    BaseTheme {
        ProvideAikoScreenContentForPreview(
            topPadding = 56.dp,
            bottomPadding = 32.dp,
            actionButtonBottomPadding = 24.dp,
        ) {
            MarkdownScalePageContent(
                viewModel = MarkdownScaleViewModel(),
            )
        }
    }
}
