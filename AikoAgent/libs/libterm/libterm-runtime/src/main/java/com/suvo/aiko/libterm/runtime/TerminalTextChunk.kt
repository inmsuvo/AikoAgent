package com.suvo.aiko.libterm.runtime

import com.suvo.aiko.libterm.OutputStream

data class TerminalTextChunk(
    val stream: OutputStream,
    val text: String,
    val timestampMillis: Long,
)
