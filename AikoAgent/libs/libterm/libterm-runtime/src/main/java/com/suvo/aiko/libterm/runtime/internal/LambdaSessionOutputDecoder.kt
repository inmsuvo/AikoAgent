package com.suvo.aiko.libterm.runtime.internal

import com.suvo.aiko.libterm.OutputChunk
import com.suvo.aiko.libterm.runtime.SessionTerminalOutputDecoder
import com.suvo.aiko.libterm.runtime.TerminalTextChunk

internal class LambdaSessionOutputDecoder(
    private val decodeText: (OutputChunk) -> String,
) : SessionTerminalOutputDecoder {
    override fun decode(chunk: OutputChunk): List<TerminalTextChunk> {
        return listOf(
            TerminalTextChunk(
                stream = chunk.stream,
                text = decodeText(chunk),
                timestampMillis = chunk.timestampMillis,
            ),
        )
    }

    override fun reset() = Unit
}
