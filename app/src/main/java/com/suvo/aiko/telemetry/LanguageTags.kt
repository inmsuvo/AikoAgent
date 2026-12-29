package com.suvo.aiko.telemetry

internal fun boundedLanguageTag(tag: String, maxLength: Int): String? {
    if (tag.isEmpty() || tag.length > maxLength) return null
    return tag
}
