package com.suvo.aiko.crash

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.os.SystemClock
import com.suvo.aiko.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

object AikoCrashHandler {
    private const val CRASH_PROCESS_SUFFIX = ":crash"
    private const val MAX_REPORT_CHARS = 200_000

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (isCrashProcess(app)) return
        runCatching { app.registerActivityLifecycleCallbacks(AikoCrashBreadcrumbs.activityCallbacks) }
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val shown = runCatching {
                reportFile(app).apply { parentFile?.mkdirs() }.writeText(buildReport(app, thread, error))
                app.startActivity(
                    Intent(app, AikoCrashActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }.isSuccess
            if (!shown) {
                previous?.uncaughtException(thread, error)
                return@setDefaultUncaughtExceptionHandler
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    fun isCrashProcess(ctx: Context): Boolean = processName(ctx).endsWith(CRASH_PROCESS_SUFFIX)

    fun reportFile(ctx: Context): File = File(ctx.filesDir, "crash/last_crash.txt")

    private fun processName(ctx: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Application.getProcessName()
        else runCatching { File("/proc/self/cmdline").readText().trimEnd('\u0000') }.getOrDefault(ctx.packageName)

    private fun buildReport(ctx: Context, thread: Thread, error: Throwable): String {
        val trace = runCatching {
            StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        }.getOrElse { error.toString() }
        val rt = Runtime.getRuntime()
        val mb = 1024 * 1024
        val report = buildString {
            appendLine("Aiko crash report")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) ${BuildConfig.APPLICATION_ID} ${BuildConfig.BUILD_TYPE}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("CPU: ${safe { Build.SUPPORTED_ABIS.joinToString(", ") }}")
            appendLine("Thread: ${thread.name}")
            appendLine("Uptime: ${safe { formatDuration(SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()) }}")
            appendLine("On screen: ${safe { if (AikoCrashBreadcrumbs.isInForeground) "yes" else "no (background)" }}")
            appendLine("Active agent: ${safe { AikoCrashBreadcrumbs.activeAgent ?: "none" }}")
            appendLine("JVM Memory: used ${(rt.totalMemory() - rt.freeMemory()) / mb} MB / max ${rt.maxMemory() / mb} MB")
            appendLine("Phone Memory: ${safe {
                val info = ActivityManager.MemoryInfo()
                (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
                "${info.availMem / mb} MB free / ${info.totalMem / mb} MB total (low=${info.lowMemory})"
            }}")
            appendLine("Storage: ${safe { "${ctx.filesDir.usableSpace / mb} MB free / ${ctx.filesDir.totalSpace / mb} MB total" }}")
            appendLine("Last screens (oldest first):")
            safe { AikoCrashBreadcrumbs.lines().ifEmpty { listOf("none") }.joinToString("\n") { "  $it" } }
                .let { appendLine(it) }
            appendLine()
            append(trace)
        }
        return if (report.length > MAX_REPORT_CHARS) report.take(MAX_REPORT_CHARS) + "\n... (cut)" else report
    }

    private inline fun safe(read: () -> String): String = runCatching(read).getOrDefault("unknown")

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        return when {
            s < 60 -> "${s}s"
            s < 3600 -> "${s / 60}m ${s % 60}s"
            else -> "${s / 3600}h ${(s % 3600) / 60}m"
        }
    }
}
