package com.suvo.aiko.linux

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList

data class BridgeStatus(
    val binaryExists: Boolean,
    val binaryPath: String,
    val running: Boolean,
    val port: Int,
    val healthJson: String,
    val recentLogs: List<String>,
)

object AikoBridgeController {
    private const val DEFAULT_PORT = 47891
    private val logs = CopyOnWriteArrayList<String>()

    @Volatile private var process: Process? = null
    @Volatile private var sessionToken: String = ""
    @Volatile private var activePort: Int = DEFAULT_PORT

    fun binaryFile(ctx: Context): File =
        File(ctx.applicationContext.applicationInfo.nativeLibraryDir, "libaiko_bridge.so")

    fun isRunning(): Boolean = process?.isAlive == true

    private fun appendLog(line: String) {
        logs.add(line)
        while (logs.size > 120) {
            logs.removeAt(0)
        }
    }

    private fun newToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun start(ctx: Context, port: Int = DEFAULT_PORT): Result<BridgeStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val bin = binaryFile(ctx)
            if (!bin.exists()) {
                throw IllegalStateException("Bridge binary not packaged: ${bin.absolutePath}")
            }
            if (isRunning()) {
                return@runCatching status(ctx)
            }

            val workspaceDir = File(ctx.applicationContext.filesDir, "workspace").apply { mkdirs() }
            val tok = newToken()
            sessionToken = tok
            activePort = port

            val pb = ProcessBuilder(
                bin.absolutePath,
                "-addr", "127.0.0.1:$port",
                "-root", workspaceDir.absolutePath,
            )
            pb.environment()["AIKO_BRIDGE_TOKEN"] = tok
            pb.redirectErrorStream(true)

            val proc = pb.start()
            process = proc
            appendLog("Started libaiko_bridge.so on 127.0.0.1:$port")

            Thread({
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                        while (true) {
                            val line = br.readLine() ?: break
                            appendLog(line)
                        }
                    }
                }
            }, "aiko-bridge-log").apply { isDaemon = true }.start()

            // Brief wait for loopback socket to bind
            Thread.sleep(250)
            status(ctx)
        }
    }

    suspend fun stop(ctx: Context): BridgeStatus = withContext(Dispatchers.IO) {
        val proc = process
        process = null
        if (proc != null) {
            runCatching { proc.destroy() }
            appendLog("Stopped libaiko_bridge.so")
        }
        status(ctx)
    }

    suspend fun status(ctx: Context): BridgeStatus = withContext(Dispatchers.IO) {
        val bin = binaryFile(ctx)
        val alive = isRunning()
        val health = if (alive) probeHealth(activePort) else ""
        BridgeStatus(
            binaryExists = bin.exists(),
            binaryPath = bin.absolutePath,
            running = alive,
            port = activePort,
            healthJson = health,
            recentLogs = logs.toList(),
        )
    }

    suspend fun execViaBridge(command: String, cwd: String = ""): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isRunning()) throw IllegalStateException("Go bridge is not running")
            val payload = JSONObject()
                .put("command", command)
                .put("cwd", cwd)
                .put("timeout_sec", 30)
                .toString()

            val conn = (URL("http://127.0.0.1:$activePort/exec").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (sessionToken.isNotEmpty()) {
                    setRequestProperty("Authorization", "Bearer $sessionToken")
                }
            }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.readText().orEmpty()
            conn.disconnect()
            JSONObject(body.ifBlank { """{"ok":false,"error":"empty response"}""" })
        }
    }

    private fun probeHealth(port: Int): String = runCatching {
        val conn = (URL("http://127.0.0.1:$port/health").openConnection() as HttpURLConnection).apply {
            connectTimeout = 1500
            readTimeout = 1500
        }
        val text = conn.inputStream.bufferedReader().readText()
        conn.disconnect()
        text.trim()
    }.getOrDefault("")
}
