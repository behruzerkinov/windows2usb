package io.novausb.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.novausb.app.ui.NovaUsbApp
import io.novausb.app.ui.NovaUsbTheme
import io.novausb.app.ui.SettingsStore
import io.novausb.app.ui.ThemeMode

class MainActivity : ComponentActivity() {
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        themeMode = SettingsStore.load(this).theme
        applyHighRefreshRate(SettingsStore.load(this).highRefresh)

        setContent {
            NovaUsbTheme(mode = themeMode) {
                NovaUsbApp(
                    onThemeChange = { themeMode = it },
                    onHighRefreshChange = { applyHighRefreshRate(it) },
                )
            }
        }
    }

    /** Runs the window at the highest display mode, so Compose animates at 120 Hz. */
    @Suppress("DEPRECATION")
    private fun applyHighRefreshRate(enabled: Boolean) {
        if (!enabled) return

        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        }
        val best = display?.supportedModes?.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = best.modeId
            preferredRefreshRate = best.refreshRate
        }
    }
}
