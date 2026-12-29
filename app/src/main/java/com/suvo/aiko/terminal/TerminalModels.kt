package com.suvo.aiko.terminal

enum class TerminalStreamKind {
    STDOUT,
    STDERR,
    COMBINED,
}

data class TerminalOutputChunk(
    val stream: TerminalStreamKind,
    val bytes: ByteArray,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TerminalOutputChunk) return false
        return stream == other.stream && bytes.contentEquals(other.bytes) && timestampMs == other.timestampMs
    }

    override fun hashCode(): Int {
        var result = stream.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + timestampMs.hashCode()
        return result
    }
}

enum class CommandTerminationReason {
    COMPLETED,
    TIMED_OUT,
    SESSION_TERMINATED,
}

data class TerminalBufferConfig(
    val maxChunkCount: Int = 256,
    val maxByteCount: Int = 65_536,
) {
    init {
        require(maxChunkCount > 0) { "maxChunkCount must be greater than 0" }
        require(maxByteCount > 0) { "maxByteCount must be greater than 0" }
    }
}
