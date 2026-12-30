package com.suvo.aiko.ssh

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AikoSshTerminalBackend(
    private val options: AikoSshOpenOptions,
    private val scope: CoroutineScope,
    private val adapterFactory: AikoSshShellAdapterFactory = AikoSshShellAdapterFactory()
) {
    private val lifecycleMutex = Mutex()
    private val outputChunks = MutableSharedFlow<ByteArray>(
        replay = OUTPUT_BUFFER_CAPACITY,
        extraBufferCapacity = OUTPUT_BUFFER_CAPACITY
    )

    private var adapter: AikoSshShellAdapter? = null
    private var outputCollectionJob: Job? = null
    private var startResult: AikoSshStartResult? = null
    private var closed: Boolean = false

    val output: Flow<ByteArray> = outputChunks.asSharedFlow()

    suspend fun start(): AikoSshStartResult {
        return lifecycleMutex.withLock {
            startResult?.let { return@withLock it }
            if (closed) {
                return@withLock rememberStartResult(
                    AikoSshStartResult.Failed(
                        AikoSshFailure.ChannelFailed("SSH backend is closed")
                    )
                )
            }
            try {
                val opened = adapterFactory.open(options)
                adapter = opened
                outputCollectionJob = scope.launch {
                    runCatching {
                        opened.output.collect { bytes ->
                            outputChunks.emit(bytes)
                        }
                    }
                }
                rememberStartResult(AikoSshStartResult.Started)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                rememberStartResult(
                    AikoSshStartResult.Failed(
                        AikoSshFailureMapper.mapStartFailure(options, error)
                    )
                )
            }
        }
    }

    suspend fun send(text: String): AikoSshSendResult = send(text.toByteArray(Charsets.UTF_8))

    suspend fun send(bytes: ByteArray): AikoSshSendResult {
        val currentAdapter = lifecycleMutex.withLock {
            if (closed) return@withLock null
            adapter
        }
        return try {
            currentAdapter?.write(bytes) ?: return AikoSshSendResult.Failed(
                AikoSshFailure.AlreadyClosed("SSH backend has not been started")
            )
            AikoSshSendResult.Sent
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            AikoSshSendResult.Failed(AikoSshFailureMapper.mapRuntimeFailure(error))
        }
    }

    suspend fun close() {
        val currentAdapter = lifecycleMutex.withLock {
            if (closed) return
            closed = true
            adapter
        }
        currentAdapter?.close()
        outputCollectionJob?.cancel()
    }

    suspend fun awaitExit(): AikoSshFailure? {
        val target = lifecycleMutex.withLock {
            val failed = (startResult as? AikoSshStartResult.Failed)?.failure
            if (failed != null) return@withLock AwaitTarget.Failure(failed)
            adapter?.let { return@withLock AwaitTarget.Adapter(it) }
            AwaitTarget.Failure(AikoSshFailure.ChannelFailed("SSH backend has not been started"))
        }
        return when (target) {
            is AwaitTarget.Failure -> target.failure
            is AwaitTarget.Adapter -> try {
                target.adapter.awaitExit()?.let(AikoSshFailureMapper::mapRuntimeFailure)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                AikoSshFailureMapper.mapRuntimeFailure(error)
            }
        }
    }

    private fun rememberStartResult(result: AikoSshStartResult): AikoSshStartResult {
        startResult = result
        return result
    }

    private sealed interface AwaitTarget {
        data class Adapter(val adapter: AikoSshShellAdapter) : AwaitTarget
        data class Failure(val failure: AikoSshFailure) : AwaitTarget
    }

    private companion object {
        private const val OUTPUT_BUFFER_CAPACITY = 64
    }
}
