package com.suvo.aiko.uikit.infra.nav

import androidx.compose.runtime.compositionLocalOf

interface Page {
    val routeKey: String
}

val LocalPageTitle = compositionLocalOf { "" }
