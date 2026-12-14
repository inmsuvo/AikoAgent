package com.suvo.aiko.libterm.testing

import com.suvo.aiko.libterm.BackendStartResult
import com.suvo.aiko.libterm.Clock
import com.suvo.aiko.libterm.OutputChunk
import com.suvo.aiko.libterm.OutputStream
import com.suvo.aiko.libterm.SendResult
import com.suvo.aiko.libterm.TerminalBackend
import com.suvo.aiko.libterm.TerminalBytes
import com.suvo.aiko.libterm.TerminalFailure
import com.suvo.aiko.libterm.TerminalIdentity
import com.suvo.aiko.libterm.TerminalOpenOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

class FakeBackend(
    override val identity: TerminalIdentity,
    private val clock: Clock = FakeClock(),
) : TerminalBackend {
    private val outputEvents = Channel<OutputChunk>(capacity = Channel.UNLIMITED)
    private val recordedWrites = mutableListOf<TerminalBytes>()
    private val exitResult = CompletableDeferred<TerminalFailure?>()

    private var startFailure: TerminalFailure? = null

    override val output: Flow<OutputChunk> = outputEvents.receiveAsFlow()

    val writes: List<TerminalBytes>
        get() = recordedWrites

    var closeCallCount: Int = 0
        private set

    var isClosed: Boolean = false
        private set

    var startCallCount: Int = 0
        private set

    override suspend fun start(openOptions: TerminalOpenOptions): BackendStartResult {
        startCallCount += 1
        val failure = startFailure
        return if (failure == null) {
            BackendStartResult.Started
        } else {
            BackendStartResult.Failed(failure)
        }
    }

    override suspend fun send(input: TerminalBytes): SendResult {
        check(!isClosed) { "FakeBackend is closed" }
        recordedWrites += input
        return SendResult.Sent
    }

    override suspend fun close() {
        closeCallCount += 1
        isClosed = true
    }

    override suspend fun awaitExit(): TerminalFailure? = exitResult.await()

    private fun emitOutput(chunk: OutputChunk): Boolean = outputEvents.trySend(chunk).isSuccess

    fun emitStdout(bytes: TerminalBytes): Boolean {
        return emitOutput(
            OutputChunk(
                stream = OutputStream.STDOUT,
                bytes = bytes,
                timestampMillis = clock.nowMillis(),
            ),
        )
    }

    fun emitStderr(bytes: TerminalBytes): Boolean {
        return emitOutput(
            OutputChunk(
                stream = OutputStream.STDERR,
                bytes = bytes,
                timestampMillis = clock.nowMillis(),
            ),
        )
    }

    fun emitStdout(bytes: ByteArray): Boolean = emitStdout(TerminalBytes.of(bytes))

    fun emitStderr(bytes: ByteArray): Boolean = emitStderr(TerminalBytes.of(bytes))

    fun failOnStart(failure: TerminalFailure) {
        startFailure = failure
    }

    fun finishNormally() {
        completeExit(null)
    }

    fun terminateWithFailure(failure: TerminalFailure) {
        completeExit(failure)
    }

    private fun completeExit(result: TerminalFailure?) {
        if (!exitResult.isCompleted) {
            exitResult.complete(result)
        }
    }
}
