package com.suvo.aiko.libterm.runtime.internal

import com.suvo.aiko.libterm.BackendAvailability
import com.suvo.aiko.libterm.PrivilegeProvider
import com.suvo.aiko.libterm.TerminalIdentity
import com.suvo.aiko.libterm.backend.libsu.LibsuPrivilegeProvider
import com.suvo.aiko.libterm.backend.shizuku.ShizukuPrivilegeProvider

internal class RuntimePrivilegeProvider(
    private val libsuProvider: PrivilegeProvider = LibsuPrivilegeProvider(),
    private val shizukuProvider: PrivilegeProvider = ShizukuPrivilegeProvider(),
) : PrivilegeProvider {
    override suspend fun getAvailability(identity: TerminalIdentity): BackendAvailability {
        return when (identity) {
            TerminalIdentity.User,
            TerminalIdentity.Su -> libsuProvider.getAvailability(identity)

            TerminalIdentity.Shizuku -> shizukuProvider.getAvailability(identity)

            TerminalIdentity.Ssh -> BackendAvailability.Available
        }
    }
}
