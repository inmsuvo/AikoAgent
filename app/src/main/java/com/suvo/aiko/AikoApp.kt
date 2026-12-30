package com.suvo.aiko

import android.app.Application
import com.suvo.aiko.agent.AikoEngine
import com.suvo.aiko.crash.AikoCrashHandler
import com.suvo.aiko.data.AikoPrefs

class AikoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AikoCrashHandler.install(this)
        if (AikoCrashHandler.isCrashProcess(this)) return
        AikoPrefs.init(this)
        AppGraph.init(this)
        AikoEngine.init(this)
    }
}
