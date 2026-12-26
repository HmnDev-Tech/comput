package com.hamondev.comput

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * App settings backed by SharedPreferences. Every setter persists immediately
 * and updates Compose state so readers recompose on change.
 */
class Preferences(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("comput_prefs", Context.MODE_PRIVATE)

    var themeMode: String by mutableStateOf(sp.getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM)
        private set
    var dynamicColor: Boolean by mutableStateOf(sp.getBoolean(KEY_DYNAMIC_COLOR, true))
        private set
    /** 0 = default indigo seed, otherwise a preset index from the Lab/Settings palette. */
    var seedColor: Int by mutableStateOf(sp.getInt(KEY_SEED_COLOR, 0))
        private set
    var reducedMotion: Boolean by mutableStateOf(sp.getBoolean(KEY_REDUCED_MOTION, false))
        private set
    var defaultMode: String by mutableStateOf(sp.getString(KEY_DEFAULT_MODE, "ADB") ?: "ADB")
        private set
    var terminalFontSize: Int by mutableStateOf(sp.getInt(KEY_FONT_SIZE, 14).coerceIn(8, 28))
        private set
    var autoRish: Boolean by mutableStateOf(sp.getBoolean(KEY_AUTO_RISH, false))
        private set
    var keepScreenOn: Boolean by mutableStateOf(sp.getBoolean(KEY_KEEP_SCREEN_ON, true))
        private set
    var appLock: Boolean by mutableStateOf(sp.getBoolean(KEY_APP_LOCK, false))
        private set

    fun setThemeMode(value: String) = put(KEY_THEME_MODE, value) { themeMode = it }
    fun setDynamicColor(value: Boolean) = put(KEY_DYNAMIC_COLOR, value) { dynamicColor = it }
    fun setSeedColor(value: Int) = put(KEY_SEED_COLOR, value) { seedColor = it }
    fun setReducedMotion(value: Boolean) = put(KEY_REDUCED_MOTION, value) { reducedMotion = it }
    fun setDefaultMode(value: String) = put(KEY_DEFAULT_MODE, value) { defaultMode = it }
    fun setTerminalFontSize(value: Int) =
        put(KEY_FONT_SIZE, value.coerceIn(8, 28)) { terminalFontSize = it }
    fun setAutoRish(value: Boolean) = put(KEY_AUTO_RISH, value) { autoRish = it }
    fun setKeepScreenOn(value: Boolean) = put(KEY_KEEP_SCREEN_ON, value) { keepScreenOn = it }
    fun setAppLock(value: Boolean) = put(KEY_APP_LOCK, value) { appLock = it }

    private inline fun <T> put(key: String, value: T, assign: (T) -> Unit) {
        sp.edit().apply {
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                else -> error("Unsupported preference type")
            }
        }.apply()
        assign(value)
    }

    companion object {
        const val MODE_SYSTEM = "system"
        const val MODE_LIGHT = "light"
        const val MODE_DARK = "dark"
        const val MODE_BLACK = "black"

        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_SEED_COLOR = "seed_color"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_DEFAULT_MODE = "default_mode"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_AUTO_RISH = "auto_rish"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_APP_LOCK = "app_lock"
    }
}
