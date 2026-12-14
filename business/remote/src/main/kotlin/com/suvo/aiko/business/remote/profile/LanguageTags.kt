package com.suvo.aiko.business.remote.profile

internal fun boundedLanguageTag(tag: String, maxLength: Int): String? {
    if (tag.isEmpty() || tag.length > maxLength) return null
    return tag
}
