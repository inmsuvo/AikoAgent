package com.suvo.aiko.okia.loop

interface RequestLogger {

    fun started(segment: Int, attempt: Int) {}

    fun completed(
        segment: Int,
        attempt: Int,
        elapsedMs: Long,
        stopReason: String?,
        failed: Boolean
    ) {
    }
}
