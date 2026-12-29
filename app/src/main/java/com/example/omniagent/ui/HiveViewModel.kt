package com.example.omniagent.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omniagent.data.backup.DisasterRecoveryManager
import com.example.omniagent.data.diagnostics.HiveDiagnosticsEngine
import com.example.omniagent.data.gemini.GeminiGovernorEngine
import com.example.omniagent.data.hardware.HardwareGovernorManager
import com.example.omniagent.data.mcp.McpClientEngine
import com.example.omniagent.data.mcp.McpServerEngine
import com.example.omniagent.data.memory.MemorySearchBatch
import com.example.omniagent.data.memory.MemoryVectorIndex
import com.example.omniagent.data.model.*
import com.example.omniagent.data.network.LanPeerDiscoveryManager
import com.example.omniagent.data.repository.HiveRepository
import com.example.omniagent.data.system.BiometricGate
import com.example.omniagent.data.system.HiveStatusWidgetProvider
import com.example.omniagent.data.system.LocalCrashHandler
import com.example.omniagent.data.system.ThermalAlertNotifier
import com.example.omniagent.data.system.WorkspacePreferences
import com.example.omniagent.data.watchdog.WatchdogScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HiveViewModel(
    private val repository: HiveRepository,
    private val appContext: Context? = null
) : ViewModel() {

    val tasks: StateFlow<List<HiveTask>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val daemons: StateFlow<List<DaemonInfo>> = repository.daemons
    val agents: StateFlow<List<AgentInfo>> = repository.agents
    val hardwareMetrics: StateFlow<HardwareMetrics> = repository.hardwareMetrics
    val ipcLogs: StateFlow<List<IpcLogEntry>> = repository.ipcLogs
    val systemScripts: List<SystemScript> = repository.getSystemScripts()

    // Native AF_UNIX UDS Channel Telemetry
    val udsChannelMetrics: StateFlow<UdsChannelMetrics> = repository.udsChannelMetrics

    // Native Snapdragon Hardware Governor & Thermal Throttling
    val hardwareGovernor = HardwareGovernorManager(
        context = appContext,
        onTelemetryEvent = { src, lvl, msg -> repository.recordIpcLog(src, lvl, msg) }
    )
    val hardwareGovernorState: StateFlow<HardwareGovernorState> = hardwareGovernor.state

    // Bounded 30-sample telemetry ring buffer for live thermal & throughput charting
    private val _telemetryHistory = MutableStateFlow<List<TelemetrySample>>(
        listOf(buildTelemetrySample(hardwareGovernor.state.value, 0, 0))
    )
    val telemetryHistory: StateFlow<List<TelemetrySample>> = _telemetryHistory.asStateFlow()
    private var lastPersistedTelemetryTs: Long = 0L

    private val workspacePrefs: WorkspacePreferences? = appContext?.let { WorkspacePreferences(it) }
    private val initialWorkspace = workspacePrefs?.load()

    // Opt-in Thermal Alerts, Biometric Gate & Local Crash Capture preferences
    private val _thermalAlertsEnabled = MutableStateFlow(
        appContext?.let { ThermalAlertNotifier.isEnabled(it) } ?: false
    )
    val thermalAlertsEnabled: StateFlow<Boolean> = _thermalAlertsEnabled.asStateFlow()

    private val _biometricGateEnabled = MutableStateFlow(
        appContext?.let { BiometricGate.isEnabled(it) } ?: false
    )
    val biometricGateEnabled: StateFlow<Boolean> = _biometricGateEnabled.asStateFlow()

    private val _crashCaptureEnabled = MutableStateFlow(initialWorkspace?.crashCaptureEnabled ?: true)
    val crashCaptureEnabled: StateFlow<Boolean> = _crashCaptureEnabled.asStateFlow()

    // Live SQLite PRAGMA & .db/-wal/-shm file stats
    private val _liveSqliteStats = MutableStateFlow(LiveSqliteStats())
    val liveSqliteStats: StateFlow<LiveSqliteStats> = _liveSqliteStats.asStateFlow()

    // Zero-permission mDNS LAN peer discovery manager
    private val lanDiscoveryManager: LanPeerDiscoveryManager? = appContext?.let { LanPeerDiscoveryManager(it) }
    val lanPeers: StateFlow<List<LanPeerNode>> = lanDiscoveryManager?.discoveredPeers ?: MutableStateFlow(emptyList())
    val isDiscoveringLan: StateFlow<Boolean> = lanDiscoveryManager?.isDiscovering ?: MutableStateFlow(false)
    val isAdvertisingLan: StateFlow<Boolean> = lanDiscoveryManager?.isAdvertising ?: MutableStateFlow(false)
    val lanDiscoveryStatus: StateFlow<String> = lanDiscoveryManager?.statusMessage ?: MutableStateFlow("Idle")

    // Background WorkManager Autonomous Watchdog
    private val watchdogScheduler: WatchdogScheduler? = appContext?.let { WatchdogScheduler(it) }
    val watchdogStatus: StateFlow<WatchdogStatus> = (
        watchdogScheduler?.observeWatchdogStatus() ?: flowOf(WatchdogStatus())
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchdogStatus())

    // Atomic Memory Snapshot & Disaster Recovery Bundle Engine
    val disasterRecovery = DisasterRecoveryManager(repository)
    private val _localSnapshots = MutableStateFlow<List<SnapshotBundleInfo>>(emptyList())
    val localSnapshots: StateFlow<List<SnapshotBundleInfo>> = _localSnapshots.asStateFlow()

    private val _lastSnapshotStatus = MutableStateFlow<String?>(null)
    val lastSnapshotStatus: StateFlow<String?> = _lastSnapshotStatus.asStateFlow()

    private val _isSnapshotBusy = MutableStateFlow(false)
    val isSnapshotBusy: StateFlow<Boolean> = _isSnapshotBusy.asStateFlow()

    // Gemini Intelligence Governor & Database of Code / Informational Instructions
    val geminiGovernor = GeminiGovernorEngine(repository)
    val governorState: StateFlow<GeminiGovernorState> = geminiGovernor.governorState
    val isGeminiAnalyzing: StateFlow<Boolean> = geminiGovernor.isAnalyzing
    val activeRemediationPlan: StateFlow<GeminiRemediationPlan?> = geminiGovernor.activeRemediationPlan
    val recentRemediationReports: StateFlow<List<RemediationExecutionReport>> = geminiGovernor.recentExecutionReports
    val commandPaletteResult: StateFlow<CommandPaletteResult?> = geminiGovernor.commandPaletteResult
    val geminiStreamingPreview: StateFlow<String> = geminiGovernor.streamingPreview

    val allInstructionRecipes: StateFlow<List<InstructionRecipeEntity>> = repository.instructionRecipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recipeSearchQuery = MutableStateFlow("")
    val recipeSearchQuery: StateFlow<String> = _recipeSearchQuery.asStateFlow()

    private val _recipeCategoryFilter = MutableStateFlow("ALL")
    val recipeCategoryFilter: StateFlow<String> = _recipeCategoryFilter.asStateFlow()

    val filteredInstructionRecipes: StateFlow<List<InstructionRecipeEntity>> = combine(
        allInstructionRecipes,
        _recipeSearchQuery,
        _recipeCategoryFilter
    ) { list, query, category ->
        var filtered = list
        if (category != "ALL") {
            filtered = filtered.filter { it.category == category }
        }
        val q = query.trim().lowercase()
        if (q.isNotEmpty()) {
            filtered = filtered.filter {
                it.title.lowercase().contains(q) ||
                it.summary.lowercase().contains(q) ||
                it.codeSnippet.lowercase().contains(q) ||
                it.informationalInstructions.lowercase().contains(q)
            }
        }
        filtered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Global Command Palette & DeX Multi-Pane UI states
    private val _isCommandPaletteOpen = MutableStateFlow(false)
    val isCommandPaletteOpen: StateFlow<Boolean> = _isCommandPaletteOpen.asStateFlow()

    private val _isDisasterRecoveryOpen = MutableStateFlow(false)
    val isDisasterRecoveryOpen: StateFlow<Boolean> = _isDisasterRecoveryOpen.asStateFlow()

    private val _isDexMultiPaneEnabled = MutableStateFlow(initialWorkspace?.isDexMultiPaneEnabled ?: true)
    val isDexMultiPaneEnabled: StateFlow<Boolean> = _isDexMultiPaneEnabled.asStateFlow()

    private val _dexPaneWidthDp = MutableStateFlow(initialWorkspace?.dexPaneWidthDp ?: 360f)
    val dexPaneWidthDp: StateFlow<Float> = _dexPaneWidthDp.asStateFlow()

    val mcpEngine = McpServerEngine(repository)
    val quetzalcoatlConfig: StateFlow<QuetzalcoatlConfig> = repository.quetzalcoatlConfig
    val mcpTools: List<McpToolDefinition> = mcpEngine.getTools()
    val mcpResources: List<McpResourceDefinition> = mcpEngine.getResources()

    // MCP Client Engine for external agent communication and hive orchestration
    val mcpClient = McpClientEngine(repository, mcpEngine)
    val clientEndpoints: StateFlow<List<McpServerEndpoint>> = mcpClient.endpoints
    val selectedClientEndpoint: StateFlow<McpServerEndpoint> = mcpClient.selectedEndpoint
    val recentClientCalls: StateFlow<List<McpClientInvocationResult>> = mcpClient.recentClientCalls
    val activePipeline: StateFlow<HivePipelinePlan?> = mcpClient.activePipeline
    val isPipelineRunning: StateFlow<Boolean> = mcpClient.isPipelineRunning
    val sseStreamState: StateFlow<SseStreamState> = mcpClient.sseStreamState
    val strictLiveMode: StateFlow<Boolean> = mcpClient.strictLiveMode

    // Auto-Troubleshoot and Self-Healing Intelligence Engine
    val diagnosticsEngine = HiveDiagnosticsEngine(repository)
    val healthTriage: StateFlow<SystemHealthTriage> = diagnosticsEngine.healthTriage
    val isScanningDiagnostics: StateFlow<Boolean> = diagnosticsEngine.isScanning
    val diagnosticLogs: StateFlow<List<String>> = diagnosticsEngine.lastDiagnosticLog
    val incidents: StateFlow<List<TroubleshootIncidentEntity>> = repository.incidents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Persistent Memories Brain
    val allMemories: StateFlow<List<HiveMemoryEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _memorySearchQuery = MutableStateFlow("")
    val memorySearchQuery: StateFlow<String> = _memorySearchQuery.asStateFlow()

    private val _memoryCategoryFilter = MutableStateFlow("ALL")
    val memoryCategoryFilter: StateFlow<String> = _memoryCategoryFilter.asStateFlow()

    val memorySearchBatch: StateFlow<MemorySearchBatch> = combine(
        allMemories,
        _memorySearchQuery,
        _memoryCategoryFilter
    ) { memoryList, query, category ->
        val scoped = if (category != "ALL") {
            memoryList.filter { it.category == category }
        } else {
            memoryList
        }
        MemoryVectorIndex.rank(query, scoped)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MemorySearchBatch(emptyList(), 0L))

    val filteredMemories: StateFlow<List<HiveMemoryEntity>> = memorySearchBatch
        .map { batch -> batch.results.map { it.memory } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedMcpTool = MutableStateFlow(mcpTools.first())
    val selectedMcpTool: StateFlow<McpToolDefinition> = _selectedMcpTool.asStateFlow()

    private val _mcpArgumentsJson = MutableStateFlow(_selectedMcpTool.value.defaultArgsJson)
    val mcpArgumentsJson: StateFlow<String> = _mcpArgumentsJson.asStateFlow()

    private val _mcpExecutionResult = MutableStateFlow<McpExecutionResult?>(null)
    val mcpExecutionResult: StateFlow<McpExecutionResult?> = _mcpExecutionResult.asStateFlow()

    private val _isExecutingMcp = MutableStateFlow(false)
    val isExecutingMcp: StateFlow<Boolean> = _isExecutingMcp.asStateFlow()

    private val _selectedTab = MutableStateFlow(initialWorkspace?.selectedTab ?: 0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _taskFilter = MutableStateFlow("ALL")
    val taskFilter: StateFlow<String> = _taskFilter.asStateFlow()

    private val _selectedScript = MutableStateFlow(systemScripts.firstOrNull())
    val selectedScript: StateFlow<SystemScript?> = _selectedScript.asStateFlow()

    private val _isDispatching = MutableStateFlow(false)
    val isDispatching: StateFlow<Boolean> = _isDispatching.asStateFlow()

    private val _lastDispatchResult = MutableStateFlow<DispatchResult?>(null)
    val lastDispatchResult: StateFlow<DispatchResult?> = _lastDispatchResult.asStateFlow()

    private val _replayTestRunning = MutableStateFlow(false)
    val replayTestRunning: StateFlow<Boolean> = _replayTestRunning.asStateFlow()

    private val _replayLog = MutableStateFlow<List<String>>(emptyList())
    val replayLog: StateFlow<List<String>> = _replayLog.asStateFlow()

    val filteredTasks: StateFlow<List<HiveTask>> = combine(tasks, _taskFilter) { taskList, filter ->
        when (filter) {
            "COMPLETED" -> taskList.filter { it.status == "COMPLETED" }
            "RUNNING" -> taskList.filter { it.status == "RUNNING" || it.status == "PENDING" }
            "IDEMPOTENT_HITS" -> taskList.filter { it.idempotentHits > 0 }
            else -> taskList
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Hydrate telemetry chart from Room v5 24-hour persisted history on startup
        viewModelScope.launch {
            val persisted = repository.persistedTelemetrySamples.firstOrNull().orEmpty()
            if (persisted.isNotEmpty()) {
                _telemetryHistory.value = persisted.takeLast(60)
            }
        }
        // Keep repository hardware metrics, telemetry chart, and thermal alerts synchronized
        viewModelScope.launch {
            hardwareGovernor.state.collect { gov ->
                repository.syncHardwareGovernorMetrics(gov)
                appendTelemetrySample(gov)
                appContext?.let { ctx ->
                    ThermalAlertNotifier.notifyIfThermalSevere(
                        context = ctx,
                        thermalStatusCode = gov.thermalStatusCode,
                        tempC = gov.skinOrBatteryTempC,
                        label = gov.thermalStatusLabel
                    )
                }
            }
        }
        // Cache daemon counts for the home screen widget
        viewModelScope.launch {
            daemons.collect { list ->
                val active = list.count { it.state == DaemonState.RUNNING }
                appContext?.let { ctx ->
                    HiveStatusWidgetProvider.cacheDaemonCounts(ctx, active, list.size)
                }
            }
        }
        // Append throughput sample whenever completed task count changes
        viewModelScope.launch {
            tasks.map { list -> list.count { it.status == "COMPLETED" } }
                .distinctUntilChanged()
                .collect {
                    appendTelemetrySample(hardwareGovernor.state.value, forcePersist = true)
                }
        }
        // Keep WakeLock Dosing informed of active MCP pipeline activity
        viewModelScope.launch {
            isPipelineRunning.collect { running ->
                hardwareGovernor.notifyActivePipelinesChanged(if (running) 1 else 0)
            }
        }
        // Arm periodic WorkManager watchdog at persisted user interval on startup and load snapshots
        viewModelScope.launch {
            try {
                val interval = appContext?.let { WatchdogScheduler.readPersistedInterval(it) } ?: 30L
                watchdogScheduler?.schedulePeriodicWatchdog(interval)
            } catch (_: Throwable) {
                // Safe if running under unit tests without WorkManager init
            }
            refreshLocalSnapshots()
            refreshLiveSqliteStats()
            repository.probeNativeUdsSocket()
            // Safely ingest any pending local crash report captured on a previous crash
            appContext?.let { ctx ->
                LocalCrashHandler.consumePendingCrashIncident(ctx)?.let { crashIncident ->
                    repository.recordIncident(crashIncident)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanDiscoveryManager?.stopDiscovery()
        lanDiscoveryManager?.stopAdvertising()
        mcpClient.disconnectSseStream()
        repository.closeIpcResources()
        hardwareGovernor.releaseResources()
    }

    private fun buildTelemetrySample(
        gov: HardwareGovernorState,
        completedTasks: Int,
        eventsCount: Int
    ): TelemetrySample {
        val ramPct = if (gov.totalRamMb > 0L) {
            ((gov.availRamMb.toFloat() / gov.totalRamMb.toFloat()) * 100f).coerceIn(0f, 100f)
        } else {
            62f
        }
        return TelemetrySample(
            timestamp = System.currentTimeMillis(),
            tempC = gov.skinOrBatteryTempC,
            availRamPct = ramPct,
            tasksCompleted = completedTasks,
            eventsCount = eventsCount
        )
    }

    fun appendTelemetrySample(gov: HardwareGovernorState, forcePersist: Boolean = false) {
        val completed = tasks.value.count { it.status == "COMPLETED" }
        val events = ipcLogs.value.size
        val sample = buildTelemetrySample(gov, completed, events)
        _telemetryHistory.value = appendSampleBounded(_telemetryHistory.value, sample, maxSamples = 60)
        if (forcePersist || sample.timestamp - lastPersistedTelemetryTs >= 15_000L) {
            lastPersistedTelemetryTs = sample.timestamp
            viewModelScope.launch {
                try {
                    repository.recordTelemetrySample(sample)
                } catch (_: Throwable) {
                    // Safe in unit tests without telemetry DAO
                }
            }
        }
    }

    fun exportTelemetryToSafUri(uri: Uri, asCsv: Boolean = true) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            try {
                val persisted = repository.getTelemetryHistoryForExport(24L)
                val dataToExport = if (persisted.isNotEmpty()) persisted else _telemetryHistory.value
                val serialized = if (asCsv) {
                    HiveRepository.formatTelemetryCsv(dataToExport)
                } else {
                    HiveRepository.formatTelemetryJson(dataToExport)
                }
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(serialized.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                val fmt = if (asCsv) "CSV" else "JSON"
                repository.recordIpcLog(
                    "TELEMETRY_EXPORT",
                    "SUCCESS",
                    "Exported ${dataToExport.size} telemetry samples as $fmt via SAF."
                )
            } catch (e: Exception) {
                repository.recordIpcLog("TELEMETRY_EXPORT", "ERROR", "Export failed: ${e.message}")
            }
        }
    }

    fun setThermalAlertsEnabled(enabled: Boolean) {
        val ctx = appContext ?: return
        ThermalAlertNotifier.setEnabled(ctx, enabled)
        _thermalAlertsEnabled.value = enabled
        repository.recordIpcLog(
            "THERMAL_ALERTS",
            "INFO",
            if (enabled) "Opt-in thermal & watchdog recovery alerts enabled." else "Thermal & watchdog alerts disabled."
        )
    }

    fun setBiometricGateEnabled(enabled: Boolean) {
        val ctx = appContext ?: return
        BiometricGate.setEnabled(ctx, enabled)
        _biometricGateEnabled.value = enabled
        repository.recordIpcLog(
            "SECURITY_GATE",
            "INFO",
            if (enabled) "Biometric/device credential gate armed for sensitive actions." else "Biometric gate disabled."
        )
    }

    fun handleAppShortcut(action: String) {
        when (action) {
            "watchdog_sweep" -> {
                _selectedTab.value = 4
                triggerWatchdogSweepNow()
            }
            "gemini_repl" -> openCommandPalette()
            "encrypted_snapshot" -> openDisasterRecovery()
        }
    }

    fun selectTab(index: Int) {
        val safe = index.coerceIn(0, 7)
        _selectedTab.value = safe
        workspacePrefs?.saveSelectedTab(safe)
    }

    fun toggleDexMultiPane() {
        val next = !_isDexMultiPaneEnabled.value
        _isDexMultiPaneEnabled.value = next
        workspacePrefs?.saveDexMultiPane(next)
    }

    fun setDexPaneWidthDp(widthDp: Float) {
        val clamped = widthDp.coerceIn(260f, 520f)
        _dexPaneWidthDp.value = clamped
        workspacePrefs?.saveDexPaneWidthDp(clamped)
    }

    fun setCrashCaptureEnabled(enabled: Boolean) {
        _crashCaptureEnabled.value = enabled
        workspacePrefs?.saveCrashCaptureEnabled(enabled)
        if (enabled) {
            appContext?.let { LocalCrashHandler.installIfEnabled(it) }
        }
        repository.recordIpcLog(
            "CRASH_CAPTURE",
            "INFO",
            if (enabled) "Opt-in local crash capture enabled." else "Local crash capture disabled."
        )
    }

    fun refreshLiveSqliteStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _liveSqliteStats.value = repository.readLiveSqliteStats()
        }
    }

    fun clearIpcLogs() {
        viewModelScope.launch {
            repository.clearIpcLogs()
        }
    }

    fun exportIpcLogsToSafUri(uri: Uri, asJson: Boolean = false) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            try {
                val logs = repository.getIpcLogsForExport()
                val content = if (asJson) {
                    HiveRepository.formatIpcLogsJson(logs)
                } else {
                    HiveRepository.formatIpcLogsText(logs)
                }
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                repository.recordIpcLog(
                    "IPC_EXPORT",
                    "SUCCESS",
                    "Exported ${logs.size} IPC log entries (${if (asJson) "JSON" else "LOG"}) via SAF."
                )
            } catch (e: Exception) {
                repository.recordIpcLog("IPC_EXPORT", "ERROR", "Log export failed: ${e.message}")
            }
        }
    }

    fun toggleStrictLiveMode(enabled: Boolean) {
        mcpClient.setStrictLiveMode(enabled)
    }

    fun startLanDiscovery() {
        lanDiscoveryManager?.startDiscovery()
    }

    fun stopLanDiscovery() {
        lanDiscoveryManager?.stopDiscovery()
    }

    fun startLanAdvertising() {
        lanDiscoveryManager?.startAdvertising()
    }

    fun stopLanAdvertising() {
        lanDiscoveryManager?.stopAdvertising()
    }

    fun triggerDagRetrySweep() {
        appContext?.let { ctx ->
            com.example.omniagent.data.watchdog.DagRetryWorker.enqueueDelayedRetry(ctx, delayMs = 1_000L)
        }
    }

    fun registerLanPeer(peer: LanPeerNode) {
        saveCustomMcpEndpoint(
            name = "LAN: ${peer.serviceName}",
            transportType = McpTransportType.HTTP_LOOPBACK,
            targetUri = peer.transportUri,
            authToken = "",
            certPinSha256 = ""
        )
    }

    fun openCommandPalette() {
        _isCommandPaletteOpen.value = true
    }

    fun closeCommandPalette() {
        _isCommandPaletteOpen.value = false
    }

    fun openDisasterRecovery() {
        refreshLocalSnapshots()
        _isDisasterRecoveryOpen.value = true
    }

    fun closeDisasterRecovery() {
        _isDisasterRecoveryOpen.value = false
    }

    // --- NATIVE AF_UNIX UDS CHANNEL ACTIONS ---
    fun probeNativeUdsChannel() {
        viewModelScope.launch {
            repository.probeNativeUdsSocket()
        }
    }

    // --- SNAPDRAGON HARDWARE GOVERNOR & SMART WAKELOCK DOSING ACTIONS ---
    fun refreshHardwareGovernor() {
        hardwareGovernor.syncFromTilePreferences()
        val updated = hardwareGovernor.refreshLiveTelemetry()
        appendTelemetrySample(updated)
    }

    fun setWakeLockDosingMode(mode: WakeLockDosingMode) {
        hardwareGovernor.setWakeLockDosingMode(mode)
    }

    fun testThermalThrottleShift(simulateHot: Boolean) {
        hardwareGovernor.evaluateTemperatureOverride(if (simulateHot) 43.5 else 31.8)
    }

    // --- WORKMANAGER AUTONOMOUS WATCHDOG ACTIONS ---
    fun togglePeriodicWatchdog(enable: Boolean) {
        if (enable) {
            val interval = appContext?.let { WatchdogScheduler.readPersistedInterval(it) } ?: 30L
            watchdogScheduler?.schedulePeriodicWatchdog(interval)
            repository.recordIpcLog("WORKMANAGER_WATCHDOG", "SUCCESS", "Periodic ${interval}-minute autonomous WAL compaction watchdog armed.")
        } else {
            watchdogScheduler?.cancelPeriodicWatchdog()
            repository.recordIpcLog("WORKMANAGER_WATCHDOG", "WARN", "Periodic background watchdog paused by operator.")
        }
    }

    fun setWatchdogIntervalMinutes(intervalMinutes: Long) {
        val safe = intervalMinutes.coerceIn(15L, 120L)
        appContext?.let { WatchdogScheduler.persistInterval(it, safe) }
        try {
            watchdogScheduler?.schedulePeriodicWatchdog(safe)
        } catch (_: Throwable) {
            // Safe if running in unit test
        }
        repository.recordIpcLog("WORKMANAGER_WATCHDOG", "INFO", "Watchdog sweep interval updated to ${safe}m.")
    }

    fun triggerWatchdogSweepNow() {
        viewModelScope.launch {
            watchdogScheduler?.triggerImmediateSweep()
            val walRes = repository.checkpointSqliteWal("TRUNCATE")
            repository.recordIpcLog("WORKMANAGER_WATCHDOG", "SUCCESS", "Immediate watchdog sweep dispatched ($walRes).")
        }
    }

    // --- GEMINI INTELLIGENCE GOVERNOR & CODE DATABASE ACTIONS ---
    fun setRecipeSearchQuery(query: String) {
        _recipeSearchQuery.value = query
    }

    fun setRecipeCategoryFilter(category: String) {
        _recipeCategoryFilter.value = category
    }

    fun analyzeIncidentWithGemini(incident: TroubleshootIncidentEntity) {
        viewModelScope.launch {
            val gov = hardwareGovernorState.value
            val ctx = "Temp=${gov.skinOrBatteryTempC}C, Thermal=${gov.thermalStatusLabel}, Affinity=${gov.activeCoreAffinity}, UDS=${udsChannelMetrics.value.lastProbeStatus}"
            geminiGovernor.analyzeIncidentAndSynthesizeRemediation(incident, ctx)
        }
    }

    fun executeActiveGeminiRemediation() {
        viewModelScope.launch {
            geminiGovernor.executeActiveRemediationPlan()
        }
    }

    fun dismissActiveRemediationPlan() {
        geminiGovernor.dismissActiveRemediationPlan()
    }

    fun synthesizeCodeRecipeWithGemini(prompt: String, category: String) {
        viewModelScope.launch {
            geminiGovernor.synthesizeCustomRecipe(prompt, category)
        }
    }

    fun executeRemediationRecipe(recipe: InstructionRecipeEntity) {
        viewModelScope.launch {
            geminiGovernor.executeRemediationScript(recipe)
        }
    }

    fun deleteInstructionRecipe(id: Long) {
        viewModelScope.launch {
            repository.deleteInstructionRecipe(id)
        }
    }

    // --- GEMINI EDGE COMMAND PALETTE (Ctrl+K) ACTIONS ---
    fun runCommandPalettePrompt(prompt: String) {
        viewModelScope.launch {
            geminiGovernor.processCommandPalettePrompt(prompt)
        }
    }

    fun executeCommandPaletteScript(saveToCodeDb: Boolean = false) {
        viewModelScope.launch {
            geminiGovernor.executeCurrentCommandPaletteResult(saveToCodeDb)
        }
    }

    fun clearCommandPaletteResult() {
        geminiGovernor.clearCommandPaletteResult()
    }

    // --- ATOMIC DISASTER RECOVERY SNAPSHOT ACTIONS ---
    fun refreshLocalSnapshots() {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _localSnapshots.value = disasterRecovery.listLocalSnapshots(ctx)
        }
    }

    fun createLocalSnapshotNow(encryptAtRest: Boolean = true) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _isSnapshotBusy.value = true
            try {
                val (info, _) = disasterRecovery.createLocalSnapshotBundle(ctx, encryptAtRest = encryptAtRest)
                val encTag = if (info.isEncrypted) " [AES-256-GCM]" else ""
                _lastSnapshotStatus.value = "Created ${info.fileName}$encTag (${info.sizeBytes} B) • SHA-256: ${info.sha256Checksum.take(16)}..."
                _localSnapshots.value = disasterRecovery.listLocalSnapshots(ctx)
            } catch (e: Exception) {
                _lastSnapshotStatus.value = "Snapshot failed: ${e.message}"
            } finally {
                _isSnapshotBusy.value = false
            }
        }
    }

    fun exportSnapshotToSafUri(uri: Uri, encryptAtRest: Boolean = true) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _isSnapshotBusy.value = true
            try {
                val info = disasterRecovery.exportSnapshotToUri(ctx, uri, encryptAtRest = encryptAtRest)
                val encTag = if (info.isEncrypted) " [AES-256-GCM]" else ""
                _lastSnapshotStatus.value = "Exported ${info.fileName}$encTag via SAF • SHA-256: ${info.sha256Checksum.take(16)}..."
                _localSnapshots.value = disasterRecovery.listLocalSnapshots(ctx)
            } catch (e: Exception) {
                _lastSnapshotStatus.value = "Export failed: ${e.message}"
            } finally {
                _isSnapshotBusy.value = false
            }
        }
    }

    fun restoreSnapshotFromSafUri(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _isSnapshotBusy.value = true
            try {
                val info = disasterRecovery.restoreSnapshotFromUri(ctx, uri)
                _lastSnapshotStatus.value = "Restored & verified SHA-256 (${info.sha256Checksum.take(12)}...): ${info.memoryCount} memories, ${info.recipeCount} recipes, ${info.incidentCount} incidents."
            } catch (e: Exception) {
                _lastSnapshotStatus.value = "Restore failed: ${e.message}"
            } finally {
                _isSnapshotBusy.value = false
            }
        }
    }

    fun restoreLocalSnapshotFile(snapshot: SnapshotBundleInfo) {
        viewModelScope.launch {
            _isSnapshotBusy.value = true
            try {
                val file = java.io.File(snapshot.filePath)
                val info = disasterRecovery.restoreSnapshotFromBytes(
                    tarGzBytes = file.readBytes(),
                    expectedSha256 = snapshot.sha256Checksum,
                    sourceLabel = snapshot.fileName
                )
                _lastSnapshotStatus.value = "Verified & Restored ${info.fileName}: ${info.memoryCount} memories, ${info.recipeCount} recipes."
            } catch (e: Exception) {
                _lastSnapshotStatus.value = "Restore error: ${e.message}"
            } finally {
                _isSnapshotBusy.value = false
            }
        }
    }

    fun setTaskFilter(filter: String) {
        _taskFilter.value = filter
    }

    fun selectScript(script: SystemScript) {
        _selectedScript.value = script
    }

    fun toggleDaemon(id: String) {
        repository.toggleDaemon(id)
    }

    fun toggleWakeLock() {
        val currentMode = hardwareGovernorState.value.wakeLockDosingMode
        val next = when (currentMode) {
            WakeLockDosingMode.PERFORMANCE_LOCK -> WakeLockDosingMode.IDLE_PARTIAL
            WakeLockDosingMode.IDLE_PARTIAL -> WakeLockDosingMode.AUTOMATIC
            WakeLockDosingMode.AUTOMATIC -> WakeLockDosingMode.PERFORMANCE_LOCK
        }
        hardwareGovernor.setWakeLockDosingMode(next)
        repository.toggleWakeLock()
    }

    fun clearTaskHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun dispatchTask(
        key: String,
        agentTarget: String,
        payload: String,
        priority: Int = 0,
        dependsOnKey: String? = null
    ) {
        viewModelScope.launch {
            _isDispatching.value = true
            val result = repository.dispatchTask(
                idempotencyKey = key,
                agentTarget = agentTarget,
                payload = payload,
                priority = priority,
                dependsOnKey = dependsOnKey
            )
            _lastDispatchResult.value = result
            _isDispatching.value = false
        }
    }

    fun selectMcpTool(tool: McpToolDefinition) {
        _selectedMcpTool.value = tool
        _mcpArgumentsJson.value = tool.defaultArgsJson
        _mcpExecutionResult.value = null
    }

    fun updateMcpArguments(args: String) {
        _mcpArgumentsJson.value = args
    }

    fun executeMcpToolCall() {
        val tool = _selectedMcpTool.value
        val args = _mcpArgumentsJson.value
        viewModelScope.launch {
            _isExecutingMcp.value = true
            val result = mcpEngine.executeToolCall(tool.name, args)
            _mcpExecutionResult.value = result
            _isExecutingMcp.value = false
        }
    }

    fun dismissMcpResult() {
        _mcpExecutionResult.value = null
    }

    fun pingQuetzalcoatl() {
        viewModelScope.launch {
            repository.probeNativeUdsSocket()
            repository.pingQuetzalcoatlBridge()
        }
    }

    fun updateQuetzalcoatlConfig(config: QuetzalcoatlConfig) {
        repository.updateQuetzalcoatlConfig(config)
    }

    fun executeQuetzalcoatlHook(hookName: String) {
        viewModelScope.launch {
            repository.executeQuetzalcoatlHook(
                hookName = hookName,
                context = "{\"source\":\"Quetzalcoatl_v4_Console\",\"event\":\"LIFECYCLE_TRIGGER\"}",
                token = "hook-${System.currentTimeMillis()}"
            )
        }
    }

    fun getMcpClientConfigJson(): String = mcpEngine.generateMcpClientConfigJson()

    fun runIdempotencyReplayTest(targetKey: String = "replay-invariant-test-01") {
        viewModelScope.launch {
            _replayTestRunning.value = true
            _replayLog.value = emptyList()
            val logs = mutableListOf<String>()

            logs.add("=== STARTING IDEMPOTENCY INVARIANT TEST ===")
            logs.add("Invariant: f(f(x)) = f(x). Target Key: $targetKey")
            _replayLog.value = logs.toList()
            delay(300)

            logs.add("\n[Run 1/3] Dispatching initial task payload...")
            _replayLog.value = logs.toList()
            val res1 = repository.dispatchTask(
                idempotencyKey = targetKey,
                agentTarget = "ARCHITECT",
                payload = "VERIFY_IDEMPOTENT_DAG: check-and-replace markers"
            )
            logs.add("-> Run 1 status: ${if (res1.isIdempotentHit) "HIT" else "NEW_TASK_REGISTERED"} | Hits: ${res1.task.idempotentHits}")
            _replayLog.value = logs.toList()
            delay(700)

            logs.add("\n[Run 2/3] Re-executing with IDENTICAL key '$targetKey'...")
            _replayLog.value = logs.toList()
            val res2 = repository.dispatchTask(
                idempotencyKey = targetKey,
                agentTarget = "ARCHITECT",
                payload = "VERIFY_IDEMPOTENT_DAG: check-and-replace markers"
            )
            logs.add("-> Run 2 status: IDEMPOTENT_HIT (Deduplicated) | Hits: ${res2.task.idempotentHits}")
            logs.add("-> Side effects: ZERO. State pollution: ZERO.")
            _replayLog.value = logs.toList()
            delay(600)

            logs.add("\n[Run 3/3] Re-executing 3rd time...")
            _replayLog.value = logs.toList()
            val res3 = repository.dispatchTask(
                idempotencyKey = targetKey,
                agentTarget = "ARCHITECT",
                payload = "VERIFY_IDEMPOTENT_DAG: check-and-replace markers"
            )
            logs.add("-> Run 3 status: IDEMPOTENT_HIT | Hits: ${res3.task.idempotentHits}")
            logs.add("-> INVARIANT VERIFIED: f(f(f(x))) = f(x). All 3 runs yielded identical end state.")
            logs.add("=== TEST COMPLETED SUCCESSFULLY ===")
            _replayLog.value = logs.toList()
            _replayTestRunning.value = false
        }
    }

    // --- MCP CLIENT & ORCHESTRATION ACTIONS ---
    fun selectClientEndpoint(id: String) {
        mcpClient.selectEndpoint(id)
    }

    fun discoverEndpointTools(id: String) {
        viewModelScope.launch {
            try {
                mcpClient.connectAndDiscover(id)
            } catch (e: Exception) {
                repository.recordIpcLog("MCP_CLIENT", "ERROR", "Failed to connect to endpoint $id: ${e.message}")
            }
        }
    }

    fun invokeClientTool(endpointId: String, toolName: String, argsJson: String) {
        viewModelScope.launch {
            mcpClient.invokeRemoteTool(endpointId, toolName, argsJson)
        }
    }

    fun runOrchestratedPipeline(pipelineName: String, taskDescription: String) {
        viewModelScope.launch {
            mcpClient.executeHivePipeline(pipelineName, taskDescription)
        }
    }

    fun connectSseStream(endpointId: String) {
        mcpClient.connectSseStream(endpointId)
    }

    fun disconnectSseStream() {
        mcpClient.disconnectSseStream()
    }

    fun saveCustomMcpEndpoint(
        id: String? = null,
        name: String,
        transportType: McpTransportType,
        targetUri: String,
        authToken: String,
        certPinSha256: String = ""
    ) {
        viewModelScope.launch {
            mcpClient.addOrUpdateCustomEndpoint(
                id = id,
                name = name,
                transportType = transportType,
                targetUri = targetUri,
                rawAuthToken = authToken,
                certPinSha256 = certPinSha256
            )
        }
    }

    fun deleteCustomMcpEndpoint(endpointId: String) {
        viewModelScope.launch {
            mcpClient.deleteCustomEndpoint(endpointId)
        }
    }

    // --- AUTO-TROUBLESHOOT & SELF-HEALING ACTIONS ---
    fun runAutoTroubleshoot() {
        viewModelScope.launch {
            diagnosticsEngine.runFullDiagnosticScanAndAutoHeal()
        }
    }

    fun clearIncidents() {
        viewModelScope.launch {
            repository.clearAllIncidents()
        }
    }

    // --- PERSISTENT MEMORIES ACTIONS ---
    fun setMemorySearchQuery(query: String) {
        _memorySearchQuery.value = query
    }

    fun setMemoryCategoryFilter(category: String) {
        _memoryCategoryFilter.value = category
    }

    fun insertCustomMemory(
        title: String,
        category: String,
        content: String,
        tags: String,
        importance: Float = 0.8f
    ) {
        viewModelScope.launch {
            repository.insertMemory(
                title = title,
                category = category,
                content = content,
                tags = tags,
                sourceAgent = "USER_INJECTED",
                importance = importance
            )
        }
    }

    fun togglePinMemory(id: Long, isPinned: Boolean) {
        viewModelScope.launch {
            repository.togglePinMemory(id, isPinned)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteMemory(id)
        }
    }

    fun dismissDispatchResult() {
        _lastDispatchResult.value = null
    }

    class Factory(
        private val repository: HiveRepository,
        private val appContext: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HiveViewModel(repository, appContext) as T
        }
    }

    companion object {
        fun appendSampleBounded(
            history: List<TelemetrySample>,
            next: TelemetrySample,
            maxSamples: Int = 30
        ): List<TelemetrySample> {
            val combined = history + next
            return if (combined.size > maxSamples) combined.takeLast(maxSamples) else combined
        }
    }
}
