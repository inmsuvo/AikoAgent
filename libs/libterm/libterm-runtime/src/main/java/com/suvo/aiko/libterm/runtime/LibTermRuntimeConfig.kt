package com.suvo.aiko.libterm.runtime

import com.suvo.aiko.libterm.AuthorizationMode
import com.suvo.aiko.libterm.OutputChunk

class LibTermRuntimeConfig {
    var defaultAuthorizationMode: AuthorizationMode = AuthorizationMode.REQUEST_IF_NEEDED
    var defaultCwd: String? = null
    var outputDecoder: TerminalOutputDecoder = AnsiStrippingTerminalOutputDecoder()
    var outputDecode: ((OutputChunk) -> String)? = null
}
