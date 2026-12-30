package com.suvo.aiko.ssh

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SocketFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.io.OutputStream as JavaOutputStream

interface AikoSshShellAdapter {
    val output: Flow<ByteArray>
    suspend fun write(bytes: ByteArray)
    suspend fun close()
    suspend fun awaitExit(): Throwable?
}

class AikoSshShellAdapterFactory(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun open(options: AikoSshOpenOptions): AikoSshShellAdapter = withContext(ioDispatcher) {
        val jsch = JSch()
        val session = prepareSession(jsch, options)
        var channel: ChannelShell? = null
        try {
            session.connect(options.connectTimeoutMillis)
            channel = session.openChannel("shell") as ChannelShell
            channel.setPty(true)
            val shellOutput = channel.inputStream
            val shellInput = channel.outputStream
            channel.connect(options.connectTimeoutMillis)

            RealJschShellAdapter(
                session = session,
                channel = channel,
                input = shellInput,
                outputStream = shellOutput,
                ioDispatcher = ioDispatcher
            )
        } catch (error: Throwable) {
            runCatching { channel?.disconnect() }
            runCatching { session.disconnect() }
            throw error
        }
    }

    suspend fun execCommand(
        options: AikoSshOpenOptions,
        command: String,
        timeoutMs: Long = 30_000L
    ): AikoSshExecResult = withContext(ioDispatcher) {
        val jsch = JSch()
        val session = prepareSession(jsch, options)
        var channel: ChannelExec? = null
        try {
            session.connect(options.connectTimeoutMillis)
            channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            val stdoutStream = channel.inputStream
            val stderrStream = channel.errStream
            channel.connect(options.connectTimeoutMillis)

            val stdoutBuf = ByteArrayOutputStream()
            val stderrBuf = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            val deadline = System.currentTimeMillis() + timeoutMs

            while (true) {
                while (stdoutStream.available() > 0) {
                    val n = stdoutStream.read(buf)
                    if (n <= 0) break
                    stdoutBuf.write(buf, 0, n)
                }
                while (stderrStream.available() > 0) {
                    val n = stderrStream.read(buf)
                    if (n <= 0) break
                    stderrBuf.write(buf, 0, n)
                }
                if (channel.isClosed) {
                    if (stdoutStream.available() <= 0 && stderrStream.available() <= 0) break
                }
                if (System.currentTimeMillis() > deadline) {
                    error("SSH command timed out after ${timeoutMs}ms")
                }
                delay(40L)
            }

            AikoSshExecResult(
                exitCode = channel.exitStatus,
                stdout = stdoutBuf.toString(Charsets.UTF_8.name()),
                stderr = stderrBuf.toString(Charsets.UTF_8.name())
            )
        } finally {
            runCatching { channel?.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    private fun prepareSession(jsch: JSch, options: AikoSshOpenOptions): Session {
        val host = options.host.trim()
        val user = options.username.trim()
        if (host.isEmpty() || user.isEmpty() || options.port !in 1..65535) {
            throw AikoSshInvalidOptionsException(
                AikoSshFailure.InvalidOptions("Valid SSH host, username, and port (1..65535) are required")
            )
        }
        val session = jsch.getSession(user, host, options.port)
        configureHostKeyPolicy(jsch, session, options.hostKeyPolicy)
        configureAuth(jsch, session, options.auth)
        configureKeepAlive(session, options)
        return session
    }

    private fun configureHostKeyPolicy(
        jsch: JSch,
        session: Session,
        hostKeyPolicy: AikoSshHostKeyPolicy
    ) {
        when (hostKeyPolicy) {
            AikoSshHostKeyPolicy.AcceptAny -> {
                session.setConfig("StrictHostKeyChecking", "no")
            }

            is AikoSshHostKeyPolicy.KnownHostsFile -> {
                val path = hostKeyPolicy.path.trim()
                if (path.isEmpty()) {
                    throw AikoSshInvalidOptionsException(
                        AikoSshFailure.InvalidOptions("SSH known hosts path is required")
                    )
                }
                jsch.setKnownHosts(path)
                session.setConfig("StrictHostKeyChecking", if (hostKeyPolicy.strict) "yes" else "ask")
            }
        }
    }

    private fun configureAuth(
        jsch: JSch,
        session: Session,
        auth: AikoSshAuth
    ) {
        when (auth) {
            is AikoSshAuth.Password -> {
                session.setPassword(auth.value)
                session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
            }

            is AikoSshAuth.PrivateKey -> {
                val path = auth.privateKeyPath.trim()
                if (path.isEmpty()) {
                    throw AikoSshInvalidOptionsException(
                        AikoSshFailure.InvalidOptions("Private key path is required")
                    )
                }
                if (auth.passphrase != null) {
                    jsch.addIdentity(path, auth.passphrase)
                } else {
                    jsch.addIdentity(path)
                }
                session.setConfig("PreferredAuthentications", "publickey")
            }
        }
    }

    private fun configureKeepAlive(session: Session, options: AikoSshOpenOptions) {
        session.setSocketFactory(KeepAliveSocketFactory(options.connectTimeoutMillis))
        session.setServerAliveInterval(options.serverAliveIntervalMillis)
        session.setServerAliveCountMax(options.serverAliveCountMax)
    }
}

private class KeepAliveSocketFactory(
    private val connectTimeoutMillis: Int
) : SocketFactory {
    override fun createSocket(host: String, port: Int): Socket {
        val socket = Socket()
        try {
            socket.keepAlive = true
            socket.connect(InetSocketAddress(host, port), connectTimeoutMillis)
            return socket
        } catch (error: Throwable) {
            runCatching { socket.close() }
            throw error
        }
    }

    override fun getInputStream(socket: Socket): InputStream = socket.getInputStream()
    override fun getOutputStream(socket: Socket): JavaOutputStream = socket.getOutputStream()
}

private class RealJschShellAdapter(
    private val session: Session,
    private val channel: ChannelShell,
    private val input: JavaOutputStream,
    private val outputStream: InputStream,
    private val ioDispatcher: CoroutineDispatcher
) : AikoSshShellAdapter {
    private val closed = AtomicBoolean(false)
    private val exitSignal = CompletableDeferred<Throwable?>()

    override val output: Flow<ByteArray> = flow {
        val buffer = ByteArray(4096)
        try {
            while (!closed.get()) {
                val read = withContext(ioDispatcher) { outputStream.read(buffer) }
                if (read < 0) break
                if (read > 0) emit(buffer.copyOf(read))
            }
            completeExit(null)
        } catch (error: Throwable) {
            if (!closed.get()) completeExit(error)
            throw error
        }
    }

    override suspend fun write(bytes: ByteArray) {
        if (closed.get()) throw IllegalStateException("SSH shell adapter is closed")
        withContext(ioDispatcher) {
            input.write(bytes)
            input.flush()
        }
    }

    override suspend fun close() {
        if (!closed.compareAndSet(false, true)) return
        withContext(ioDispatcher) {
            runCatching { input.close() }
            runCatching { outputStream.close() }
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
        completeExit(null)
    }

    override suspend fun awaitExit(): Throwable? {
        while (!closed.get() && !channel.isClosed) {
            delay(50L)
        }
        if (channel.isClosed) completeExit(null)
        return exitSignal.await()
    }

    private fun completeExit(error: Throwable?) {
        if (exitSignal.complete(error)) closed.set(true)
    }
}
