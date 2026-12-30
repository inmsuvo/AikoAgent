package com.suvo.aiko.ssh

sealed interface AikoSshAuth {
    data class Password(val value: String) : AikoSshAuth
    data class PrivateKey(val privateKeyPath: String, val passphrase: String? = null) : AikoSshAuth
}

sealed interface AikoSshHostKeyPolicy {
    data object AcceptAny : AikoSshHostKeyPolicy
    data class KnownHostsFile(val path: String, val strict: Boolean = true) : AikoSshHostKeyPolicy
}

data class AikoSshOpenOptions(
    val host: String,
    val port: Int = 22,
    val username: String,
    val auth: AikoSshAuth,
    val hostKeyPolicy: AikoSshHostKeyPolicy = AikoSshHostKeyPolicy.AcceptAny,
    val connectTimeoutMillis: Int = 15_000,
    val serverAliveIntervalMillis: Int = 15_000,
    val serverAliveCountMax: Int = 4
)

sealed interface AikoSshFailure {
    val message: String?

    data class InvalidOptions(override val message: String) : AikoSshFailure
    data class AuthFailed(override val message: String?, val username: String, val cause: Throwable? = null) : AikoSshFailure
    data class HostKeyFailed(override val message: String?, val host: String, val cause: Throwable? = null) : AikoSshFailure
    data class ConnectionFailed(override val message: String?, val host: String, val port: Int, val cause: Throwable? = null) : AikoSshFailure
    data class ChannelFailed(override val message: String?, val cause: Throwable? = null) : AikoSshFailure
    data class AlreadyClosed(override val message: String) : AikoSshFailure
    data class RuntimeTerminated(override val message: String?, val cause: Throwable? = null) : AikoSshFailure
}

sealed interface AikoSshStartResult {
    data object Started : AikoSshStartResult
    data class Failed(val failure: AikoSshFailure) : AikoSshStartResult
}

sealed interface AikoSshSendResult {
    data object Sent : AikoSshSendResult
    data class Failed(val failure: AikoSshFailure) : AikoSshSendResult
}

data class AikoSshExecResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
)
