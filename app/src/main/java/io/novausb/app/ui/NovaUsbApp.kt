package io.novausb.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.novausb.app.root.BlockDisk
import io.novausb.app.root.RootFlashEngine
import io.novausb.app.root.RootInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ROOT_STEPS = listOf(
    "Checking app user id",
    "Looking for su binary",
    "Testing su access",
    "Listing flash tools",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NovaUsbApp(
    onThemeChange: (ThemeMode) -> Unit = {},
    onHighRefreshChange: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    var settings by remember { mutableStateOf(SettingsStore.load(ctx)) }

    fun updateSettings(new: AppSettings) {
        val old = settings
        settings = new
        SettingsStore.save(ctx, new)
        if (new.theme != old.theme) onThemeChange(new.theme)
        if (new.highRefresh != old.highRefresh) onHighRefreshChange(new.highRefresh)
    }

    fun tap() {
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    DisposableEffect(settings.keepAwake) {
        view.keepScreenOn = settings.keepAwake
        onDispose { view.keepScreenOn = false }
    }

    val ui = remember { FlashUi() }

    var hasRoot by remember { mutableStateOf<Boolean?>(null) }
    var disks by remember { mutableStateOf<List<BlockDisk>>(emptyList()) }
    var selectedDisk by remember { mutableStateOf<BlockDisk?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var statusOk by remember { mutableStateOf<Boolean?>(null) }
    var logText by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }
    var showProgress by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    var rootInfo by remember { mutableStateOf<RootInfo?>(null) }
    var tools by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastCheck by remember { mutableStateOf<String?>(null) }
    var showRootDialog by remember { mutableStateOf(false) }
    var rootStep by remember { mutableIntStateOf(0) }

    fun refresh() {
        if (scanning) return
        scope.launch {
            scanning = true
            val root = RootFlashEngine.hasRoot()
            hasRoot = root
            val found = RootFlashEngine.listUsbDisks()
            disks = found
            selectedDisk = found.firstOrNull { it.path == selectedDisk?.path } ?: found.firstOrNull()
            scanning = false
        }
    }

    fun recheckRoot() {
        scope.launch {
            showRootDialog = true
            rootStep = 0
            lastCheck = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            delay(250)
            rootStep = 1
            val info = RootFlashEngine.inspectRoot()
            delay(250)
            rootStep = 2
            delay(280)
            rootStep = 3
            val found = RootFlashEngine.installedTools()
            delay(220)
            rootInfo = info
            tools = found
            hasRoot = info.hasRoot
            rootStep = ROOT_STEPS.size
        }
    }

    fun startFlash() {
        val disk = selectedDisk ?: return
        busy = true
        statusOk = null
        logText = ""
        showProgress = true
        scope.launch {
            val res = RootFlashEngine.formatAndFlash(
                ctx = ctx,
                disk = disk,
                isoUri = ui.isoUri,
                fs = ui.fs,
                table = ui.partTable,
                label = ui.label,
                ddMode = ui.ddMode,
                win11Bypass = ui.win11Bypass && !ui.ddMode,
                onLog = { line -> logText = if (logText.isEmpty()) line else "$logText\n$line" },
            )
            busy = false
            statusOk = res.isSuccess
            if (res.isFailure) logText += "\nERROR: ${res.exceptionOrNull()?.message}"
        }
    }

    LaunchedEffect(Unit) {
        val info = RootFlashEngine.inspectRoot()
        rootInfo = info
        hasRoot = info.hasRoot
        lastCheck = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        tools = RootFlashEngine.installedTools()
        if (settings.scanOnOpen) refresh()
    }

    val isoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            ui.isoUri = uri
            ui.isoName = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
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
                    if (ui.step == 0) {
                        IconButton(
                            onClick = { tap(); refresh() },
                            enabled = !busy && !scanning,
                        ) {
                            if (scanning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh drives")
                            }
                        }
                    }
                    IconButton(
                        onClick = { tap(); showSettings = true },
                        enabled = !busy,
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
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
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    StepDots(current = ui.step, total = 4)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (ui.step > 0) {
                            OutlinedButton(
                                onClick = { tap(); ui.step -= 1 },
                                enabled = !busy,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                                modifier = Modifier.height(58.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Back", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        if (ui.step < 3) {
                            val canNext = when (ui.step) {
                                0 -> hasRoot == true && selectedDisk != null
                                else -> true
                            }
                            Button(
                                onClick = { tap(); ui.step += 1 },
                                enabled = canNext && !busy,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                            ) {
                                Text(if (ui.step == 1 && ui.isoUri == null) "Skip (Format Only)" else "Continue", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Button(
                                onClick = {
                                    tap()
                                    if (settings.confirmErase) showConfirm = true else startFlash()
                                },
                                enabled = !busy && selectedDisk != null && hasRoot == true,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Working...", style = MaterialTheme.typography.titleMedium)
                                } else {
                                    Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (ui.isoUri != null) "Format & Flash" else "Format Drive", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { pad ->
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
        ) {
            FlashWizard(
                ui = ui,
                hasRoot = hasRoot,
                disks = disks,
                selectedDisk = selectedDisk,
                scanning = scanning,
                statusOk = statusOk,
                logText = logText,
                onSelectDisk = { selectedDisk = it },
                onRefresh = { refresh() },
                onTap = { tap() },
                onPickIso = { isoPicker.launch(arrayOf("*/*")) },
            )
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.theme == mode,
                                onClick = { tap(); updateSettings(settings.copy(theme = mode)) },
                                label = { Text(mode.label) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Root access", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (hasRoot == true) {
                                "Granted (${rootInfo?.suPath ?: "su"})${lastCheck?.let { " · $it" } ?: ""}"
                            } else {
                                "Not granted — allow su in Magisk / KernelSU"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { tap(); showSettings = false; recheckRoot() },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Recheck Root", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { tap(); showSettings = false }) { Text("Done") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Erase this drive?") },
            text = {
                Text("All files on ${selectedDisk?.model ?: "the USB drive"} (${selectedDisk?.path ?: "-"}) will be erased. This cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = { tap(); showConfirm = false; startFlash() }) {
                    Text("Erase & Start", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { tap(); showConfirm = false }) { Text("Cancel") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (showProgress) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (busy) "Working..." else if (statusOk == true) "Done!" else "Failed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
                    }
                    if (settings.showLog) {
                        Text(
                            logText.ifBlank { "Starting job..." },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            },
            confirmButton = {
                if (!busy) {
                    TextButton(onClick = { tap(); showProgress = false }) { Text("Close") }
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (showRootDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Checking root") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LinearProgressIndicator(
                        progress = { rootStep.toFloat() / ROOT_STEPS.size },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ROOT_STEPS.forEachIndexed { i, label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when {
                                i < rootStep -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                i == rootStep -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                else -> Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outlineVariant)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = if (i <= rootStep) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                if (rootStep >= ROOT_STEPS.size) {
                    TextButton(onClick = { tap(); showRootDialog = false }) { Text("Close") }
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }
}
