package com.suvo.aiko.linux

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

data class X11SessionStatus(
    val display: String,
    val runtimeDir: String,
    val tmpDir: String,
    val socketDetected: Boolean,
    val tcp6000Listening: Boolean,
    val processRunning: Boolean,
    val launcherScript: String,
)

object AikoX11Manager {
    const val DEFAULT_DISPLAY = ":0"

    @Volatile private var x11Process: Process? = null

    fun runtimeDir(ctx: Context): File =
        File(ctx.applicationContext.filesDir, "x11_runtime").apply { mkdirs() }

    fun tmpDir(ctx: Context): File =
        File(ctx.applicationContext.filesDir, "x11_tmp").apply { mkdirs() }

    fun buildEnv(ctx: Context, display: String = DEFAULT_DISPLAY): Map<String, String> = mapOf(
        "DISPLAY" to display,
        "XDG_RUNTIME_DIR" to runtimeDir(ctx).absolutePath,
        "TMPDIR" to tmpDir(ctx).absolutePath,
    )

    fun ensureLauncherScript(ctx: Context): File {
        val dir = File(ctx.applicationContext.filesDir, "linux_scripts").apply { mkdirs() }
        val script = File(dir, "start_x11.sh")
        val rDir = runtimeDir(ctx).absolutePath
        val tDir = tmpDir(ctx).absolutePath
        script.writeText(
            """
            #!/system/bin/sh
            export DISPLAY="${DEFAULT_DISPLAY}"
            export XDG_RUNTIME_DIR="$rDir"
            export TMPDIR="$tDir"
            mkdir -p "$tDir/.X11-unix"
            if command -v Xvfb >/dev/null 2>&1; then
                exec Xvfb ${DEFAULT_DISPLAY} -screen 0 1280x720x24
            fi
            echo "X11 environment prepared (DISPLAY=${DEFAULT_DISPLAY}, TMPDIR=$tDir)"
            """.trimIndent() + "\n"
        )
        script.setExecutable(true, true)
        return script
    }

    suspend fun inspect(ctx: Context): X11SessionStatus = withContext(Dispatchers.IO) {
        val rDir = runtimeDir(ctx)
        val tDir = tmpDir(ctx)
        val socketFile = File(tDir, ".X11-unix/X0")
        val script = ensureLauncherScript(ctx)
        X11SessionStatus(
            display = DEFAULT_DISPLAY,
            runtimeDir = rDir.absolutePath,
            tmpDir = tDir.absolutePath,
            socketDetected = socketFile.exists(),
            tcp6000Listening = isPortOpen(6000),
            processRunning = x11Process?.isAlive == true,
            launcherScript = script.absolutePath,
        )
    }

    suspend fun startSession(ctx: Context): Result<X11SessionStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val script = ensureLauncherScript(ctx)
            File(tmpDir(ctx), ".X11-unix").mkdirs()
            if (x11Process?.isAlive != true) {
                val pb = ProcessBuilder("/system/bin/sh", script.absolutePath)
                pb.environment().putAll(buildEnv(ctx))
                pb.redirectErrorStream(true)
                x11Process = pb.start()
                Thread.sleep(150)
            }
            inspect(ctx)
        }
    }

    suspend fun stopSession(ctx: Context): X11SessionStatus = withContext(Dispatchers.IO) {
        val p = x11Process
        x11Process = null
        if (p != null) runCatching { p.destroy() }
        inspect(ctx)
    }

    private fun isPortOpen(port: Int): Boolean = runCatching {
        Socket().use { s ->
            s.connect(InetSocketAddress("127.0.0.1", port), 300)
            true
        }
    }.getOrDefault(false)
}
