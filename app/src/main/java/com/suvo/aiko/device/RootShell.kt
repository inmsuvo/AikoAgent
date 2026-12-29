package com.suvo.aiko.device

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Root shell executor backed by the device's `su` binary (Magisk, KernelSU, APatch).
 */
object RootShell {
    private const val PREFS = "aiko_root_shell"

    enum class Check { UNKNOWN, CHECKING, GRANTED, DENIED, NO_SU }

    data class State(val check: Check = Check.UNKNOWN, val message: String? = null)

    data class ExecResult(val exitCode: Int, val output: String, val timedOut: Boolean = false)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private lateinit var appContext: Context
    private val prefs get() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        if (prefs.getBoolean("root_granted", false)) {
            _state.value = State(Check.GRANTED)
        }
    }

    suspend fun check(): Check = withContext(Dispatchers.IO) {
        _state.value = State(Check.CHECKING)
        val result = try {
            val p = ProcessBuilder("su", "-c", "id -u").redirectErrorStream(true).start()
            p.outputStream.close()
            val finished = p.waitFor(30, TimeUnit.SECONDS)
            val out = p.inputStream.bufferedReader().readText().trim()
            if (!finished) {
                p.destroyForcibly()
                State(Check.DENIED, "Timed out waiting for su root prompt.")
            } else if (p.exitValue() == 0 && out.lineSequence().lastOrNull()?.trim() == "0") {
                State(Check.GRANTED)
            } else {
                State(Check.DENIED, out.ifBlank { "su exited with code ${p.exitValue()}" }.take(300))
            }
        } catch (e: Exception) {
            State(Check.NO_SU, "No su binary found (device not rooted or root hidden from Aiko).")
        }
        if (::appContext.isInitialized) {
            prefs.edit().putBoolean("root_granted", result.check == Check.GRANTED).apply()
        }
        _state.value = result
        result.check
    }

    fun execBlocking(script: String, timeoutSec: Long = 30L): ExecResult {
        val p = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
        p.outputStream.close()
        val finished = p.waitFor(timeoutSec.coerceIn(1L, 300L), TimeUnit.SECONDS)
        if (!finished) {
            p.destroyForcibly()
            return ExecResult(-1, "Root command timed out after ${timeoutSec}s", timedOut = true)
        }
        val out = p.inputStream.bufferedReader().readText()
        return ExecResult(p.exitValue(), out, timedOut = false)
    }
}
