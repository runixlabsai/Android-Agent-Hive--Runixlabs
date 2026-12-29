package com.example.omniagent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.omniagent.ui.HiveViewModel
import com.example.omniagent.ui.components.DexLiveTelemetryPane
import com.example.omniagent.ui.components.DisasterRecoveryDialog
import com.example.omniagent.ui.components.GeminiCommandPaletteDialog
import com.example.omniagent.ui.components.HiveTopBar
import com.example.ui.theme.*

@Composable
fun MainHiveScreen(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val daemons by viewModel.daemons.collectAsStateWithLifecycle()
    val hardwareMetrics by viewModel.hardwareMetrics.collectAsStateWithLifecycle()
    val hardwareGovernorState by viewModel.hardwareGovernorState.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val udsChannelMetrics by viewModel.udsChannelMetrics.collectAsStateWithLifecycle()
    val watchdogStatus by viewModel.watchdogStatus.collectAsStateWithLifecycle()
    val geminiState by viewModel.governorState.collectAsStateWithLifecycle()
    val ipcLogs by viewModel.ipcLogs.collectAsStateWithLifecycle()
    val lastDispatchResult by viewModel.lastDispatchResult.collectAsStateWithLifecycle()

    val isCommandPaletteOpen by viewModel.isCommandPaletteOpen.collectAsStateWithLifecycle()
    val isGeminiAnalyzing by viewModel.isGeminiAnalyzing.collectAsStateWithLifecycle()
    val commandPaletteResult by viewModel.commandPaletteResult.collectAsStateWithLifecycle()
    val geminiStreamingPreview by viewModel.geminiStreamingPreview.collectAsStateWithLifecycle()

    val isDisasterRecoveryOpen by viewModel.isDisasterRecoveryOpen.collectAsStateWithLifecycle()
    val localSnapshots by viewModel.localSnapshots.collectAsStateWithLifecycle()
    val isSnapshotBusy by viewModel.isSnapshotBusy.collectAsStateWithLifecycle()
    val lastSnapshotStatus by viewModel.lastSnapshotStatus.collectAsStateWithLifecycle()
    val allMemories by viewModel.allMemories.collectAsStateWithLifecycle()
    val allRecipes by viewModel.allInstructionRecipes.collectAsStateWithLifecycle()
    val allIncidents by viewModel.incidents.collectAsStateWithLifecycle()
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()

    val isDexMultiPaneEnabled by viewModel.isDexMultiPaneEnabled.collectAsStateWithLifecycle()
    val persistedPaneWidth by viewModel.dexPaneWidthDp.collectAsStateWithLifecycle()
    var dexPaneWidthDp by remember(persistedPaneWidth) { mutableStateOf(persistedPaneWidth) }
    val density = LocalDensity.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh real Android RAM/battery/thermal/network telemetry whenever app resumes
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshHardwareGovernor()
    }

    // System & Predictive Back handling for modals and secondary tabs
    BackHandler(enabled = isCommandPaletteOpen || isDisasterRecoveryOpen || selectedTab != 0) {
        when {
            isCommandPaletteOpen -> viewModel.closeCommandPalette()
            isDisasterRecoveryOpen -> viewModel.closeDisasterRecovery()
            selectedTab != 0 -> viewModel.selectTab(0)
        }
    }

    LaunchedEffect(lastDispatchResult) {
        lastDispatchResult?.let { result ->
            val prefix = if (result.isIdempotentHit) "[IDEMPOTENT HIT] " else "[DISPATCHED] "
            snackbarHostState.showSnackbar(
                message = prefix + result.message,
                duration = SnackbarDuration.Short
            )
            viewModel.dismissDispatchResult()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                // Global Samsung DeX hardware keyboard shortcuts
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.isCtrlPressed) {
                    when {
                        keyEvent.key == Key.K -> {
                            if (isCommandPaletteOpen) viewModel.closeCommandPalette() else viewModel.openCommandPalette()
                            true
                        }
                        keyEvent.key == Key.One -> { viewModel.selectTab(0); true }
                        keyEvent.key == Key.Two -> { viewModel.selectTab(1); true }
                        keyEvent.key == Key.Three -> { viewModel.selectTab(2); true }
                        keyEvent.key == Key.Four -> { viewModel.selectTab(3); true }
                        keyEvent.key == Key.Five -> { viewModel.selectTab(4); true }
                        keyEvent.key == Key.R -> { viewModel.refreshHardwareGovernor(); true }
                        keyEvent.isShiftPressed && keyEvent.key == Key.S -> {
                            viewModel.createLocalSnapshotNow(encryptAtRest = true)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        val isWideScreen = maxWidth >= 700.dp // Galaxy Tab S9 / Foldables
        val isDexMultiPaneCapable = maxWidth >= 900.dp // Samsung DeX Widescreen 3-Pane Canvas

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                HiveTopBar(
                    activeDaemonsCount = daemons.count { it.state == com.example.omniagent.data.model.DaemonState.RUNNING },
                    totalDaemons = daemons.size,
                    wakeLockActive = hardwareMetrics.termuxWakeLockActive,
                    isWideDexCapable = isDexMultiPaneCapable,
                    isDexMultiPaneEnabled = isDexMultiPaneEnabled,
                    onOpenCommandPalette = { viewModel.openCommandPalette() },
                    onOpenDisasterRecovery = { viewModel.openDisasterRecovery() },
                    onToggleDexMultiPane = { viewModel.toggleDexMultiPane() }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = HiveSurfaceDark,
                        contentColor = HiveTextPrimary,
                        modifier = Modifier.testTag("hive_bottom_nav"),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { viewModel.selectTab(0) },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                            label = { Text("Hive", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_item_dashboard")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { viewModel.selectTab(1) },
                            icon = { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = "Tasks") },
                            label = { Text("Queue", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_item_queue")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { viewModel.selectTab(2) },
                            icon = { Icon(Icons.Default.Code, contentDescription = "Blueprints") },
                            label = { Text("Deploy", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_item_scripts")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { viewModel.selectTab(3) },
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "Telemetry") },
                            label = { Text("IPC", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_item_ipc")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 4,
                            onClick = { viewModel.selectTab(4) },
                            icon = { Icon(Icons.Default.Extension, contentDescription = "MCP & Gemini Hub") },
                            label = { Text("AI/MCP", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_item_mcp")
                        )
                    }
                }
            },
            containerColor = HiveObsidian
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Pane 1: Expanded Navigation Rail (Galaxy Tab S9 & Samsung DeX)
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = HiveSurfaceDark,
                        contentColor = HiveTextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("hive_nav_rail")
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { viewModel.selectTab(0) },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                            label = { Text("Hive", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            )
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { viewModel.selectTab(1) },
                            icon = { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = "Queue") },
                            label = { Text("Queue", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            )
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { viewModel.selectTab(2) },
                            icon = { Icon(Icons.Default.Code, contentDescription = "Deploy") },
                            label = { Text("Deploy", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            )
                        )
                        NavigationRailItem(
                            selected = selectedTab == 3,
                            onClick = { viewModel.selectTab(3) },
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "IPC") },
                            label = { Text("IPC", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            )
                        )
                        NavigationRailItem(
                            selected = selectedTab == 4,
                            onClick = { viewModel.selectTab(4) },
                            icon = { Icon(Icons.Default.Extension, contentDescription = "MCP & Gemini Hub") },
                            label = { Text("AI/MCP", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = HiveObsidian,
                                selectedTextColor = HiveAmberPrimary,
                                indicatorColor = HiveAmberPrimary,
                                unselectedIconColor = HiveTextSecondary,
                                unselectedTextColor = HiveTextSecondary
                            )
                        )
                    }
                }

                // Pane 2: Active Workspace Screen
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            viewModel = viewModel,
                            onNavigateToTasks = { viewModel.selectTab(1) }
                        )
                        1 -> TaskQueueScreen(viewModel = viewModel)
                        2 -> BaremetalScriptsScreen(viewModel = viewModel)
                        3 -> IpcConsoleScreen(viewModel = viewModel)
                        4 -> QuetzalcoatlMcpScreen(viewModel = viewModel)
                        else -> DashboardScreen(
                            viewModel = viewModel,
                            onNavigateToTasks = { viewModel.selectTab(1) }
                        )
                    }
                }

                // Pane 3: Samsung DeX Adaptive Multi-Pane Live Telemetry & Console Canvas (resizable)
                if (isDexMultiPaneCapable && isDexMultiPaneEnabled) {
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight()
                            .background(HiveObsidian)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = { viewModel.setDexPaneWidthDp(dexPaneWidthDp) },
                                    onHorizontalDrag = { _, dragAmount ->
                                        val deltaDp = with(density) { dragAmount.toDp().value }
                                        dexPaneWidthDp = (dexPaneWidthDp - deltaDp).coerceIn(260f, 520f)
                                    }
                                )
                            }
                            .testTag("dex_pane_resize_handle")
                            .semantics { contentDescription = "Drag to resize telemetry pane" }
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(48.dp)
                                .align(androidx.compose.ui.Alignment.Center)
                                .background(HiveBorder)
                        )
                    }
                    DexLiveTelemetryPane(
                        governorState = hardwareGovernorState,
                        udsMetrics = udsChannelMetrics,
                        watchdogStatus = watchdogStatus,
                        geminiState = geminiState,
                        ipcLogs = ipcLogs,
                        telemetryHistory = telemetryHistory,
                        onProbeUds = { viewModel.probeNativeUdsChannel() },
                        onSweepWatchdog = { viewModel.triggerWatchdogSweepNow() },
                        onOpenCommandPalette = { viewModel.openCommandPalette() },
                        onOpenDisasterRecovery = { viewModel.openDisasterRecovery() },
                        modifier = Modifier.width(dexPaneWidthDp.dp)
                    )
                }
            }
        }

        // Global Gemini Edge Command Palette HUD (Ctrl+K)
        if (isCommandPaletteOpen) {
            GeminiCommandPaletteDialog(
                isAnalyzing = isGeminiAnalyzing,
                result = commandPaletteResult,
                onDismiss = { viewModel.closeCommandPalette() },
                onSubmitPrompt = { viewModel.runCommandPalettePrompt(it) },
                onExecuteAndVerify = { saveToDb -> viewModel.executeCommandPaletteScript(saveToDb) },
                onClearResult = { viewModel.clearCommandPaletteResult() },
                streamingPreview = geminiStreamingPreview
            )
        }

        // Atomic Memory Snapshot & Disaster Recovery Bundle Dialog
        if (isDisasterRecoveryOpen) {
            DisasterRecoveryDialog(
                memoryCount = allMemories.size,
                recipeCount = allRecipes.size,
                incidentCount = allIncidents.size,
                taskCount = allTasks.size,
                scriptCount = viewModel.systemScripts.size,
                snapshots = localSnapshots,
                isBusy = isSnapshotBusy,
                lastStatus = lastSnapshotStatus,
                onDismiss = { viewModel.closeDisasterRecovery() },
                onCreateLocalSnapshot = { encrypt -> viewModel.createLocalSnapshotNow(encryptAtRest = encrypt) },
                onExportToSafUri = { uri, encrypt -> viewModel.exportSnapshotToSafUri(uri, encryptAtRest = encrypt) },
                onImportFromSafUri = { uri -> viewModel.restoreSnapshotFromSafUri(uri) },
                onRestoreLocalSnapshot = { snap -> viewModel.restoreLocalSnapshotFile(snap) }
            )
        }
    }
}
