package io.novausb.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.novausb.app.root.BlockDisk
import io.novausb.app.root.FsFormat
import io.novausb.app.root.PartTable

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionsStep(ui: FlashUi, onTap: () -> Unit) {
    StepHeading(
        icon = Icons.Rounded.Tune,
        eyebrow = "STEP 3 OF 4",
        title = "Format Options",
        subtitle = "Rufus-style settings powered by root. Pick any file system.",
    )
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Partition scheme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartTable.entries.forEach { t ->
                    FilterChip(
                        selected = ui.partTable == t,
                        onClick = { onTap(); ui.partTable = t },
                        label = { Text("${t.label} · ${t.hint}") },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("File system", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FsFormat.entries.forEach { f ->
                    FilterChip(
                        selected = ui.fs == f,
                        onClick = { onTap(); ui.fs = f },
                        label = { Text(f.label) },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
            Text(ui.fs.hint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedTextField(
                value = ui.label,
                onValueChange = { s -> ui.label = s.uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(11) },
                label = { Text("Volume label") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow("DD raw image mode", "For Linux hybrid ISOs. Off = Rufus-style file copy for Windows ISOs", ui.ddMode, true) { onTap(); ui.ddMode = it }
            SwitchRow("Windows 11 bypass", "Skip TPM, Secure Boot, RAM & MS account", ui.win11Bypass, !ui.ddMode) { onTap(); ui.win11Bypass = it }
        }
    }
}

@Composable
fun ReadyStep(ui: FlashUi, selectedDisk: BlockDisk?, statusOk: Boolean?, logText: String) {
    StepHeading(
        icon = Icons.Rounded.FlashOn,
        eyebrow = "STEP 4 OF 4",
        title = "Ready to Go",
        subtitle = "Double-check your settings. Everything on the USB drive will be erased.",
    )
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryLine("Drive", "${selectedDisk?.model ?: "-"} (${selectedDisk?.sizeText ?: ""})")
            SummaryLine("Device", selectedDisk?.path ?: "-")
            SummaryLine("ISO", ui.isoName ?: "None (Format only)")
            SummaryLine("Layout", "${ui.partTable.label} · ${ui.fs.label} · ${ui.label}")
            SummaryLine("Mode", if (ui.ddMode) "DD Raw Image" else if (ui.win11Bypass) "Rufus-style copy + Win11 bypass" else "Rufus-style file copy")
        }
    }
    if (logText.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = when (statusOk) {
                true -> MaterialTheme.colorScheme.tertiaryContainer
                false -> MaterialTheme.colorScheme.errorContainer
                null -> MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (statusOk != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (statusOk == true) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (statusOk == true) "Done!" else "Failed", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text(logText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}
