package io.novausb.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaUsbApp(
    onThemeChange: (ThemeMode) -> Unit = {},
    onHighRefreshChange: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current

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

    val pagerState = rememberPagerState(pageCount = { 3 })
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
            delay(280)
            rootStep = 1
            val info = RootFlashEngine.inspectRoot()
            delay(280)
            rootStep = 2
            delay(320)
            rootStep = 3
            val found = RootFlashEngine.installedTools()
            delay(240)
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
                    if (pagerState.currentPage == 0 && ui.step == 0) {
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
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (pagerState.currentPage == 0) {
                        StepDots(current = ui.step, total = 4)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (ui.step > 0) {
                                OutlinedButton(
                                    onClick = { tap(); ui.step -= 1 },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.height(54.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Back")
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
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp),
                                ) {
                                    Text(if (ui.step == 1 && ui.isoUri == null) "Skip (Format Only)" else "Continue", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Button(
                                    onClick = {
                                        tap()
                                        if (settings.confirmErase) showConfirm = true else startFlash()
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
                                        Text(if (ui.isoUri != null) "Format & Flash" else "Format Drive", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (pagerState.currentPage == 1) "Swipe left for Settings" else "Swipe right for Flash",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BottomTabs(
                        current = pagerState.currentPage,
                        onSelect = { index ->
                            tap()
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                    )
                }
            }
        },
    ) { pad ->
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !busy,
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
        ) { page ->
            when (page) {
                0 -> FlashWizard(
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

                1 -> RootPage(
                    rootInfo = rootInfo,
                    tools = tools,
                    lastCheck = lastCheck,
                    onRecheck = { recheckRoot() },
                    onTap = { tap() },
                )

                2 -> SettingsPage(
                    settings = settings,
                    onUpdate = { updateSettings(it) },
                    onTap = { tap() },
                    onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
                )
            }
        }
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
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
