package com.suvo.aiko.libterm

interface PrivilegeProvider {
    suspend fun getAvailability(identity: TerminalIdentity): BackendAvailability
}
