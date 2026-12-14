package com.suvo.aiko.libterm.testing

import com.suvo.aiko.libterm.AuthorizationResult
import com.suvo.aiko.libterm.PrivilegeAuthorizer
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity

class FakeAuthorizer : PrivilegeAuthorizer {
    private val resultsByIdentity = mutableMapOf<TerminalIdentity, AuthorizationResult>()

    val requestedIdentities = mutableListOf<TerminalIdentity>()

    override suspend fun requestAuthorization(identity: TerminalIdentity): AuthorizationResult {
        requestedIdentities += identity
        return resultsByIdentity[identity] ?: AuthorizationResult.Granted
    }

    fun setGranted(identity: TerminalIdentity) {
        resultsByIdentity[identity] = AuthorizationResult.Granted
    }

    fun setDenied(identity: TerminalIdentity, message: String? = null) {
        resultsByIdentity[identity] = AuthorizationResult.Denied(
            TerminalFailure.AuthorizationDenied(identity = identity, message = message),
        )
    }
}
