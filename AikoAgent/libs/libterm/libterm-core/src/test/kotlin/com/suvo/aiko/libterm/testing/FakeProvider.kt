package com.suvo.aiko.libterm.testing

import com.suvo.aiko.libterm.BackendAvailability
import com.suvo.aiko.libterm.PrivilegeProvider
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity

class FakeProvider : PrivilegeProvider {
    private val availabilityByIdentity = mutableMapOf<TerminalIdentity, BackendAvailability>()

    override suspend fun getAvailability(identity: TerminalIdentity): BackendAvailability {
        return availabilityByIdentity[identity] ?: BackendAvailability.Available
    }

    fun setAvailable(identity: TerminalIdentity) {
        availabilityByIdentity[identity] = BackendAvailability.Available
    }

    fun setUnavailable(identity: TerminalIdentity, message: String? = null) {
        availabilityByIdentity[identity] = BackendAvailability.Unavailable(
            TerminalFailure.BackendUnavailable(identity = identity, message = message),
        )
    }

    fun setUnauthorized(identity: TerminalIdentity, message: String? = null) {
        availabilityByIdentity[identity] = BackendAvailability.Unauthorized(
            TerminalFailure.AuthorizationDenied(identity = identity, message = message),
        )
    }
}
