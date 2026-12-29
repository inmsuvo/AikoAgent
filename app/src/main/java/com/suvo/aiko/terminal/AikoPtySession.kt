package com.suvo.aiko.terminal

import android.content.Context
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

data class AikoPtyState(
    val running: Boolean = false,
    val pid: Int = -1,
    val exitCode: Int? = null,
    val output: String = "",
    val error: String? = null,
    val cwd: String = ""
)

/**
 * Persistent interactive PTY terminal session backed by libaiko_pty.so.
 */
object AikoPtySession {
    private const val MAX_BUFFER_CHARS = 32_000
    private val ANSI_REGEX = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]|\u001B\][^\u0007\u001B]*(\u0007|\u001B\\)""")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AikoPtyState())
    val state: StateFlow<AikoPtyState> = _state.asStateFlow()

    @Volatile private var masterPfd: ParcelFileDescriptor? = null
    @Volatile private var writer: FileOutputStream? = null
    @Volatile private var currentPid: Int = -1
    private var readerJob: Job? = null
    private var waiterJob: Job? = null

    private val bufferLock = Any()
    private val outputBuffer = StringBuilder()

    @Synchronized
    fun start(context: Context, rows: Int = 30, cols: Int = 80) {
        if (_state.value.running && currentPid > 0 && NativePty.isProcessAlive(currentPid)) {
            return
        }
        stop()

        val homeDir = File(context.filesDir, "home").apply { mkdirs() }
        val tmpDir = File(context.cacheDir, "tmp").apply { mkdirs() }

        if (!NativePty.isLoaded) {
            _state.value = AikoPtyState(
                running = false,
                error = "Native PTY library not loaded: ${NativePty.loadError ?: "unknown"}",
                cwd = homeDir.absolutePath
            )
            return
        }

        val shellPath = when {
            File("/system/bin/sh").exists() -> "/system/bin/sh"
            File("/bin/sh").exists() -> "/bin/sh"
            else -> "/system/bin/sh"
        }

        val args = arrayOf(shellPath, "-i")
        val env = arrayOf(
            "HOME=${homeDir.absolutePath}",
            "TMPDIR=${tmpDir.absolutePath}",
            "TERM=xterm-256color",
            "COLORTERM=truecolor",
            "LANG=en_US.UTF-8",
            "PS1=aiko:\\w\\$ ",
            "PATH=${System.getenv("PATH") ?: "/system/bin:/system/xbin:/sbin"}"
        )

        val pidOut = IntArray(1) { -1 }
        val masterFd = NativePty.createSubprocess(
            cmd = shellPath,
            cwd = homeDir.absolutePath,
            args = args,
            envVars = env,
            rows = rows,
            cols = cols,
            pidOut = pidOut
        )

        if (masterFd < 0 || pidOut[0] <= 0) {
            _state.value = AikoPtyState(
                running = false,
                error = "Failed to spawn PTY subprocess (fd=$masterFd, pid=${pidOut[0]})",
                cwd = homeDir.absolutePath
            )
            return
        }

        currentPid = pidOut[0]
        val pfd = ParcelFileDescriptor.adoptFd(masterFd)
        masterPfd = pfd
        writer = FileOutputStream(pfd.fileDescriptor)

        synchronized(bufferLock) {
            outputBuffer.clear()
            outputBuffer.append("Aiko Native PTY ready (pid=").append(currentPid).append(")\n")
        }
        _state.value = AikoPtyState(
            running = true,
            pid = currentPid,
            exitCode = null,
            output = outputBuffer.toString(),
            error = null,
            cwd = homeDir.absolutePath
        )

        readerJob = scope.launch {
            val buf = ByteArray(4096)
            try {
                val input = FileInputStream(pfd.fileDescriptor)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    val chunk = String(buf, 0, read, StandardCharsets.UTF_8)
                    appendOutput(chunk)
                }
            } catch (_: Throwable) {
                // Stream closed when session stops or exits.
            }
        }

        val spawnedPid = currentPid
        waiterJob = scope.launch {
            val code = NativePty.waitFor(spawnedPid)
            if (currentPid == spawnedPid) {
                appendOutput("\n[PTY exited with code $code]\n")
                _state.value = _state.value.copy(running = false, exitCode = code)
            }
        }
    }

    fun writeLine(command: String) {
        writeRaw((command + "\n").toByteArray(StandardCharsets.UTF_8))
    }

    fun writeRaw(bytes: ByteArray) {
        val out = writer ?: return
        scope.launch {
            try {
                out.write(bytes)
                out.flush()
            } catch (t: Throwable) {
                appendOutput("\n[write error: ${t.message}]\n")
            }
        }
    }

    fun sendCtrlC() {
        writeRaw(byteArrayOf(0x03))
        val pid = currentPid
        if (pid > 0) {
            NativePty.sendSignal(pid, 2) // SIGINT
        }
    }

    fun sendCtrlD() {
        writeRaw(byteArrayOf(0x04))
    }

    fun sendTab() {
        writeRaw(byteArrayOf(0x09))
    }

    fun resize(rows: Int, cols: Int) {
        val pfd = masterPfd ?: return
        try {
            NativePty.setPtyWindowSize(pfd.fd, rows, cols)
        } catch (_: Throwable) {
        }
    }

    fun clear() {
        synchronized(bufferLock) {
            outputBuffer.clear()
        }
        _state.value = _state.value.copy(output = "")
    }

    @Synchronized
    fun stop() {
        val pid = currentPid
        currentPid = -1
        readerJob?.cancel()
        waiterJob?.cancel()
        readerJob = null
        waiterJob = null
        if (pid > 0) {
            NativePty.sendSignal(pid, 15) // SIGTERM
        }
        try {
            writer?.close()
        } catch (_: Throwable) {
        }
        writer = null
        try {
            masterPfd?.close()
        } catch (_: Throwable) {
        }
        masterPfd = null
        _state.value = _state.value.copy(running = false)
    }

    private fun appendOutput(raw: String) {
        val cleaned = ANSI_REGEX.replace(raw, "").replace("\r\n", "\n").replace("\r", "")
        val snapshot = synchronized(bufferLock) {
            outputBuffer.append(cleaned)
            if (outputBuffer.length > MAX_BUFFER_CHARS) {
                outputBuffer.delete(0, outputBuffer.length - MAX_BUFFER_CHARS)
            }
            outputBuffer.toString()
        }
        _state.value = _state.value.copy(output = snapshot)
    }
}
