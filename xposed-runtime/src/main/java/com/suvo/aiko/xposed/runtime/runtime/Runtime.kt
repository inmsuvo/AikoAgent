package com.suvo.aiko.xposed.runtime.runtime

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.xposed.runtime.util.hookCatching
import de.robv.android.xposed.callbacks.XC_LoadPackage

class Runtime(
    private val hooks: List<Hook>
) {
    companion object {
        private const val LOG_TAG = "suvo_aiko_Runtime"
    }

    fun attach(params: XC_LoadPackage.LoadPackageParam) {
        Logger.i(
            LOG_TAG,
            "attach package=${params.packageName} hooks=${hooks.size}"
        )

        hooks.forEach { hook ->
            val startedAtMs = System.currentTimeMillis()
            val ok = hookCatching("Runtime#attach:${hook.name}") { hook.onHook(params) }
            Logger.i(
                LOG_TAG,
                "sync hook ${hook.name} ok=${ok != null} " +
                        "elapsedMs=${System.currentTimeMillis() - startedAtMs}"
            )
        }
    }
}
