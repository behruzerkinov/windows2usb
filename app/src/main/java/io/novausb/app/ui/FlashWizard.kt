package io.novausb.app.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.novausb.app.root.BlockDisk
import io.novausb.app.root.FsFormat
import io.novausb.app.root.PartTable

@Stable
class FlashUi {
    var step by mutableIntStateOf(0)
    var isoUri by mutableStateOf<Uri?>(null)
    var isoName by mutableStateOf<String?>(null)
    var fs by mutableStateOf(FsFormat.EXFAT)
    var partTable by mutableStateOf(PartTable.GPT)
    var label by mutableStateOf("NOVAUSB")
    var ddMode by mutableStateOf(false)
    var win11Bypass by mutableStateOf(true)
}

@Composable
fun FlashWizard(
    ui: FlashUi,
    hasRoot: Boolean?,
    disks: List<BlockDisk>,
    selectedDisk: BlockDisk?,
    scanning: Boolean,
    statusOk: Boolean?,
    logText: String,
    onSelectDisk: (BlockDisk) -> Unit,
    onRefresh: () -> Unit,
    onTap: () -> Unit,
    onPickIso: () -> Unit,
) {
    AnimatedContent(
        targetState = ui.step,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally { it / 3 * dir } + fadeIn()) togetherWith
                (slideOutHorizontally { -it / 3 * dir } + fadeOut())
        },
        label = "wizard_step",
    ) { currentStep ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (currentStep) {
                0 -> DriveStep(ui, hasRoot, disks, selectedDisk, scanning, onSelectDisk, onRefresh, onTap)
                1 -> IsoStep(ui, onPickIso, onTap)
                2 -> OptionsStep(ui, onTap)
                3 -> ReadyStep(ui, selectedDisk, statusOk, logText)
            }
        }
    }
}

@Composable
private fun DriveStep(
    ui: FlashUi,
    hasRoot: Boolean?,
    disks: List<BlockDisk>,
    selectedDisk: BlockDisk?,
    scanning: Boolean,
    onSelectDisk: (BlockDisk) -> Unit,
    onRefresh: () -> Unit,
    onTap: () -> Unit,
) {
    StepHeading(
        icon = Icons.Rounded.Usb,
        eyebrow = "STEP 1 OF 4",
        title = "Choose USB Drive",
        subtitle = "Only external USB OTG drives are shown. Internal phone storage is hidden for safety.",
    )
    if (disks.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (hasRoot == false) "Root permission required" else if (scanning) "Scanning..." else "No USB drive detected",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (hasRoot == false) "Grant su access in Magisk/KernelSU and tap recheck on the Root page." else "Plug in your USB drive via OTG (not MTP) and tap scan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(onClick = { onTap(); onRefresh() }, enabled = !scanning, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (scanning) "Scanning..." else "Scan drives")
                }
            }
        }
    } else {
        disks.forEach { d ->
            val isSel = selectedDisk?.path == d.path
            Surface(
                onClick = { onTap(); onSelectDisk(d) },
                shape = RoundedCornerShape(22.dp),
                color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.model, style = MaterialTheme.typography.titleMedium)
                        Text("${d.path} · ${d.sizeText}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isSel) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.IsoStep(ui: FlashUi, onPickIso: () -> Unit, onTap: () -> Unit) {
    StepHeading(
        icon = Icons.Rounded.Album,
        eyebrow = "STEP 2 OF 4",
        title = "Select ISO Image",
        subtitle = "Pick a Windows or Linux ISO file, or skip to format your USB drive only.",
    )
    Surface(
        onClick = { onTap(); onPickIso() },
        shape = RoundedCornerShape(26.dp),
        color = if (ui.isoUri != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (ui.isoUri != null) Icons.Rounded.Album else Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(42.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = ui.isoName ?: "Tap to browse ISO",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (ui.isoUri != null) "Tap to change file" else "Windows ISOs copy files (Rufus style). >4 GB WIM needs exFAT, NTFS or wimlib",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (ui.isoUri != null) {
        OutlinedButton(
            onClick = { onTap(); ui.isoUri = null; ui.isoName = null },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Remove ISO (Format Only)")
        }
    }
}
