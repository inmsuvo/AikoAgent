package com.suvo.aiko.app

import android.app.Application
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.api.McpService
import com.suvo.aiko.api.util.runCatchingCancellable
import com.suvo.aiko.app.conversation.ConversationRepo
import com.suvo.aiko.app.notification.ResidentNotificationManager
import com.suvo.aiko.app.notification.TurnNotificationManager
import com.suvo.aiko.app.overlay.FloatingBallOverlayManager
import com.suvo.aiko.app.screen.PhonePointer
import com.suvo.aiko.app.wakelock.AgentWakeLockController
import com.suvo.aiko.business.permission.Permission
import com.suvo.aiko.business.permission.PermissionManager
import com.suvo.aiko.business.permission.PermissionState
import com.suvo.aiko.chat.agentic.device.AppInfoProvider
import com.suvo.aiko.chat.agentic.python.PyRuntime
import com.suvo.aiko.repo.UpdateCheckHolder
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val APP_LOG_TAG = "suvo_aiko_App"

internal object AppStartup {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(application: Application) {
        launchWarmups()
        watchProcess(application)
    }

    private fun launchWarmups() {
        ioScope.launch(Dispatchers.IO) {
            UpdateCheckHolder.runOnce(BuildConfig.VERSION_NAME)
        }
        StartupWrites.track(
            ioScope,
            { XRepo.tryPutDefaultSettings() },
            { XRepo.skills.seedDefaults() },
            { XRepo.seedPyTools() },
        )
        ioScope.launch(Dispatchers.IO) {
            XRepo.cloudFacts.refreshOpenRouterIfStale()
        }
        ioScope.launch(Dispatchers.IO) {
            PyRuntime.warmUp()
        }
        ioScope.launch(Dispatchers.IO) {
            runCatchingCancellable {
                AppInfoProvider.warmUp()
            }.onFailure { error ->
                Logger.w(APP_LOG_TAG, "app info warmup failed: ${error.message}")
            }
        }
        ioScope.launch(Dispatchers.IO) {
            delay(2_000L.milliseconds)
            runCatchingCancellable {
                ConversationRepo.cleanAllOrphanImages()
            }
        }
    }

    private fun watchProcess(application: Application) {
        observeFloatingBall(application)
        observeResidentNotification(application)
        observeMcpService()
        AgentWakeLockController.start(application, ioScope)
        PhonePointer.watch(ioScope)
        TurnNotificationManager.init(application)
    }

    private fun observeMcpService() {
        ioScope.launch(Dispatchers.IO) {
            val service = requireService<McpService>()
            val initialConfig = XRepo.mcpService.get()
            if (initialConfig.enabled) {
                service.start()
            }
            var lastConfig = initialConfig
            XRepo.mcpService.configFlow.collect { config ->
                if (config != lastConfig) {
                    lastConfig = config
                    if (config.enabled) {
                        service.restart()
                    } else {
                        service.stop()
                    }
                }
            }
        }
    }

    private fun observeResidentNotification(application: Application) = launchFeatureFlagObserver(
        enabledFlow = XRepo.residentNotificationEnabledSetting,
        permission = Permission.NOTIFICATION,
        onPermissionMissing = { XRepo.setResidentNotificationEnabled(false) },
    ) { enabled ->
        if (enabled) ResidentNotificationManager.start(application)
        else ResidentNotificationManager.stop(application)
    }

    private fun observeFloatingBall(application: Application) = launchFeatureFlagObserver(
        enabledFlow = XRepo.floatingBallEnabledSetting,
        permission = Permission.OVERLAY,
        onPermissionMissing = { XRepo.setFloatingBallEnabled(false) },
    ) { enabled ->
        if (enabled) FloatingBallOverlayManager.show(application)
        else FloatingBallOverlayManager.dismiss()
    }

    private fun launchFeatureFlagObserver(
        enabledFlow: Flow<Boolean>,
        permission: Permission,
        onPermissionMissing: suspend () -> Unit,
        onChange: (Boolean) -> Unit,
    ) {
        ioScope.launch(Dispatchers.IO) {
            enabledFlow.collect { enabled ->
                if (enabled && requireService<PermissionManager>().status(permission) != PermissionState.GRANTED) {
                    onPermissionMissing()
                } else {
                    onChange(enabled)
                }
            }
        }
    }
}
