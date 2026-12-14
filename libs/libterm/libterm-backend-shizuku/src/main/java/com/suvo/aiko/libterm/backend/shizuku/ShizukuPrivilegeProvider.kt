package com.suvo.aiko.libterm.backend.shizuku

import com.suvo.aiko.libterm.BackendAvailability
import com.suvo.aiko.libterm.PrivilegeProvider
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity
import com.suvo.aiko.libterm.backend.shizuku.internal.RealShizukuAccessChecker
import com.suvo.aiko.libterm.backend.shizuku.internal.ShizukuAccessChecker
import com.suvo.aiko.libterm.backend.shizuku.internal.ShizukuAccessState

class ShizukuPrivilegeProvider internal constructor(
    private val accessChecker: ShizukuAccessChecker,
) : PrivilegeProvider {
    public constructor() : this(RealShizukuAccessChecker())

    override suspend fun getAvailability(identity: TerminalIdentity): BackendAvailability {
        return when (identity) {
            TerminalIdentity.Shizuku -> getShizukuAvailability()
            TerminalIdentity.User,
            TerminalIdentity.Su,
            TerminalIdentity.Ssh -> BackendAvailability.Unavailable(
                TerminalFailure.BackendUnavailable(
                    identity = identity,
                    message = "Shizuku backend only supports SHIZUKU",
                ),
            )
        }
    }

    private suspend fun getShizukuAvailability(): BackendAvailability {
        return when (accessChecker.checkAccess()) {
            ShizukuAccessState.NotInstalledOrNotRunning -> BackendAvailability.Unavailable(
                TerminalFailure.BackendUnavailable(
                    identity = TerminalIdentity.Shizuku,
                    message = "Shizuku is not installed or not running",
                ),
            )

            ShizukuAccessState.Unauthorized -> BackendAvailability.Unauthorized(
                TerminalFailure.AuthorizationDenied(
                    identity = TerminalIdentity.Shizuku,
                    message = "Shizuku authorization was denied",
                ),
            )

            ShizukuAccessState.Authorized -> BackendAvailability.Available
        }
    }
}
