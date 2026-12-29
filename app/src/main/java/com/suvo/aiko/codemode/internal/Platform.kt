package com.suvo.aiko.codemode.internal

import android.icu.text.BreakIterator
import java.text.Normalizer
import java.util.concurrent.ConcurrentLinkedQueue

internal fun platformNormalizeNfc(text: String): String {
    return Normalizer.normalize(text, Normalizer.Form.NFC)
}

internal fun platformSegmentWords(text: String): List<String> {
    val iterator = BreakIterator.getWordInstance()
    iterator.setText(text)
    val words = mutableListOf<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        if (iterator.ruleStatus != BreakIterator.WORD_NONE) {
            val token = text.substring(start, end).trim()
            if (token.isNotEmpty()) words.add(token)
        }
        start = end
        end = iterator.next()
    }
    return words
}

internal fun platformNanoTime(): Long = System.nanoTime()

internal class ThreadSafeQueue<T> {
    private val delegate = ConcurrentLinkedQueue<T>()

    fun add(item: T) {
        delegate.add(item)
    }

    fun toList(): List<T> = delegate.toList()
}
