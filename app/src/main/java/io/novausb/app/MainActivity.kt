package io.novausb.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.novausb.app.ui.NovaUsbApp
import io.novausb.app.ui.SettingsStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyHighRefreshRate()
        setContent {
            NovaUsbApp()
        }
    }

    /** Runs the window at the highest display mode, so Compose animates at 120 Hz. */
    @Suppress("DEPRECATION")
    private fun applyHighRefreshRate() {
        val enabled = getSharedPreferences(SettingsStore.PREFS, MODE_PRIVATE)
            .getBoolean(SettingsStore.KEY_HIGH_REFRESH, true)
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
