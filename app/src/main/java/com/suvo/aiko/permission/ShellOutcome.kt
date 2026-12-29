package com.suvo.aiko.permission

// WHY: null exitCode indicates timeout or process creation failure.
data class ShellOutcome(
    val exitCode: Int?,
    val stdout: List<String> = emptyList(),
) {
    val isSuccess: Boolean get() = exitCode == 0
}
