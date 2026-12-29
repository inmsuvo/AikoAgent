package com.suvo.aiko.crash

import android.content.Context

object AikoCrashScrubber {
    private val ipv4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    private val ipv6 = Regex("""\b(?:[0-9a-fA-F]{1,4}:){3,7}[0-9a-fA-F]{1,4}\b""")
    private val urlHost = Regex("""\b([a-zA-Z][a-zA-Z0-9+.-]*://)(?:[^/\s@]+@)?[^/\s:"'?#]+""")
    private val email = Regex("""\b[\w.+-]+@[\w-]+(?:\.[\w-]+)+\b""")
    private val quotedHost = Regex("""(?i)(\bhost\s+")([^"]+)(")""")
    private val keyValue = Regex("""(?i)\b(token|access_token|refresh_token|key|apikey|api_key|secret|password|passwd|pass|auth|sig|signature|code|session|cookie|csrf)(\s*[=:]\s*)([^\s&,;"']+)""")
    private val bearer = Regex("""(?i)\b(bearer|basic)\s+[A-Za-z0-9._~+/=-]{8,}""")
    private val longSecret = Regex("""\b[A-Za-z0-9_\-+/=]{32,}\b""")

    fun scrub(ctx: Context, report: String): String = scrub(ctx.packageName, report)

    internal fun scrub(packageName: String, report: String): String {
        var s = report
        val pkg = Regex.escape(packageName)
        s = s.replace(Regex("""/data/(?:data|user/\d+)/$pkg/files/home"""), "~")
        s = s.replace(Regex("""/data/(?:data|user/\d+|user_de/\d+)/$pkg"""), "<app>")
        s = s.replace(Regex("""/storage/emulated/\d+"""), "/sdcard")
        s = s.replace(bearer) { "${it.groupValues[1]} <hidden>" }
        s = s.replace(keyValue) { "${it.groupValues[1]}${it.groupValues[2]}<hidden>" }
        s = s.replace(urlHost) { "${it.groupValues[1]}<host>" }
        s = s.replace(email, "<user@host>")
        s = s.replace(quotedHost) { "${it.groupValues[1]}<host>${it.groupValues[3]}" }
        s = s.replace(ipv4, "<ip>")
        s = s.replace(ipv6, "<ip>")
        s = s.replace(longSecret, "<hidden>")
        return s
    }
}
