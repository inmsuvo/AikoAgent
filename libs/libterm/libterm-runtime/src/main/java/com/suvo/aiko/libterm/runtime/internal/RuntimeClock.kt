package com.suvo.aiko.libterm.runtime.internal

import com.suvo.aiko.libterm.Clock

internal object RuntimeClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
