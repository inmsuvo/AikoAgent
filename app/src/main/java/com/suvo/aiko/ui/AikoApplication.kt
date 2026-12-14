package com.suvo.aiko.ui

import android.app.Application
import com.suvo.aiko.core.AikoDatabase
import com.suvo.aiko.core.AikoStorage
import com.suvo.aiko.core.RoutineScheduler

class AikoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AikoDatabase.init(this)
        AikoStorage.init(this)
        RoutineScheduler.start(this)
    }
}
