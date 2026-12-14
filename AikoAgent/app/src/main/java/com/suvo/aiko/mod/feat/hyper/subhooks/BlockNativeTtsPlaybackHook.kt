package com.suvo.aiko.mod.feat.hyper.subhooks

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.chat.ActiveTurnStore
import com.suvo.aiko.chat.TurnMode
import com.suvo.aiko.mod.feat.HookTarget
import com.suvo.aiko.mod.feat.SubHook
import com.suvo.aiko.mod.feat.hyper.XiaoaiConfigProvider
import de.robv.android.xposed.XC_MethodHook

class BlockNativeTtsPlaybackHook : SubHook() {

    private companion object {
        const val LOG_TAG = "suvo_aiko_BlockNativeTts"
    }

    override val hookTarget: HookTarget?
        get() = XiaoaiConfigProvider.BlockNativeTtsPlayback.hookTarget

    override fun beforeHook(param: XC_MethodHook.MethodHookParam) {
        val activeTurn = ActiveTurnStore.getCurrent()
        when (activeTurn?.mode) {
            TurnMode.InjectedLLM -> {
                param.result = true
                Logger.i(
                    LOG_TAG,
                    "native response blocked host=xiaoai source=$name kind=tts reason=tts_blocked"
                )
            }

            TurnMode.NativeTakeover, null -> {
                Logger.d(
                    LOG_TAG,
                    "native tts pass host=xiaoai source=$name reason=takeover_${activeTurn?.mode}"
                )
            }
        }
    }
}
