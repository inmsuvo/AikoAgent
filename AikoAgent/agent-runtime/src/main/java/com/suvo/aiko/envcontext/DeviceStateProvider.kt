package com.suvo.aiko.envcontext

fun interface DeviceStateProvider {
    fun getDeviceState(): DeviceStateSnapshot
}
