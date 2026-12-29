package com.suvo.aiko.store

import android.util.Log
import kotlinx.coroutines.CancellationException

object AikoStoreLog {
    fun d(tag: String, msg: String) {
        Log.d(tag, msg)
    }

    fun i(tag: String, msg: String) {
        Log.i(tag, msg)
    }

    fun w(tag: String, msg: String, err: Throwable? = null) {
        if (err != null) Log.w(tag, msg, err) else Log.w(tag, msg)
    }

    fun e(tag: String, msg: String, err: Throwable? = null) {
        if (err != null) Log.e(tag, msg, err) else Log.e(tag, msg)
    }
}

inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (c: CancellationException) {
    throw c
} catch (t: Throwable) {
    Result.failure(t)
}

inline fun <T> tryOrNull(block: () -> T): T? = try {
    block()
} catch (c: CancellationException) {
    throw c
} catch (_: Throwable) {
    null
}
