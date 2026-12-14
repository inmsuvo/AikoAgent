package com.suvo.aiko.libterm

interface PrivilegeAuthorizer {
    suspend fun requestAuthorization(identity: TerminalIdentity): AuthorizationResult
}
