package com.suvo.aiko.libterm.runtime

import com.suvo.aiko.libterm.OutputChunk

interface SessionTerminalOutputDecoder {
    fun decode(chunk: OutputChunk): List<TerminalTextChunk>

    fun reset()
}
