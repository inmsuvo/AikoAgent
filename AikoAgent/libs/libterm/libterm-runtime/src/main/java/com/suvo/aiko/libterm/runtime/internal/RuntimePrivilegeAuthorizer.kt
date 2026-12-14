package com.suvo.aiko.libterm.runtime.internal

import com.suvo.aiko.libterm.AuthorizationResult
import com.suvo.aiko.libterm.BackendAvailability
import com.suvo.aiko.libterm.PrivilegeAuthorizer
import com.suvo.aiko.libterm.PrivilegeProvider
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity
import com.suvo.aiko.libterm.backend.libsu.LibsuPrivilegeProvider
import com.suvo.aiko.libterm.backend.shizuku.ShizukuPrivilegeAuthorizer

internal class RuntimePrivilegeAuthorizer(
    private val libsuProvider: PrivilegeProvider = LibsuPrivilegeProvider(),
    private val shizukuAuthorizer: PrivilegeAuthorizer = ShizukuPrivilegeAuthorizer(),
) : PrivilegeAuthorizer {
    override suspend fun requestAuthorization(identity: TerminalIdentity): AuthorizationResult {
        return when (identity) {
            TerminalIdentity.User,
            TerminalIdentity.Su -> requestLibsuAuthorization(identity)

            TerminalIdentity.Shizuku -> shizukuAuthorizer.requestAuthorization(identity)

            TerminalIdentity.Ssh -> AuthorizationResult.Granted
        }
    }

    private suspend fun requestLibsuAuthorization(identity: TerminalIdentity): AuthorizationResult {
        return when (val availability = libsuProvider.getAvailability(identity)) {
            BackendAvailability.Available -> AuthorizationResult.Granted
            is BackendAvailability.Unauthorized -> availability.failure.toDeniedOrFailed(identity)
            is BackendAvailability.Unavailable -> availability.failure.toUnavailableOrFailed(
                identity
            )
        }
    }

    private fun TerminalFailure.toDeniedOrFailed(identity: TerminalIdentity): AuthorizationResult {
        return when (this) {
            is TerminalFailure.AuthorizationDenied -> AuthorizationResult.Denied(this)
            else -> AuthorizationResult.Failed(
                TerminalFailure.AuthorizationFailed(
                    identity = identity,
                    message = message,
                ),
            )
        }
    }

    private fun TerminalFailure.toUnavailableOrFailed(identity: TerminalIdentity): AuthorizationResult {
        return when (this) {
            is TerminalFailure.BackendUnavailable -> AuthorizationResult.Unavailable(this)
            else -> AuthorizationResult.Failed(
                TerminalFailure.AuthorizationFailed(
                    identity = identity,
                    message = message,
                ),
            )
        }
    }
}
