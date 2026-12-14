package com.suvo.aiko.app.ui.model

import androidx.lifecycle.viewModelScope
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.uikit.base.ComposeMVIViewModel
import com.suvo.aiko.api.screen.OpenKind
import com.suvo.aiko.api.screen.OpenResult
import com.suvo.aiko.api.screen.Screens
import com.suvo.aiko.app.screen.RecentVirtualDisplayAppsStore
import com.suvo.aiko.app.screen.VirtualDisplayAppItem
import com.suvo.aiko.app.screen.loadVirtualDisplayAppItems
import com.suvo.aiko.app.screen.resolveRecentAppItems
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.service.findService
import kotlinx.coroutines.launch

internal data class VirtualDisplayUiState(
    val isLoadingApps: Boolean = true,
    val creatingPackageName: String? = null,
    val recentApps: List<VirtualDisplayAppItem> = emptyList(),
    val allApps: List<VirtualDisplayAppItem> = emptyList(),
) {
    val isCreating: Boolean get() = creatingPackageName != null
}

internal sealed interface VirtualDisplayIntent {
    data class CreateAndLaunch(
        val conversationId: String,
        val packageName: String,
    ) : VirtualDisplayIntent
}

internal sealed interface VirtualDisplayEffect {
    data object CreatedAndClose : VirtualDisplayEffect
    data class Failed(val code: String) : VirtualDisplayEffect
}

internal class VirtualDisplayViewModel :
    ComposeMVIViewModel<VirtualDisplayIntent, VirtualDisplayUiState, VirtualDisplayEffect>() {

    init {
        viewModelScope.launch {
            RecentVirtualDisplayAppsStore.ensureLoaded()
            val allApps = loadVirtualDisplayAppItems()
            val recent = resolveRecentAppItems(
                RecentVirtualDisplayAppsStore.recentPackages.value,
                allApps,
            )
            updateState {
                copy(
                    isLoadingApps = false,
                    allApps = allApps,
                    recentApps = recent,
                )
            }
        }
        viewModelScope.launch {
            RecentVirtualDisplayAppsStore.recentPackages.collect { recentPackages ->
                val currentAll = currentState.allApps
                if (currentAll.isNotEmpty()) {
                    updateState {
                        copy(recentApps = resolveRecentAppItems(recentPackages, currentAll))
                    }
                }
            }
        }
    }

    override fun initUiState(): VirtualDisplayUiState = VirtualDisplayUiState()

    override suspend fun handleIntent(intent: VirtualDisplayIntent) {
        when (intent) {
            is VirtualDisplayIntent.CreateAndLaunch -> createAndLaunch(
                conversationId = intent.conversationId,
                packageName = intent.packageName,
            )
        }
    }

    private suspend fun createAndLaunch(
        conversationId: String,
        packageName: String,
    ) {
        if (currentState.isCreating) return
        val screens = findService<Screens>()
        if (screens == null) {
            sendEffect(VirtualDisplayEffect.Failed("SERVICE_UNAVAILABLE"))
            return
        }
        updateState { copy(creatingPackageName = packageName) }
        try {
            // WHY: manual virtual display launch counts as explicit phone-use consent.
            XRepo.setPhoneUseConsentGranted(true)
            when (val result = screens.open(OpenKind.VirtualDisplay, ownerConversationId = conversationId)) {
                is OpenResult.Opened -> {
                    screens.launchApp(result.info.id, packageName)
                    sendEffect(VirtualDisplayEffect.CreatedAndClose)
                }

                is OpenResult.Rejected -> {
                    Logger.w(LOG_TAG, "open virtual display rejected code=${result.code}")
                    sendEffect(VirtualDisplayEffect.Failed(result.code))
                }

                is OpenResult.Unsupported -> {
                    sendEffect(VirtualDisplayEffect.Failed("UNSUPPORTED"))
                }
            }
        } finally {
            updateState { copy(creatingPackageName = null) }
        }
    }

    private companion object {
        const val LOG_TAG = "suvo_aiko_VirtualDisplayVM"
    }
}
