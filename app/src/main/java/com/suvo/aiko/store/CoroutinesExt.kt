package com.suvo.aiko.store

import kotlinx.coroutines.CancellationException

internal inline fun <R> runCatchingCancellable(block: () -> R): Result<R> {
    return try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}

internal inline fun <R> tryOrNull(block: () -> R): R? {
    return try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw e
    } catch (_: Throwable) {
        null
    }
}

internal inline fun tryIgnore(block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw e
    } catch (_: Throwable) {
    }
}
