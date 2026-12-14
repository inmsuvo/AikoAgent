package com.suvo.aiko.business.remote.profile

import com.suvo.aiko.xsettings.XSettings
import com.suvo.aiko.api.telemetry.TelemetryContract
import com.suvo.aiko.service.requireService

internal object ReportedAppLanguage {
    private val settings: XSettings
        get() = requireService()

    fun read(): String? = boundedLanguageTag(
        settings.appLanguageTag.value,
        TelemetryContract.LIMIT_APP_LANG_LENGTH,
    )
}
