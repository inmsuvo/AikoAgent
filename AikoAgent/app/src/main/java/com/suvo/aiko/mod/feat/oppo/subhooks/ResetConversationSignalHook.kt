package com.suvo.aiko.mod.feat.oppo.subhooks

import com.suvo.aiko.mod.feat.HookTarget
import com.suvo.aiko.mod.feat.SubHook
import com.suvo.aiko.mod.feat.oppo.BreenoConfigProvider
import de.robv.android.xposed.XC_MethodHook

class ResetConversationSignalHook(
    private val onSessionReset: () -> Unit
) : SubHook() {

    override val hookTarget: HookTarget?
        get() = BreenoConfigProvider.ResetConversationSignal.hookTarget

    override fun afterHook(param: XC_MethodHook.MethodHookParam) {
        onSessionReset()
    }
}
