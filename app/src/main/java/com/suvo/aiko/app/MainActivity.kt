package com.suvo.aiko.app

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.uikit.infra.GlobalTouchDispatcher
import com.suvo.aiko.api.telemetry.Metrics
import com.suvo.aiko.app.crash.CrashRecorder
import com.suvo.aiko.app.ui.AikoApp
import com.suvo.aiko.app.ui.model.AppLaunchDecision
import com.suvo.aiko.app.ui.model.ThemeController
import com.suvo.aiko.business.application.ApplicationService
import com.suvo.aiko.repo.XRepo
import com.suvo.aiko.service.findService
import com.suvo.aiko.service.requireService
import kotlinx.coroutines.runBlocking

class MainActivity : AppCompatActivity() {
    private fun applyLanguageTag(tag: String) {
        AppCompatDelegate.setApplicationLocales(
            if (tag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            },
        )
    }

    // WHY: ActivityResultLauncher must be registered before STARTED, then handed to ApplicationService.
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        requireService<ApplicationService>().onRuntimePermissionResult(granted)
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Metrics.markColdStart("launcher")
        enableEdgeToEdge()

        requireService<ApplicationService>()
            .installPermissionLauncher(permissionLauncher)
        val startupAssistantUi = resolveStartupAssistantUi()
        val launchDecision = runBlocking {
            // WHY: load theme preference synchronously before first frame to avoid a dark-mode flash.
            ThemeController.load()
            // WHY: hydrate settings flows synchronously on cold start so first frame has true values.
            runCatching { XRepo.hydrateSettings() }
                .onFailure { Logger.w("suvo_aiko_Main", "hydrate failed ${it.message}") }
            val languageTag = runCatching { XRepo.languageTag() }.getOrDefault("")
            AppLaunchDecision.resolve(
                startupAssistantUi = startupAssistantUi,
                languageTag = languageTag,
            )
        }
        applyLanguageTag(launchDecision.languageTag)
        // WHY: consume startup crash before setContent (after locale is applied) so early-crash reports still surface in the right language.
        CrashRecorder.consumeStartupCrash(this)

        handleIncomingIntent(intent)

        setContent {
            AikoApp(
                startupAssistantUi = startupAssistantUi,
                launchDecision = launchDecision,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val targetConversationId =
            intent?.getStringExtra(ApplicationService.EXTRA_TARGET_CONVERSATION_ID)
        findService<ApplicationService>()?.handleNavigationIntent(targetConversationId)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        GlobalTouchDispatcher.dispatch(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
    }
}
