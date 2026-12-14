package com.suvo.aiko.libterm.runtime

import com.suvo.aiko.libterm.TerminalFailure

sealed interface TermResult<out T> {
    data class Success<T>(
        val value: T,
    ) : TermResult<T>

    data class Failure(
        val failure: TerminalFailure,
    ) : TermResult<Nothing>
}
