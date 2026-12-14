package com.suvo.aiko.libterm.runtime

import com.suvo.aiko.libterm.AuthorizationMode
import com.suvo.aiko.libterm.SshOpenOptions
import com.suvo.aiko.libterm.TerminalIdentity

class TerminalOpenSpec {
    lateinit var identity: TerminalIdentity
    var authorizationMode: AuthorizationMode? = null
    var cwd: String? = null
    internal var sshOptions: SshOpenOptions? = null

    fun ssh(configure: SshOpenSpec.() -> Unit) {
        sshOptions = SshOpenSpec().apply(configure).toOpenOptions()
    }

    internal fun hasIdentity(): Boolean = ::identity.isInitialized
}
