package de.simon.dankelmann.bluetoothlespam.Helpers

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import de.simon.dankelmann.bluetoothlespam.Datastore.SettingsKeys
import de.simon.dankelmann.bluetoothlespam.Datastore.SettingsRepository
import de.simon.dankelmann.bluetoothlespam.R

class ThemeManager private constructor() {

    companion object {
        const val THEME_MODE_KEY = "theme_mode"
        const val THEME_MODE_DEFAULT = "default"
        private const val THEME_MODE_LIGHT = "light"
        private const val THEME_MODE_DARK = "dark"
        // OLED forces night mode (same as Dark) plus pure-black surfaces — see isOledActive().
        const val THEME_MODE_OLED = "oled"

        // 0 is a sentinel meaning "use the device's Material You color" (the default) —
        // never a real seed since alpha=0 isn't a usable color anyway.
        const val THEME_SEED_COLOR_KEY = "theme_seed_color"
        const val THEME_SEED_COLOR_DEVICE = 0

        private var instance: ThemeManager? = null

        fun getInstance(): ThemeManager {
            if (instance == null) {
                instance = ThemeManager()
            }
            return instance!!
        }
    }

    fun getSeedColor(context: Context): Int {
        return SettingsRepository.getInstance(context).current[SettingsKeys.THEME_SEED_COLOR]
            ?: THEME_SEED_COLOR_DEVICE
    }

    fun setSeedColor(context: Context, argb: Int) {
        SettingsRepository.getInstance(context).setThemeSeedColorAsync(argb)
    }

    fun applyTheme(context: Context) {
        applyThemeMode(getTheme(context))
    }

    private fun nightModeFor(themeMode: String): Int {
        return when (themeMode) {
            THEME_MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_MODE_DARK, THEME_MODE_OLED -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    }

    private fun isNightActive(context: Context): Boolean {
        return (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun resolvesToNight(context: Context, themeMode: String): Boolean {
        return when (nightModeFor(themeMode)) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> isNightActive(context)
        }
    }

    private fun applyThemeMode(themeMode: String) {
        AppCompatDelegate.setDefaultNightMode(nightModeFor(themeMode))
    }

    fun isOledActive(context: Context): Boolean {
        return getTheme(context) == THEME_MODE_OLED
    }

    fun setTheme(context: Context, themeMode: String) {
        val currentTheme = getTheme(context)
        if (currentTheme == themeMode) return

        val currentResolvesDark = resolvesToNight(context, currentTheme)
        val newResolvesDark = resolvesToNight(context, themeMode)
        val oledChanged = (currentTheme == THEME_MODE_OLED) != (themeMode == THEME_MODE_OLED)

        SettingsRepository.getInstance(context).setThemeModeAsync(themeMode)

        // Avoid unnecessary activity/UI refresh when the effective appearance stays the same
        // (e.g. Auto already resolves to Light and user picks Light, or Light -> Auto while system is Light).
        if (currentResolvesDark != newResolvesDark || oledChanged) {
            applyThemeMode(themeMode)
        }
    }

    fun getTheme(context: Context): String {
        return SettingsRepository.getInstance(context).current[SettingsKeys.THEME_MODE] ?: THEME_MODE_DEFAULT
    }

    fun getThemeString(context: Context): String {
        val current = getTheme(context)
        val resId = when (current) {
            THEME_MODE_LIGHT -> R.string.preference_theme_mode_light
            THEME_MODE_DARK -> R.string.preference_theme_mode_dark
            THEME_MODE_OLED -> R.string.preference_theme_mode_oled
            else -> R.string.preference_theme_mode_follow_system
        }
        return context.getString(resId)
    }

    fun isDynamicColorEnabled(context: Context): Boolean {
        return SettingsRepository.getInstance(context).current[SettingsKeys.DYNAMIC_COLOR_ENABLED] ?: true
    }

    fun setDynamicColorEnabled(context: Context, enabled: Boolean) {
        SettingsRepository.getInstance(context).setDynamicColorEnabledAsync(enabled)
    }

    fun isBlurEnabled(context: Context): Boolean {
        return SettingsRepository.getInstance(context).current[SettingsKeys.BLUR_ENABLED] ?: true
    }

    fun setBlurEnabled(context: Context, enabled: Boolean) {
        SettingsRepository.getInstance(context).setBlurEnabledAsync(enabled)
    }
}
