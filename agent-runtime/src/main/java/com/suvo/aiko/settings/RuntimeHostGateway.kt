package com.suvo.aiko.settings

interface RuntimeHostGateway {
    suspend fun postNotification(title: String, content: String, uri: String?): Boolean
}
