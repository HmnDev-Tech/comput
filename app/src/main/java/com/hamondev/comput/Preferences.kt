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

    private val _themeMode = mutableStateOf(sp.getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM)
    val themeMode: String get() = _themeMode.value
    private val _dynamicColor = mutableStateOf(sp.getBoolean(KEY_DYNAMIC_COLOR, true))
    val dynamicColor: Boolean get() = _dynamicColor.value
    private val _seedColor = mutableStateOf(sp.getInt(KEY_SEED_COLOR, 0))
    /** 0 = default indigo seed, otherwise a preset index from the Lab/Settings palette. */
    val seedColor: Int get() = _seedColor.value
    private val _reducedMotion = mutableStateOf(sp.getBoolean(KEY_REDUCED_MOTION, false))
    val reducedMotion: Boolean get() = _reducedMotion.value
    private val _defaultMode = mutableStateOf(sp.getString(KEY_DEFAULT_MODE, "ADB") ?: "ADB")
    val defaultMode: String get() = _defaultMode.value
    private val _terminalFontSize = mutableStateOf(sp.getInt(KEY_FONT_SIZE, 14).coerceIn(8, 28))
    val terminalFontSize: Int get() = _terminalFontSize.value
    private val _autoRish = mutableStateOf(sp.getBoolean(KEY_AUTO_RISH, false))
    val autoRish: Boolean get() = _autoRish.value
    private val _keepScreenOn = mutableStateOf(sp.getBoolean(KEY_KEEP_SCREEN_ON, true))
    val keepScreenOn: Boolean get() = _keepScreenOn.value
    private val _appLock = mutableStateOf(sp.getBoolean(KEY_APP_LOCK, false))
    val appLock: Boolean get() = _appLock.value

    fun setThemeMode(value: String) = put(KEY_THEME_MODE, value) { _themeMode.value = it }
    fun setDynamicColor(value: Boolean) = put(KEY_DYNAMIC_COLOR, value) { _dynamicColor.value = it }
    fun setSeedColor(value: Int) = put(KEY_SEED_COLOR, value) { _seedColor.value = it }
    fun setReducedMotion(value: Boolean) = put(KEY_REDUCED_MOTION, value) { _reducedMotion.value = it }
    fun setDefaultMode(value: String) = put(KEY_DEFAULT_MODE, value) { _defaultMode.value = it }
    fun setTerminalFontSize(value: Int) =
        put(KEY_FONT_SIZE, value.coerceIn(8, 28)) { _terminalFontSize.value = it }
    fun setAutoRish(value: Boolean) = put(KEY_AUTO_RISH, value) { _autoRish.value = it }
    fun setKeepScreenOn(value: Boolean) = put(KEY_KEEP_SCREEN_ON, value) { _keepScreenOn.value = it }
    fun setAppLock(value: Boolean) = put(KEY_APP_LOCK, value) { _appLock.value = it }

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
