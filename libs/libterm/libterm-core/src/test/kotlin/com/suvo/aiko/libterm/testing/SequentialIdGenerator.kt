package com.suvo.aiko.libterm.testing

import com.suvo.aiko.libterm.IdGenerator

class SequentialIdGenerator(
    private val prefix: String = "session-",
    start: Long = 1L,
) : IdGenerator {
    private var nextValue: Long = start

    init {
        require(start >= 0L) { "start must be >= 0" }
    }

    override fun nextId(): String = "$prefix${nextValue++}"
}
