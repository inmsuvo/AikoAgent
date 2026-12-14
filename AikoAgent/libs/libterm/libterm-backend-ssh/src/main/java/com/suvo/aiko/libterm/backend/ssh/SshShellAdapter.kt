package com.suvo.aiko.libterm.backend.ssh

import com.suvo.aiko.libterm.TerminalBytes
import kotlinx.coroutines.flow.Flow

internal interface SshShellAdapter {
    val output: Flow<TerminalBytes>

    suspend fun write(input: TerminalBytes)

    suspend fun close()

    suspend fun awaitExit(): Throwable?
}
