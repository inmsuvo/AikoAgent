package com.suvo.aiko.mod.feat.hyper.subhooks

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.xposed.runtime.util.call
import com.suvo.aiko.xposed.runtime.util.getTag
import com.suvo.aiko.chat.ActiveTurnStore
import com.suvo.aiko.chat.TurnMode
import com.suvo.aiko.mod.feat.HookTarget
import com.suvo.aiko.mod.feat.SubHook
import com.suvo.aiko.mod.feat.hyper.XiaoaiConfigProvider
import de.robv.android.xposed.XC_MethodHook

class BlockNativeInstructionByWhitelistHook : SubHook() {

    private companion object {
        const val LOG_TAG = "suvo_aiko_BlockNativeInstruction"
    }

    override val hookTarget: HookTarget?
        get() = XiaoaiConfigProvider.BlockNativeInstructionWhitelist.hookTarget

    override fun beforeHook(param: XC_MethodHook.MethodHookParam) {
        val instruction = param.args.firstOrNull() ?: return
        if (instruction.getTag<Boolean>(injectedFlagKey()) == true) {
            Logger.d(
                LOG_TAG,
                "native instruction pass host=xiaoai source=$name reason=self_injected"
            )
            return
        }

        val activeTurn = ActiveTurnStore.getCurrent()
        when (activeTurn?.mode) {
            TurnMode.InjectedLLM -> Unit
            TurnMode.NativeTakeover, null -> {
                Logger.d(
                    LOG_TAG,
                    "native instruction pass host=xiaoai source=$name reason=takeover_${activeTurn?.mode}"
                )
                return
            }
        }

        val config = XiaoaiConfigProvider.BlockNativeInstructionWhitelist
        val fullName = instruction.call<String>(config.instructionFullNameGetter)
        val allowedFullNames = config.allowedInstructionFullNames
        if (fullName != null && fullName in allowedFullNames) {
            Logger.d(
                LOG_TAG,
                "native instruction pass host=xiaoai source=$name reason=whitelisted fullName=$fullName"
            )
            return
        }

        param.result = null
        Logger.i(
            LOG_TAG,
            "native response blocked host=xiaoai source=$name kind=instruction reason=instruction_blocked"
        )
    }
}
