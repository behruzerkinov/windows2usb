package io.novausb.app.ui

import android.content.Context

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    BLACK("black", "Pitch black");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val highRefresh: Boolean = true,
    val scanOnOpen: Boolean = true,
    val confirmErase: Boolean = true,
    val keepAwake: Boolean = true,
    val showLog: Boolean = true,
)

object SettingsStore {
    const val PREFS = "novausb_settings"

    const val KEY_THEME = "theme"
    const val KEY_HAPTICS = "haptics"
    const val KEY_HIGH_REFRESH = "high_refresh"
    const val KEY_SCAN_ON_OPEN = "scan_on_open"
    const val KEY_CONFIRM_ERASE = "confirm_erase"
    const val KEY_KEEP_AWAKE = "keep_awake"
    const val KEY_SHOW_LOG = "show_job_log"

    fun load(ctx: Context): AppSettings {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppSettings(
            theme = ThemeMode.fromId(p.getString(KEY_THEME, ThemeMode.SYSTEM.id)),
            haptics = p.getBoolean(KEY_HAPTICS, true),
            highRefresh = p.getBoolean(KEY_HIGH_REFRESH, true),
            scanOnOpen = p.getBoolean(KEY_SCAN_ON_OPEN, true),
            confirmErase = p.getBoolean(KEY_CONFIRM_ERASE, true),
            keepAwake = p.getBoolean(KEY_KEEP_AWAKE, true),
            showLog = p.getBoolean(KEY_SHOW_LOG, true),
        )
    }

    fun save(ctx: Context, settings: AppSettings) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_THEME, settings.theme.id)
            .putBoolean(KEY_HAPTICS, settings.haptics)
            .putBoolean(KEY_HIGH_REFRESH, settings.highRefresh)
            .putBoolean(KEY_SCAN_ON_OPEN, settings.scanOnOpen)
            .putBoolean(KEY_CONFIRM_ERASE, settings.confirmErase)
            .putBoolean(KEY_KEEP_AWAKE, settings.keepAwake)
            .putBoolean(KEY_SHOW_LOG, settings.showLog)
            .apply()
    }
}
