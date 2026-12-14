package com.suvo.aiko.libterm.runtime.internal

import com.suvo.aiko.libterm.IdGenerator
import java.util.UUID

internal class RuntimeIdGenerator : IdGenerator {
    override fun nextId(): String = UUID.randomUUID().toString()
}
