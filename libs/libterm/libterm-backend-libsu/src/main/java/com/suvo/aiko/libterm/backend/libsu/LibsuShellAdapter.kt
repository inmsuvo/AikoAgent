package com.suvo.aiko.libterm.backend.libsu

import com.suvo.aiko.libterm.SendResult
import com.suvo.aiko.libterm.TerminalBytes
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity
import com.suvo.aiko.libterm.TerminalOpenOptions
import kotlinx.coroutines.flow.Flow

internal interface LibsuShellAdapterFactory {
    suspend fun open(
        identity: TerminalIdentity,
        openOptions: TerminalOpenOptions,
    ): LibsuShellSession
}

internal class LibsuInvalidOpenOptionsException(
    val failure: TerminalFailure.InvalidOpenOptions,
) : IllegalStateException(failure.message)

internal interface LibsuShellSession {
    val output: Flow<LibsuOutputEvent>

    suspend fun write(input: TerminalBytes): SendResult

    suspend fun close()

    suspend fun awaitExit(): TerminalFailure?
}

internal sealed interface LibsuOutputEvent {
    data class Stdout(val bytes: TerminalBytes) : LibsuOutputEvent

    data class Stderr(val bytes: TerminalBytes) : LibsuOutputEvent
}
