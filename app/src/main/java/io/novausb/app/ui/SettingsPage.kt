package io.novausb.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.novausb.app.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(
    settings: AppSettings,
    onUpdate: (AppSettings) -> Unit,
    onTap: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StepHeading(
            icon = Icons.Rounded.Settings,
            eyebrow = "SETTINGS",
            title = "Tune NovaUSB",
            subtitle = "Every change is saved and applies at once.",
        )
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(
                            selected = settings.theme == m,
                            onClick = { onTap(); onUpdate(settings.copy(theme = m)) },
                            label = { Text(m.label) },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow("Haptic feedback", "Small vibration on each action", settings.haptics, true) { onTap(); onUpdate(settings.copy(haptics = it)) }
                SwitchRow("High refresh rate", "Ask the screen for the fastest mode, up to 120 Hz", settings.highRefresh, true) { onTap(); onUpdate(settings.copy(highRefresh = it)) }
                SwitchRow("Scan on open", "Find USB drives when the app starts", settings.scanOnOpen, true) { onTap(); onUpdate(settings.copy(scanOnOpen = it)) }
                SwitchRow("Confirm before erase", "Show a warning dialog before formatting", settings.confirmErase, true) { onTap(); onUpdate(settings.copy(confirmErase = it)) }
                SwitchRow("Keep screen awake", "Stop the screen from sleeping while the app is open", settings.keepAwake, true) { onTap(); onUpdate(settings.copy(keepAwake = it)) }
                SwitchRow("Show job log", "Show a progress dialog with log lines during a job", settings.showLog, true) { onTap(); onUpdate(settings.copy(showLog = it)) }
            }
        }
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.creator_avatar),
                    contentDescription = "behruzerkinov GitHub avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape),
                )
                Text("Made by behruzerkinov", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Original creator of NovaUSB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onTap(); onOpenUrl("https://github.com/behruzerkinov") },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("GitHub profile") }
                    OutlinedButton(
                        onClick = { onTap(); onOpenUrl("https://github.com/behruzerkinov/windows2usb") },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Project repo") }
                }
            }
        }
    }
}
