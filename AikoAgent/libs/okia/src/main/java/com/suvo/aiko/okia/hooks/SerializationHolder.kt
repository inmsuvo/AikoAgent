package com.suvo.aiko.okia.hooks

import com.suvo.aiko.okia.message.Message
import com.suvo.aiko.okia.protocol.RequestSnapshot

class SerializationHolder(
    initialSnapshot: RequestSnapshot,
    initialHistory: List<Message>
) {

    var snapshot: RequestSnapshot = initialSnapshot
        private set

    var history: List<Message> = initialHistory
        private set

    var lastWriter: String? = null
        private set

    fun write(
        snapshot: RequestSnapshot,
        history: List<Message>,
        signature: String
    ) {
        this.snapshot = snapshot
        this.history = history
        lastWriter = signature
    }
}
