package com.suvo.aiko.libterm.runtime

interface TerminalOutputDecoder {
    fun createSessionDecoder(): SessionTerminalOutputDecoder
}
