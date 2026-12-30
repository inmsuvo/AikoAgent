package com.suvo.aiko.ssh

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal object AikoSshFailureMapper {

    fun mapStartFailure(
        options: AikoSshOpenOptions,
        error: Throwable
    ): AikoSshFailure {
        if (error is AikoSshInvalidOptionsException) {
            return error.failure
        }
        val message = error.message
        return when {
            error.isAuthenticationFailure() -> AikoSshFailure.AuthFailed(
                message = message,
                username = options.username,
                cause = error
            )

            error.isHostKeyFailure() -> AikoSshFailure.HostKeyFailed(
                message = message,
                host = options.host,
                cause = error
            )

            error.isConnectionFailure() -> AikoSshFailure.ConnectionFailed(
                message = message,
                host = options.host,
                port = options.port,
                cause = error
            )

            else -> AikoSshFailure.ChannelFailed(
                message = message,
                cause = error
            )
        }
    }

    fun mapRuntimeFailure(error: Throwable): AikoSshFailure.RuntimeTerminated {
        return AikoSshFailure.RuntimeTerminated(
            message = error.message,
            cause = error
        )
    }

    private fun Throwable.isAuthenticationFailure(): Boolean {
        val text = message.orEmpty()
        return text.contains("Auth fail", ignoreCase = true) ||
            text.contains("authentication", ignoreCase = true)
    }

    private fun Throwable.isHostKeyFailure(): Boolean {
        val text = message.orEmpty()
        return text.contains("reject HostKey", ignoreCase = true) ||
            text.contains("HostKey has been changed", ignoreCase = true) ||
            text.contains("UnknownHostKey", ignoreCase = true)
    }

    private fun Throwable.isConnectionFailure(): Boolean {
        return this is SocketTimeoutException ||
            this is ConnectException ||
            this is UnknownHostException ||
            this is NoRouteToHostException ||
            hasCause<SocketTimeoutException>() ||
            hasCause<ConnectException>() ||
            hasCause<UnknownHostException>() ||
            hasCause<NoRouteToHostException>() ||
            message.orEmpty().contains("timeout", ignoreCase = true) ||
            message.orEmpty().contains("Connection refused", ignoreCase = true) ||
            message.orEmpty().contains("UnknownHost", ignoreCase = true)
    }

    private inline fun <reified T : Throwable> Throwable.hasCause(): Boolean {
        var current: Throwable? = cause
        while (current != null) {
            if (current is T) return true
            current = current.cause
        }
        return false
    }
}

internal class AikoSshInvalidOptionsException(
    val failure: AikoSshFailure.InvalidOptions
) : IllegalArgumentException(failure.message)
