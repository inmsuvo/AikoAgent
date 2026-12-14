package com.suvo.aiko.runtime

import com.suvo.aiko.repo.XRepoRuntimeGateway
import com.suvo.aiko.settings.RuntimeBridge

fun createAppRuntimeBridge(): RuntimeBridge {
    return RuntimeBridge(
        settings = XRepoRuntimeGateway(),
        host = IpcRuntimeHostGateway(),
    )
}
