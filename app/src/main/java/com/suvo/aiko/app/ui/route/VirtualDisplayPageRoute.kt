package com.suvo.aiko.app.ui.route

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.infra.nav.pageViewModel
import com.suvo.aiko.uikit.screen.ReportTitleBarCollapsed
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import com.suvo.aiko.uikit.scroll.rememberAikoOverscrollController
import com.suvo.aiko.app.R
import com.suvo.aiko.app.screen.VirtualDisplayAppPicker
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.model.VirtualDisplayEffect
import com.suvo.aiko.app.ui.model.VirtualDisplayIntent
import com.suvo.aiko.app.ui.model.VirtualDisplayViewModel
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage

@Composable
internal fun VirtualDisplayPageRoute(
    page: VirtualDisplayPage,
    onBack: () -> Unit,
) {
    val viewModel = pageViewModel<VirtualDisplayViewModel>()
    val uiState by viewModel.uiStateFlow.collectAsState()
    val gridState = rememberLazyGridState()
    val overscrollController = rememberAikoOverscrollController()

    ReportTitleBarCollapsed {
        gridState.firstVisibleItemIndex > 0 ||
            gridState.firstVisibleItemScrollOffset > 0 ||
            overscrollController.overscrollOffset.value < 0f
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                VirtualDisplayEffect.CreatedAndClose -> onBack()
                is VirtualDisplayEffect.Failed -> {
                    AikoToast.show("Virtual Display failed (${effect.code}). Enable Shizuku & Display Over Other Apps permission.")
                }
            }
        }
    }

    val topPadding = aikoScreenTopPadding(16.dp)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    VirtualDisplayAppPicker(
        recentApps = uiState.recentApps,
        allApps = uiState.allApps,
        isLoading = uiState.isLoadingApps,
        enabled = !uiState.isCreating,
        loadingPackageName = uiState.creatingPackageName,
        gridState = gridState,
        overscrollController = overscrollController,
        compact = false,
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = topPadding,
            bottom = navBottom + 20.dp,
        ),
        onSelectApp = { packageName ->
            viewModel.sendIntent(
                VirtualDisplayIntent.CreateAndLaunch(
                    conversationId = page.conversationId,
                    packageName = packageName,
                )
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    )
}
