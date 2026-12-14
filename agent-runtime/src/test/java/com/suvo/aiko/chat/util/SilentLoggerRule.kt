package com.suvo.aiko.chat.util

import com.suvo.aiko.logging.Backend
import com.suvo.aiko.logging.Level
import com.suvo.aiko.logging.Logger
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

// WHY: JVM unit tests lack android.util.Log, so LogcatBackend throws unless replaced with a no-op backend.
class SilentLoggerRule : TestRule {

    override fun apply(base: Statement, description: Description): Statement =
        object : Statement() {
            override fun evaluate() {
                Logger.install(object : Backend {
                    override fun emit(
                        level: Level,
                        tag: String,
                        msg: String,
                        throwable: Throwable?
                    ) {}
                })
                base.evaluate()
            }
        }
}
