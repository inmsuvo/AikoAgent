package com.suvo.aiko.xposed.runtime.runtime

import de.robv.android.xposed.callbacks.XC_LoadPackage

interface Hook {
    val name: String

    fun onHook(
        lpparam: XC_LoadPackage.LoadPackageParam
    ) = Unit
}
