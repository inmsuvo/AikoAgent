package com.suvo.aiko.app.ui.model

import com.suvo.aiko.business.permission.Permission
import com.suvo.aiko.business.permission.PermissionManager
import com.suvo.aiko.business.permission.PermissionState
import com.suvo.aiko.service.requireService

internal suspend fun requestBatteryExemptionIfNeeded() {
    val manager = requireService<PermissionManager>()
    if (manager.status(Permission.BATTERY_OPTIMIZATION) == PermissionState.GRANTED) {
        return
    }
    manager.request(Permission.BATTERY_OPTIMIZATION)
}
