package com.suvo.aiko.engine

class AikoBridgeEventCursor {
    var since = -1L
        private set

    fun attached(bufferStart: Long, next: Long): Boolean {
        val missed = since >= 0 && since !in bufferStart..next
        if (since < 0 || since > next) {
            since = next
        } else if (since < bufferStart) {
            since = bufferStart
        }
        return missed
    }

    fun accept(sequence: Long): Boolean {
        if (sequence < since) return false
        since = sequence + 1
        return true
    }
}
