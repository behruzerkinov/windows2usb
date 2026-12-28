package io.novausb.app.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.novausb.app.root.BlockDisk
import io.novausb.app.root.FsFormat
import io.novausb.app.root.PartTable
import io.novausb.app.root.RootFlashEngine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NovaUsbApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(0) } // 0: Drive, 1: ISO, 2: Options, 3: Flash
    var hasRoot by remember { mutableStateOf<Boolean?>(null) }
    var disks by remember { mutableStateOf<List<BlockDisk>>(emptyList()) }
    var selectedDisk by remember { mutableStateOf<BlockDisk?>(null) }
    var isoUri by remember { mutableStateOf<Uri?>(null) }
    var isoName by remember { mutableStateOf<String?>(null) }
    var fs by remember { mutableStateOf(FsFormat.EXFAT) }
    var partTable by remember { mutableStateOf(PartTable.GPT) }
    var label by remember { mutableStateOf("NOVAUSB") }
    var ddMode by remember { mutableStateOf(false) }
    var win11Bypass by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var statusOk by remember { mutableStateOf<Boolean?>(null) }
    var logText by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            val root = RootFlashEngine.hasRoot()
            hasRoot = root
            if (root) {
                val found = RootFlashEngine.listUsbDisks()
                disks = found
                selectedDisk = found.firstOrNull { it.path == selectedDisk?.path } ?: found.firstOrNull()
            } else {
                disks = emptyList()
                selectedDisk = null
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val isoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isoUri = uri
            isoName = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: uri.lastPathSegment ?: "image.iso"
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("NovaUSB", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        RootBadge(hasRoot)
                    }
                },
                actions = {
                    if (step == 0) {
                        IconButton(onClick = { refresh() }, enabled = !busy) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh drives")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StepDots(current = step, total = 4)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = { step -= 1 },
                                enabled = !busy,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.height(54.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Back")
                            }
                        }
                        if (step < 3) {
                            val canNext = when (step) {
                                0 -> hasRoot == true && selectedDisk != null
                                else -> true
                            }
                            Button(
                                onClick = { step += 1 },
                                enabled = canNext,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                            ) {
                                Text(if (step == 1 && isoUri == null) "Skip (Format Only)" else "Continue", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Button(
                                onClick = {
                                    val disk = selectedDisk ?: return@Button
                                    busy = true
                                    statusOk = null
                                    logText = ""
                                    scope.launch {
                                        val res = RootFlashEngine.formatAndFlash(
                                            ctx = ctx,
                                            disk = disk,
                                            isoUri = isoUri,
                                            fs = fs,
                                            table = partTable,
                                            label = label,
                                            ddMode = ddMode,
                                            win11Bypass = win11Bypass && !ddMode,
                                            onLog = { line -> logText = if (logText.isEmpty()) line else "$logText\n$line" },
                                        )
                                        busy = false
                                        statusOk = res.isSuccess
                                        if (res.isFailure) logText += "\nERROR: ${res.exceptionOrNull()?.message}"
                                    }
                                },
                                enabled = !busy && selectedDisk != null && hasRoot == true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Working...")
                                } else {
                                    Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isoUri != null) "Format & Flash" else "Format Drive", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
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
                    0 -> {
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
                                        text = if (hasRoot == false) "Root permission required" else "No USB drive detected",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = if (hasRoot == false) "Grant su access in Magisk/KernelSU and tap refresh." else "Plug in your USB drive via OTG (not MTP) and tap refresh.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(onClick = { refresh() }, shape = RoundedCornerShape(14.dp)) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Refresh")
                                    }
                                }
                            }
                        } else {
                            disks.forEach { d ->
                                val isSel = selectedDisk?.path == d.path
                                Surface(
                                    onClick = { selectedDisk = d },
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

                    1 -> {
                        StepHeading(
                            icon = Icons.Rounded.Album,
                            eyebrow = "STEP 2 OF 4",
                            title = "Select ISO Image",
                            subtitle = "Pick a Windows or Linux ISO file, or skip to format your USB drive only.",
                        )
                        Surface(
                            onClick = { isoPicker.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(26.dp),
                            color = if (isoUri != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isoUri != null) Icons.Rounded.Album else Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(42.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = isoName ?: "Tap to browse ISO",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = if (isoUri != null) "Tap to change file" else "Supports >4 GB install.esd on exFAT / NTFS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isoUri != null) {
                            OutlinedButton(
                                onClick = { isoUri = null; isoName = null },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text("Remove ISO (Format Only)")
                            }
                        }
                    }

                    2 -> {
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
                                            selected = partTable == t,
                                            onClick = { partTable = t },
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
                                            selected = fs == f,
                                            onClick = { fs = f },
                                            label = { Text(f.label) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                        )
                                    }
                                }
                                Text(fs.hint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                OutlinedTextField(
                                    value = label,
                                    onValueChange = { s -> label = s.uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(11) },
                                    label = { Text("Volume label") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                SwitchRow("DD raw image mode", "For Linux hybrid ISOs", ddMode, true) { ddMode = it }
                                SwitchRow("Windows 11 bypass", "Skip TPM, Secure Boot, RAM & MS account", win11Bypass, !ddMode) { win11Bypass = it }
                            }
                        }
                    }

                    3 -> {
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
                                SummaryLine("ISO", isoName ?: "None (Format only)")
                                SummaryLine("Layout", "${partTable.label} · ${fs.label} · $label")
                                SummaryLine("Mode", if (ddMode) "DD Raw Image" else if (win11Bypass) "Standard + Win11 Bypass" else "Standard")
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
                }
            }
        }
    }
}

@Composable
private fun StepHeading(icon: ImageVector, eyebrow: String, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { i ->
            val active = i == current
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(6.dp)
                    .width(if (active) 24.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

@Composable
private fun RootBadge(hasRoot: Boolean?) {
    val bg = when (hasRoot) {
        true -> MaterialTheme.colorScheme.tertiaryContainer
        false -> MaterialTheme.colorScheme.errorContainer
        null -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when (hasRoot) {
        true -> MaterialTheme.colorScheme.onTertiaryContainer
        false -> MaterialTheme.colorScheme.onErrorContainer
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = when (hasRoot) {
                    true -> "ROOT"
                    false -> "NO ROOT"
                    null -> "..."
                },
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}

@Composable
private fun SummaryLine(k: String, v: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
