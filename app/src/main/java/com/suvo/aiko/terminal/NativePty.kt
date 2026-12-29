package com.suvo.aiko.terminal

/**
 * JNI bridge to libaiko_pty.so (POSIX /dev/ptmx PTY subprocess manager).
 */
object NativePty {
    @Volatile
    var isLoaded: Boolean = false
        private set

    @Volatile
    var loadError: String? = null
        private set

    init {
        try {
            System.loadLibrary("aiko_pty")
            isLoaded = true
        } catch (t: Throwable) {
            isLoaded = false
            loadError = t.message ?: t.javaClass.simpleName
        }
    }

    @JvmStatic
    external fun createSubprocess(
        cmd: String,
        cwd: String,
        args: Array<String>,
        envVars: Array<String>,
        rows: Int,
        cols: Int,
        pidOut: IntArray
    ): Int

    @JvmStatic
    external fun setPtyWindowSize(fd: Int, rows: Int, cols: Int): Int

    @JvmStatic
    external fun waitFor(pid: Int): Int

    @JvmStatic
    external fun sendSignal(pid: Int, signal: Int): Int

    @JvmStatic
    external fun isProcessAlive(pid: Int): Boolean

    @JvmStatic
    external fun closeFd(fd: Int)
}
