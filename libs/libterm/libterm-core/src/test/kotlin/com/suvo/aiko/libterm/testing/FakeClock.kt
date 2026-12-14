package com.suvo.aiko.libterm.testing

import com.suvo.aiko.libterm.Clock

class FakeClock(initialMillis: Long = 0L) : Clock {
    private var currentMillis: Long = initialMillis

    override fun nowMillis(): Long = currentMillis

    fun advanceBy(deltaMillis: Long): Long {
        require(deltaMillis >= 0L) { "deltaMillis must be >= 0" }
        currentMillis += deltaMillis
        return currentMillis
    }
}
