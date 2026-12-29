package com.suvo.aiko.service

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

internal object ServiceStore {
    private val services = ConcurrentHashMap<KClass<*>, Any>()

    fun put(type: KClass<*>, service: Any) {
        services[type] = service
    }

    fun find(type: KClass<*>): Any? = services[type]

    fun clear() {
        services.clear()
    }
}
