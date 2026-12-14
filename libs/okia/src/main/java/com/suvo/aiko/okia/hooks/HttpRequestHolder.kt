package com.suvo.aiko.okia.hooks

import com.suvo.aiko.okia.transport.HttpRequest

class HttpRequestHolder(
    initialRequest: HttpRequest
) {

    var request: HttpRequest = initialRequest
        private set

    var lastWriter: String? = null
        private set

    fun write(request: HttpRequest, signature: String) {
        this.request = request
        lastWriter = signature
    }
}
