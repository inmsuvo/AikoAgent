package com.suvo.aiko.app

import android.app.Application
import android.content.ComponentName
import com.suvo.aiko.xsettings.XSettings
import com.suvo.aiko.api.AgentControl
import com.suvo.aiko.api.AgentManager
import com.suvo.aiko.api.AppPatchService
import com.suvo.aiko.api.McpService
import com.suvo.aiko.api.telemetry.Telemetry
import com.suvo.aiko.api.util.runCatchingCancellable
import com.suvo.aiko.app.conversation.RoomConversationStore_Tmp
import com.suvo.aiko.business.agent.AgentManagerImpl
import com.suvo.aiko.business.agent.ConversationStore_Tmp
import com.suvo.aiko.business.application.ApplicationService
import com.suvo.aiko.business.application.ApplicationServiceImpl
import com.suvo.aiko.business.files.FilesService
import com.suvo.aiko.business.files.FilesServiceImpl
import com.suvo.aiko.business.notification.NotificationChannelManager
import com.suvo.aiko.business.notification.NotificationChannelManagerImpl
import com.suvo.aiko.api.screen.Screens
import com.suvo.aiko.business.permission.PermissionManager
import com.suvo.aiko.business.permission.PermissionManagerImpl
import com.suvo.aiko.app.screen.AppScreens
import com.suvo.aiko.app.telemetry.TelemetryEnvSnapshot
import com.suvo.aiko.business.remote.TelemetryImpl
import com.suvo.aiko.app.env.AndroidDeviceStateProvider
import com.suvo.aiko.envcontext.DeviceStateProvider
import com.suvo.aiko.mcp.service.McpServiceImpl
import com.suvo.aiko.mod.dynamic.AppPatchServiceImpl
import com.suvo.aiko.mod.feat.AikoAccessibilityService
import com.suvo.aiko.repo.SharedHttp
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.repo.XSettingsImpl
import com.suvo.aiko.service.installService

// WHY: main-process composition root; all installService calls live here without service lookups (enforced by unit test).
object AppServices {

    fun install(application: Application) {
        installService<ConversationStore_Tmp>(RoomConversationStore_Tmp())
        val agentManager = AgentManagerImpl()
        installService<AgentManager>(agentManager)
        installService<AgentControl>(agentManager.control)

        // WHY: ApplicationService must be installed before PermissionManager, which resolves it from ServiceRegistry.
        val appService = ApplicationServiceImpl(application)
        appService.attach()
        installService<ApplicationService>(appService)

        // WHY: AccessibilityService component name must come from app module so it stays invariant across applicationId suffixes.
        val permissionManager = PermissionManagerImpl(
            ComponentName(application, AikoAccessibilityService::class.java),
        )
        installService<PermissionManager>(permissionManager)
        installService<Screens>(AppScreens)
        installService<AppPatchService>(AppPatchServiceImpl(application))
        installService<FilesService>(FilesServiceImpl())
        installService<NotificationChannelManager>(NotificationChannelManagerImpl(application))

        installService<XSettings>(XSettingsImpl)

        installService<DeviceStateProvider>(AndroidDeviceStateProvider(application))

        installService<McpService>(
            McpServiceImpl(
                customPyToolsProvider = { XRepo.customPyTools.list() },
                configProvider = { XRepo.mcpService.get() },
            ),
        )

        val telemetry = TelemetryImpl(
            context = application,
            http = { SharedHttp.client },
            baseUrl = BuildConfig.TELEMETRY_BASE_URL,
            onboardingCompletedProvider = {
                runCatchingCancellable { XRepo.onboardingCompleted() }.getOrDefault(false)
            },
            telemetryEnabledProvider = {
                runCatchingCancellable { XRepo.telemetryEnabled() }.getOrDefault(true)
            },
            envelopeCustomProvider = {
                val enabled = runCatchingCancellable { XRepo.telemetryEnabled() }.getOrDefault(true)
                if (!enabled) emptyMap() else TelemetryEnvSnapshot.collect(permissionManager)
            },
        )
        telemetry.attach()
        installService<Telemetry>(telemetry)
    }
}
