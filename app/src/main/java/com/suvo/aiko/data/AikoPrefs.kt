package com.suvo.aiko.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aikoDataStore: DataStore<Preferences> by preferencesDataStore(name = "aiko_prefs")

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromKey(raw: String?): ThemeMode = entries.firstOrNull { it.key == raw } ?: SYSTEM
    }
}

data class AikoSettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false
)

object AikoPrefs {
    private val KEY_THEME = stringPreferencesKey("theme_mode")
    private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
    private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")

    private lateinit var appCtx: Context

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
    }

    val state: Flow<AikoSettingsState>
        get() = appCtx.aikoDataStore.data.map { p ->
            AikoSettingsState(
                themeMode = ThemeMode.fromKey(p[KEY_THEME]),
                dynamicColor = p[KEY_DYNAMIC_COLOR] ?: false,
                hapticsEnabled = p[KEY_HAPTICS] ?: true,
                keepScreenOn = p[KEY_KEEP_SCREEN_ON] ?: false
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        appCtx.aikoDataStore.edit { it[KEY_THEME] = mode.key }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        appCtx.aikoDataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        appCtx.aikoDataStore.edit { it[KEY_HAPTICS] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        appCtx.aikoDataStore.edit { it[KEY_KEEP_SCREEN_ON] = enabled }
    }
}
