package com.suvo.aiko.okia.hooks

class InputHolder(
    initialText: String
) {

    var text: String = initialText
        private set

    var lastWriter: String? = null
        private set

    fun write(text: String, signature: String) {
        this.text = text
        lastWriter = signature
    }
}
