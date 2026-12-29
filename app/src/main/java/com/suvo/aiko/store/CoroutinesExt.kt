package com.suvo.aiko.store

import kotlinx.coroutines.CancellationException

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
