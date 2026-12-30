package com.suvo.aiko.system

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.ActivityResultLauncher
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

enum class AikoRuntimeDialogResult {
    GRANTED,
    DENIED,
    NOT_SHOWN
}

class AikoAppLifecycleService(
    private val application: Application
) {
    companion object {
        const val EXTRA_TARGET_CONVERSATION_ID = "aiko_target_conversation_id"
    }

    @Volatile
    private var foreground: Activity? = null

    @Volatile
    private var launcher: ActivityResultLauncher<String>? = null

    @Volatile
    private var homeChatActive: Boolean = false

    private val lock = Any()
    private var resumeGen = 0L
    private val resumeWaiters = mutableListOf<CancellableContinuation<Unit>>()
    private var permissionWaiter: CancellableContinuation<AikoRuntimeDialogResult>? = null

    private val _conversationSwitchRequests = Channel<String>(Channel.CONFLATED)
    val conversationSwitchRequests: Flow<String> = _conversationSwitchRequests.receiveAsFlow()

    fun installPermissionLauncher(launcher: ActivityResultLauncher<String>) {
        this.launcher = launcher
    }

    fun attach() {
        application.registerActivityLifecycleCallbacks(callbacks)
    }

    fun detach() {
        application.unregisterActivityLifecycleCallbacks(callbacks)
        clearForeground(CancellationException("application service detached"))
    }

    fun onRuntimePermissionResult(granted: Boolean) {
        val w = synchronized(lock) { permissionWaiter.also { permissionWaiter = null } }
        val result = if (granted) AikoRuntimeDialogResult.GRANTED else AikoRuntimeDialogResult.DENIED
        if (w?.isActive == true) w.resume(result)
    }

    suspend fun awaitNextResume(timeoutMs: Long): Boolean {
        val gen = currentGeneration()
        return withTimeoutOrNull(timeoutMs) { awaitResumeAfter(gen) } != null
    }

    fun getApplication(): Application = application

    fun isHomeChatActive(): Boolean = homeChatActive

    fun setHomeChatActive(active: Boolean) {
        homeChatActive = active
    }

    fun launchMainActivity(targetConversationId: String? = null) {
        val intent = application.packageManager.getLaunchIntentForPackage(application.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!targetConversationId.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_CONVERSATION_ID, targetConversationId)
            }
        } ?: return
        application.startActivity(intent)
    }

    fun handleNavigationIntent(targetConversationId: String?) {
        if (!targetConversationId.isNullOrBlank()) {
            val isFore = getActivity() != null
            if (homeChatActive || !isFore) {
                _conversationSwitchRequests.trySend(targetConversationId)
            }
        }
    }

    fun getActivity(): Activity? {
        val a = foreground
        return if (a != null && !a.isFinishing && !a.isDestroyed) a else null
    }

    suspend fun awaitForeground(timeoutMs: Long): Activity? {
        getActivity()?.let { return it }
        val gen = currentGeneration()
        withTimeoutOrNull(timeoutMs) { awaitResumeAfter(gen) } ?: return getActivity()
        return getActivity()
    }

    suspend fun requestRuntimePermission(permission: String): AikoRuntimeDialogResult {
        val activeLauncher = launcher ?: return AikoRuntimeDialogResult.NOT_SHOWN
        return suspendCancellableCoroutine { cont ->
            synchronized(lock) { permissionWaiter = cont }
            cont.invokeOnCancellation {
                synchronized(lock) { if (permissionWaiter === cont) permissionWaiter = null }
            }
            runCatching { activeLauncher.launch(permission) }
                .onFailure {
                    synchronized(lock) { if (permissionWaiter === cont) permissionWaiter = null }
                    if (cont.isActive) cont.resume(AikoRuntimeDialogResult.NOT_SHOWN)
                }
        }
    }

    private fun currentGeneration(): Long = synchronized(lock) { resumeGen }

    private suspend fun awaitResumeAfter(gen: Long) {
        if (synchronized(lock) { resumeGen != gen }) return
        suspendCancellableCoroutine { cont ->
            val registered = synchronized(lock) {
                if (resumeGen != gen) {
                    false
                } else {
                    resumeWaiters += cont
                    true
                }
            }
            if (!registered) {
                if (cont.isActive) cont.resume(Unit)
                return@suspendCancellableCoroutine
            }
            cont.invokeOnCancellation {
                synchronized(lock) { resumeWaiters -= cont }
            }
        }
    }

    private fun onActivityResumed(activity: Activity) {
        foreground = activity
        val waiters = synchronized(lock) {
            resumeGen++
            resumeWaiters.toList().also { resumeWaiters.clear() }
        }
        waiters.forEach { if (it.isActive) it.resume(Unit) }
    }

    private fun onActivityPaused(activity: Activity) {
        if (foreground === activity) foreground = null
    }

    private fun clearForeground(cause: CancellationException) {
        foreground = null
        val resume: List<CancellableContinuation<Unit>>
        val waiter: CancellableContinuation<AikoRuntimeDialogResult>?
        synchronized(lock) {
            resume = resumeWaiters.toList().also { resumeWaiters.clear() }
            waiter = permissionWaiter.also { permissionWaiter = null }
        }
        resume.forEach { it.cancel(cause) }
        waiter?.cancel(cause)
    }

    private val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) =
            this@AikoAppLifecycleService.onActivityResumed(activity)

        override fun onActivityPaused(activity: Activity) =
            this@AikoAppLifecycleService.onActivityPaused(activity)

        override fun onActivityDestroyed(activity: Activity) {
            if (foreground === activity) {
                clearForeground(CancellationException("activity destroyed"))
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    }
}
