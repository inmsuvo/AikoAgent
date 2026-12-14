package com.suvo.aiko.app.screen

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.shizuku.display.VirtualDisplayController
import com.suvo.aiko.shizuku.display.VirtualDisplayPrepareResult
import com.suvo.aiko.api.screen.CloseResult
import com.suvo.aiko.api.screen.OpenKind
import com.suvo.aiko.api.screen.OpenResult
import com.suvo.aiko.api.screen.PhoneScreenId
import com.suvo.aiko.api.screen.Screen
import com.suvo.aiko.api.screen.ScreenAction
import com.suvo.aiko.api.screen.ScreenId
import com.suvo.aiko.api.screen.ScreenInfo
import com.suvo.aiko.api.screen.Screens
import com.suvo.aiko.api.screen.ShowResult
import com.suvo.aiko.api.screen.ShowTarget
import com.suvo.aiko.api.screen.VirtualDisplayContext
import com.suvo.aiko.api.screen.VirtualDisplayOrientation
import com.suvo.aiko.api.telemetry.Metrics
import com.suvo.aiko.api.util.runCatchingCancellable
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.business.permission.Permission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

internal data class ForegroundVirtualDisplayState(
    val screenId: ScreenId,
    val stage: StateFlow<VirtualDisplayStage>,
    val isOverlayShowing: Boolean,
)

object AppScreens : Screens {
    private const val TAG = "suvo_aiko_AppScreens"

    private val access = PhoneScreenAccess()
    private val phone = PhoneDisplayScreen(access = access)
    private val gate = Mutex()
    private val cardScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val virtualScreens = ConcurrentHashMap<ScreenId, VirtualDisplayScreen>()
    private val conversationScreens = ConcurrentHashMap<String, ScreenId>()
    @Volatile
    private var foregroundConversationId: String? = null
    private val overlayVisibleConversations = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var activeOverlayScreenId: ScreenId? = null

    private val _foregroundState = MutableStateFlow<ForegroundVirtualDisplayState?>(null)
    internal val foregroundState: StateFlow<ForegroundVirtualDisplayState?> = _foregroundState.asStateFlow()

    private val vdController: VirtualDisplayController by lazy {
        VirtualDisplayController.create(applicationContext())
    }

    private fun bindingKey(conversationId: String?): String? {
        return conversationId?.takeIf { it.isNotBlank() }
    }

    private fun refreshForegroundState() {
        val key = bindingKey(foregroundConversationId)
        val screenId = key?.let { conversationScreens[it] }
        val screen = screenId?.let { virtualScreens[it] }
        _foregroundState.value = screen?.let {
            ForegroundVirtualDisplayState(
                screenId = it.id,
                stage = it.stage,
                isOverlayShowing = activeOverlayScreenId == it.id && VirtualDisplayCard.isShowing,
            )
        }
    }

    override fun list(callerConversationId: String?): List<ScreenInfo> {
        val extra = if (callerConversationId != null) {
            val targetScreenId = conversationScreens[callerConversationId]
            targetScreenId?.let { virtualScreens[it]?.info() }
        } else {
            null
        }
        return if (extra != null) {
            listOf(phone.info(), extra)
        } else if (callerConversationId == null) {
            listOf(phone.info()) + virtualScreens.values.map { it.info() }
        } else {
            listOf(phone.info())
        }
    }

    override fun get(id: ScreenId, callerConversationId: String?): Screen? {
        if (id == PhoneScreenId) return phone
        val screen = virtualScreens[id] ?: return null
        if (callerConversationId != null && screen.ownerConversationId != null && screen.ownerConversationId != callerConversationId) {
            return null
        }
        return screen
    }

    override suspend fun open(
        kind: OpenKind,
        ownerConversationId: String?,
        orientation: VirtualDisplayOrientation,
    ): OpenResult {
        if (kind != OpenKind.VirtualDisplay) return OpenResult.Unsupported(kind)
        val key = bindingKey(ownerConversationId) ?: return OpenResult.Rejected("NO_CONVERSATION")
        gate.withLock {
            val existingId = conversationScreens[key]
            val existing = existingId?.let { virtualScreens[it] }
            if (existing != null) {
                if (key == bindingKey(foregroundConversationId)) {
                    refreshForegroundState()
                }
                return OpenResult.Opened(existing.info())
            }
        }
        // WHY: permission approval and accessibility binding can suspend; keep outside gate mutex so conversation switches are not blocked.
        access.prepare(PhoneScreenAccess.Need.VirtualDisplay)?.let { denied ->
            return OpenResult.Rejected(denied.code)
        }
        return gate.withLock { openVirtualLocked(key, orientation) }
    }

    override suspend fun close(id: ScreenId, callerConversationId: String?): CloseResult {
        if (id == PhoneScreenId) return CloseResult.Rejected("PHONE_NOT_CLOSABLE")
        return gate.withLock {
            val screen = virtualScreens[id] ?: return@withLock CloseResult.Rejected("UNKNOWN_SCREEN")
            if (callerConversationId != null && screen.ownerConversationId != null && screen.ownerConversationId != callerConversationId) {
                return@withLock CloseResult.Rejected("PERMISSION_DENIED")
            }
            dismiss(screen)
            CloseResult.Closed
        }
    }

    override suspend fun closeForConversation(conversationId: String): CloseResult {
        val key = bindingKey(conversationId) ?: return CloseResult.Rejected("UNKNOWN_SCREEN")
        return gate.withLock {
            val screenId = conversationScreens[key] ?: return@withLock CloseResult.Rejected("UNKNOWN_SCREEN")
            val screen = virtualScreens[screenId] ?: return@withLock CloseResult.Rejected("UNKNOWN_SCREEN")
            dismiss(screen)
            CloseResult.Closed
        }
    }

    override fun launchApp(id: ScreenId, packageName: String) {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return
        val screen = virtualScreens[id] ?: return
        cardScope.launch {
            runCatchingCancellable {
                when (val result = screen.show(ShowTarget.PackageName(normalized))) {
                    is ShowResult.Shown -> Unit
                    is ShowResult.Failed -> {
                        Logger.w(TAG, "launchApp failed screenId=${id.value} pkg=$normalized code=${result.code}")
                        val toastRes = if (result.code == "IN_USE_ON_MAIN") {
                            R.string.ui_virtual_display_app_in_use_on_main
                        } else {
                            R.string.ui_virtual_display_app_launch_failed
                        }
                        AikoToast.show(toastRes)
                    }
                    is ShowResult.Unsupported,
                    is ShowResult.Ambiguous -> {
                        Logger.w(TAG, "launchApp rejected screenId=${id.value} pkg=$normalized result=$result")
                        AikoToast.show(R.string.ui_virtual_display_app_launch_failed)
                    }
                }
            }.onFailure { error ->
                Logger.w(TAG, "launchApp failed screenId=${id.value} pkg=$normalized: ${error.message}")
                AikoToast.show(R.string.ui_virtual_display_app_launch_failed)
            }
        }
    }

    override fun hasVirtualScreen(conversationId: String?): Boolean {
        val key = bindingKey(conversationId) ?: return false
        val screenId = conversationScreens[key] ?: return false
        return virtualScreens.containsKey(screenId)
    }

    override fun virtualDisplayContext(conversationId: String?): VirtualDisplayContext? {
        val key = bindingKey(conversationId) ?: return null
        val screenId = conversationScreens[key] ?: return null
        return virtualScreens[screenId]?.currentContext()
    }

    override fun isOverlayShowing(conversationId: String?): Boolean {
        val key = bindingKey(conversationId) ?: return false
        val screenId = conversationScreens[key] ?: return false
        return activeOverlayScreenId == screenId && VirtualDisplayCard.isShowing
    }

    override fun reopenOverlay(conversationId: String?): Boolean {
        val key = bindingKey(conversationId) ?: return false
        val screenId = conversationScreens[key] ?: return false
        if (!virtualScreens.containsKey(screenId)) return false
        cardScope.launch {
            if (!permissionGranted(Permission.OVERLAY)) return@launch
            gate.withLock {
                if (bindingKey(foregroundConversationId) != key) return@withLock
                if (conversationScreens[key] != screenId) return@withLock
                val currentScreen = virtualScreens[screenId] ?: return@withLock
                overlayVisibleConversations.add(key)
                bindOverlay(currentScreen)
                // WHY: AppPicker has no preview frames, so expand the overlay immediately on reopen.
                if (currentScreen.stage.value is VirtualDisplayStage.AppPicker) {
                    VirtualDisplayCard.expandIfShowing()
                }
                refreshForegroundState()
            }
        }
        return true
    }

    override fun expandOverlay(conversationId: String?): Boolean {
        val key = bindingKey(conversationId) ?: return false
        val screenId = conversationScreens[key] ?: return false
        if (activeOverlayScreenId != screenId || !VirtualDisplayCard.isShowing) return false
        cardScope.launch {
            gate.withLock {
                if (activeOverlayScreenId == screenId && VirtualDisplayCard.isShowing) {
                    VirtualDisplayCard.expandIfShowing()
                }
            }
        }
        return true
    }

    override fun bindForegroundConversation(conversationId: String?) {
        cardScope.launch {
            gate.withLock {
                foregroundConversationId = conversationId
                val key = bindingKey(conversationId)
                val targetScreenId = key?.let { conversationScreens[it] }
                val targetScreen = targetScreenId?.let { virtualScreens[it] }

                val shouldShowOverlay = key != null && targetScreen != null && overlayVisibleConversations.contains(key)
                virtualScreens.values.forEach { s ->
                    s.setPaused(!(shouldShowOverlay && s.id == targetScreenId))
                }

                if (shouldShowOverlay) {
                    bindOverlay(targetScreen)
                } else {
                    activeOverlayScreenId = null
                    VirtualDisplayCard.hide()
                }
                refreshForegroundState()
            }
        }
    }

    override suspend fun transferVirtualScreen(
        fromConversationId: String,
        toConversationId: String,
    ) {
        val fromKey = bindingKey(fromConversationId) ?: return
        val toKey = bindingKey(toConversationId) ?: return
        if (fromKey == toKey) return
        gate.withLock {
            val screenId = conversationScreens[fromKey] ?: return@withLock
            if (conversationScreens.containsKey(toKey)) return@withLock
            val screen = virtualScreens[screenId] ?: return@withLock
            conversationScreens.remove(fromKey, screenId)
            conversationScreens[toKey] = screenId
            screen.ownerConversationId = toKey
            if (overlayVisibleConversations.remove(fromKey)) {
                overlayVisibleConversations.add(toKey)
            }
            if (toKey == bindingKey(foregroundConversationId)) {
                refreshForegroundState()
            }
        }
    }

    override fun onConversationDestroyed(conversationId: String) {
        val targetScreenId = conversationScreens[conversationId] ?: return
        val screen = virtualScreens[targetScreenId] ?: return
        cardScope.launch {
            gate.withLock {
                dismiss(screen)
            }
        }
    }

    fun restoreCard() {
        val key = bindingKey(foregroundConversationId) ?: return
        val targetScreenId = conversationScreens[key] ?: return
        val screen = virtualScreens[targetScreenId] ?: return
        if (VirtualDisplayCard.isShowing) return
        cardScope.launch {
            gate.withLock {
                if (!VirtualDisplayCard.isShowing && overlayVisibleConversations.contains(key)) {
                    bindOverlay(screen)
                    refreshForegroundState()
                }
            }
        }
    }

    private suspend fun bindOverlay(screen: VirtualDisplayScreen) {
        activeOverlayScreenId = screen.id
        screen.setPaused(false)
        val binding = OverlayBinding(
            screenId = screen.id.value,
            frames = screen.preview(),
            stage = screen.stage,
            vdWidth = screen.width,
            vdHeight = screen.height,
            onClose = {
                bindingKey(screen.ownerConversationId)?.let { overlayVisibleConversations.remove(it) }
                screen.setPaused(true)
                cardScope.launch {
                    gate.withLock {
                        if (activeOverlayScreenId == screen.id) {
                            activeOverlayScreenId = null
                            VirtualDisplayCard.hide()
                        }
                        refreshForegroundState()
                    }
                }
            },
            onNavKey = { keyCode ->
                cardScope.launch {
                    runCatchingCancellable {
                        screen.act(ScreenAction.Key(keyCode))
                    }.onFailure { error ->
                        Logger.e(TAG, "onNavKey failed keyCode=$keyCode", error)
                    }
                }
            },
            onEnterAppPicker = {
                screen.enterAppPicker()
            },
            onReturnFromAppPicker = {
                screen.returnFromAppPicker()
            },
            onQualityChanged = { highQuality ->
                screen.setHighQuality(highQuality)
            },
            onTouch = { event ->
                screen.injectTouch(event)
            },
            onLaunchApp = { packageName ->
                cardScope.launch {
                    runCatchingCancellable {
                        screen.show(ShowTarget.PackageName(packageName))
                    }.onFailure { error ->
                        Logger.e(TAG, "onLaunchApp failed packageName=$packageName", error)
                    }
                }
            },
        )
        VirtualDisplayCard.bind(binding)
    }

    private suspend fun openVirtualLocked(
        key: String,
        orientation: VirtualDisplayOrientation,
    ): OpenResult {
        val existingId = conversationScreens[key]
        val existing = existingId?.let { virtualScreens[it] }
        if (existing != null) {
            if (key == bindingKey(foregroundConversationId)) {
                refreshForegroundState()
            }
            return OpenResult.Opened(existing.info())
        }
        when (vdController.prepare()) {
            VirtualDisplayPrepareResult.Ready -> Unit
            VirtualDisplayPrepareResult.Unavailable -> return OpenResult.Rejected("SHIZUKU_UNAVAILABLE")
            VirtualDisplayPrepareResult.Denied -> return OpenResult.Rejected("SHIZUKU_PERMISSION_DENIED")
            VirtualDisplayPrepareResult.BindFailed -> return OpenResult.Rejected("SHIZUKU_BIND_FAILED")
        }
        return runCatchingCancellable {
            val (width, height, dpi) = virtualDisplaySize(applicationContext(), orientation)
            val frames = VirtualDisplayFrames.open(vdController, width, height, dpi)
            if (frames == null) {
                if (virtualScreens.isEmpty()) vdController.close()
                return@runCatchingCancellable OpenResult.Rejected("DISPLAY_FAILED")
            }
            val screen = VirtualDisplayScreen(
                frames = frames,
                controller = vdController,
                access = access,
                ownerConversationId = key,
            )
            virtualScreens[screen.id] = screen
            conversationScreens[key] = screen.id
            // WHY: new virtual displays start paused (0 FPS) until explicitly opened by the user.
            screen.setPaused(true)
            refreshForegroundState()
            Metrics.screenOpen("virtual_display")

            OpenResult.Opened(screen.info())
        }.getOrElse { error ->
            Logger.e(TAG, "openVirtual failed unexpectedly", error)
            if (virtualScreens.isEmpty()) {
                runCatchingCancellable { vdController.close() }
            }
            OpenResult.Rejected("UNKNOWN_ERROR")
        }
    }

    private suspend fun dismiss(screen: VirtualDisplayScreen) {
        if (virtualScreens.remove(screen.id) == null) return
        bindingKey(screen.ownerConversationId)?.let { key ->
            conversationScreens.remove(key, screen.id)
            overlayVisibleConversations.remove(key)
        }
        if (activeOverlayScreenId == screen.id) {
            activeOverlayScreenId = null
            runCatchingCancellable { VirtualDisplayCard.hide() }
        }
        runCatchingCancellable { vdController.release(screen.port.displayId) }
        runCatchingCancellable { screen.closeLocal() }
        if (virtualScreens.isEmpty()) {
            runCatchingCancellable { vdController.close() }
        }
        refreshForegroundState()
    }
}
