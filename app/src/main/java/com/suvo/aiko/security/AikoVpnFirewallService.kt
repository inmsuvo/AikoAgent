package com.suvo.aiko.security

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VpnFirewallState(
    val active: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val statusMessage: String = "Firewall inactive"
)

/**
 * Local Android VpnService firewall (F14) that blackholes traffic for selected blocked packages
 * without requiring root.
 */
class AikoVpnFirewallService : VpnService() {

    companion object {
        const val ACTION_START = "com.suvo.aiko.VPN_FIREWALL_START"
        const val ACTION_STOP = "com.suvo.aiko.VPN_FIREWALL_STOP"
        const val EXTRA_BLOCKED_PACKAGES = "blocked_packages"

        private val _state = MutableStateFlow(VpnFirewallState())
        val state: StateFlow<VpnFirewallState> = _state.asStateFlow()

        fun prepareIntent(context: Context): Intent? = VpnService.prepare(context)

        fun startFirewall(context: Context, blockedPackages: Set<String>) {
            val intent = Intent(context, AikoVpnFirewallService::class.java).apply {
                action = ACTION_START
                putStringArrayListExtra(EXTRA_BLOCKED_PACKAGES, ArrayList(blockedPackages))
            }
            context.startService(intent)
        }

        fun stopFirewall(context: Context) {
            val intent = Intent(context, AikoVpnFirewallService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                tearDown()
                stopSelf()
            }
            ACTION_START -> {
                val blocked = intent.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES)?.toSet().orEmpty()
                startTunnel(blocked)
            }
        }
        return START_STICKY
    }

    private fun startTunnel(blockedPackages: Set<String>) {
        tearDown()
        try {
            val builder = Builder()
                .setSession("Aiko Local Firewall")
                .addAddress("10.250.0.1", 32)
                .addRoute("0.0.0.0", 0)
                .setMtu(1500)

            var applied = 0
            for (pkg in blockedPackages) {
                if (pkg != packageName) {
                    runCatching {
                        builder.addAllowedApplication(pkg)
                        applied++
                    }
                }
            }
            if (applied == 0) {
                // Keep Aiko itself bypassing the local sinkhole when no specific app is blocked yet.
                runCatching { builder.addDisallowedApplication(packageName) }
            }

            tunInterface = builder.establish()
            if (tunInterface != null) {
                _state.value = VpnFirewallState(
                    active = true,
                    blockedPackages = blockedPackages,
                    statusMessage = if (applied > 0) "Active · blocking $applied app(s)" else "Active · monitor mode"
                )
            } else {
                _state.value = VpnFirewallState(
                    active = false,
                    blockedPackages = blockedPackages,
                    statusMessage = "VPN permission required"
                )
            }
        } catch (t: Throwable) {
            _state.value = VpnFirewallState(
                active = false,
                blockedPackages = blockedPackages,
                statusMessage = "Firewall error: ${t.message}"
            )
        }
    }

    private fun tearDown() {
        runCatching { tunInterface?.close() }
        tunInterface = null
        _state.value = _state.value.copy(active = false, statusMessage = "Firewall stopped")
    }

    override fun onDestroy() {
        tearDown()
        super.onDestroy()
    }
}
