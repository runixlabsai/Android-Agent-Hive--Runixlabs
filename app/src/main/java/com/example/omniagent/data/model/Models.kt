package com.example.omniagent.data.model

enum class DaemonState {
    RUNNING,
    STOPPED,
    SUPERVISED_FATAL,
    DEGRADED
}

data class DaemonInfo(
    val id: String,
    val name: String,
    val binaryPath: String,
    val runitServiceDir: String,
    val state: DaemonState,
    val pid: Int,
    val uptimeSeconds: Long,
    val memoryMb: Double,
    val cpuPercent: Double,
    val ipcEndpoint: String,
    val wakeLockHeld: Boolean,
    val lastHeartbeat: Long = System.currentTimeMillis()
)

data class AgentInfo(
    val id: String,
    val name: String,
    val role: String,
    val modelTarget: String,
    val status: String, // IDLE, EXECUTING, EVALUATING, OFFLINE
    val tasksCompleted: Int,
    val activeTaskKey: String? = null
)

data class HardwareMetrics(
    val deviceModel: String = "Samsung Galaxy Tab S9 (SM-X710)",
    val soc: String = "Snapdragon 8 Gen 2 (SM8550-AB, ARM64-v8.2a)",
    val isDexMode: Boolean = true,
    val cpuGovernor: String = "walt/schedutil",
    val primeCoreGhz: Double = 3.36,
    val perfCoreGhz: Double = 2.80,
    val efficiencyCoreGhz: Double = 2.02,
    val batteryPercent: Int = 92,
    val batteryTempC: Double = 31.4,
    val isCharging: Boolean = true,
    val termuxWakeLockActive: Boolean = true,
    val sqliteWalMmapSize: Long = 268435456L, // 256MB
    val sqliteJournalMode: String = "WAL"
)

data class SystemScript(
    val id: String,
    val title: String,
    val targetPath: String,
    val description: String,
    val language: String,
    val content: String,
    val idempotencySignature: String
)

data class IpcLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val source: String,
    val level: String, // INFO, WARN, ERROR, SUCCESS
    val message: String,
    val idempotencyKey: String? = null
)

data class DispatchResult(
    val task: HiveTask,
    val isIdempotentHit: Boolean,
    val message: String
)

data class QuetzalcoatlConfig(
    val extensionMode: String = "MCP_TOOL_PROVIDER", // MCP_TOOL_PROVIDER, AUTONOMOUS_EDGE, HYBRID_IPC
    val endpointSocket: String = "${'$'}PREFIX/var/run/quetzalcoatl_v4.sock",
    val loopbackPort: Int = 8765,
    val idempotencySalt: String = "qz4-idemp-sec-8f92",
    val isBridgeConnected: Boolean = true,
    val lastPingLatencyMs: Double = 1.2,
    val registeredHooks: List<String> = listOf(
        "PRE_EXEC_IDEMPOTENCY_CHECK",
        "POST_EXEC_STATE_EMIT",
        "HEARTBEAT_SYNC",
        "MCP_JSONRPC_DISPATCH"
    )
) {
    val loopbackUrl: String get() = "http://127.0.0.1:$loopbackPort"
}

data class McpToolDefinition(
    val name: String,
    val description: String,
    val category: String,
    val inputSchema: String,
    val defaultArgsJson: String
)

data class McpResourceDefinition(
    val uri: String,
    val name: String,
    val description: String,
    val mimeType: String
)

data class McpExecutionResult(
    val toolName: String,
    val requestJson: String,
    val responseJson: String,
    val isError: Boolean = false,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

enum class McpTransportType {
    UNIX_DOMAIN_SOCKET,
    HTTP_LOOPBACK,
    HTTP_SSE,
    IN_PROCESS_HIVE
}

data class McpServerEndpoint(
    val id: String,
    val name: String,
    val transportType: McpTransportType,
    val targetUri: String,
    val isConnected: Boolean = false,
    val serverName: String = "",
    val serverVersion: String = "",
    val protocolVersion: String = "2024-11-05",
    val pingLatencyMs: Double = 0.0,
    val discoveredTools: List<McpToolDefinition> = emptyList(),
    val discoveredResources: List<McpResourceDefinition> = emptyList(),
    val lastSyncTimestamp: Long = 0L,
    val isCustom: Boolean = false,
    val hasAuthToken: Boolean = false,
    val certPinSha256: String = ""
)

data class McpClientInvocationResult(
    val endpointId: String,
    val endpointName: String,
    val toolName: String,
    val argumentsJson: String,
    val responseContent: String,
    val isError: Boolean = false,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val transportSource: String = "IN_PROCESS" // LIVE_AF_UNIX, LIVE_HTTP, IN_PROCESS, BRIDGE_STANDBY, LIVE_ERROR
)

data class HivePipelineStep(
    val stepIndex: Int,
    val title: String,
    val targetEndpointId: String,
    val toolName: String,
    val argumentsTemplate: String,
    val status: String = "PENDING", // PENDING, RUNNING, COMPLETED, FAILED
    val output: String = "",
    val latencyMs: Long = 0L
)

data class HivePipelinePlan(
    val pipelineId: String,
    val name: String,
    val description: String,
    val steps: List<HivePipelineStep>,
    val status: String = "IDLE", // IDLE, RUNNING, COMPLETED, FAILED
    val currentStepIndex: Int = 0,
    val completedAt: Long? = null
)

data class SystemHealthTriage(
    val overallScore: Int = 98, // 0 to 100
    val overallStatus: String = "OPTIMAL", // OPTIMAL, WARNING, DEGRADED, CRITICAL
    val activeIncidentsCount: Int = 0,
    val totalRemediatedCount: Int = 0,
    val udsSocketStatus: String = "ACTIVE", // ACTIVE, STALE, DISCONNECTED
    val sqliteWalStatus: String = "CLEAN", // CLEAN, CHECKPOINT_NEEDED, RECOVERING
    val thermalStatus: String = "NOMINAL", // NOMINAL, ELEVATED, THROTTLED
    val wakeLockStatus: String = "HELD", // HELD, RELEASED, DENIED
    val daemonsHealthStatus: String = "ALL_SUPERVISED", // ALL_SUPERVISED, DEGRADED, ERROR
    val lastScanTimestamp: Long = System.currentTimeMillis(),
    val diagnosticSummary: String = "All 6 bare-metal subsystems verified within nominal thresholds."
)

enum class WakeLockDosingMode {
    AUTOMATIC,
    PERFORMANCE_LOCK,
    IDLE_PARTIAL
}

data class UdsChannelMetrics(
    val socketPath: String = "/data/data/com.termux/files/usr/var/run/quetzalcoatl_v4.sock",
    val abstractNamespace: String = "android_agent_hive_runixlabs_qz4",
    val activeTransport: String = "AF_UNIX_LOCAL_SOCKET",
    val isNativeSocketBound: Boolean = false,
    val lastProbeMicros: Long = 0L,
    val totalFramesTransferred: Long = 0L,
    val totalBytesTransferred: Long = 0L,
    val socketPermissions: String = "0600 (rw-------)",
    val lastProbeStatus: String = "STANDBY",
    val lastProbeTimestamp: Long = System.currentTimeMillis()
)

data class HardwareGovernorState(
    val thermalStatusCode: Int = 0, // PowerManager.THERMAL_STATUS_NONE = 0
    val thermalStatusLabel: String = "NONE (NOMINAL)",
    val thermalHeadroom: Float = 0.15f,
    val skinOrBatteryTempC: Double = 31.4,
    val batteryPercent: Int = 92,
    val isCharging: Boolean = true,
    val isPowerSaveMode: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val availRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val isLowMemory: Boolean = false,
    val networkTransport: String = "UNKNOWN",
    val activeCoreAffinity: String = "Core 7 (Cortex-X3 Prime @ 3.36 GHz)",
    val isThrottledToEfficiency: Boolean = false,
    val pollingIntervalMs: Long = 2000L,
    val wakeLockDosingMode: WakeLockDosingMode = WakeLockDosingMode.AUTOMATIC,
    val isNativeWakeLockHeld: Boolean = false,
    val activePipelinesCount: Int = 0,
    val lastUpdatedTimestamp: Long = System.currentTimeMillis()
)

data class WatchdogStatus(
    val isScheduled: Boolean = false,
    val intervalMinutes: Long = 30L,
    val workState: String = "ENQUEUED",
    val lastSweepTimestamp: Long = 0L,
    val lastSweepSummary: String = "Awaiting first autonomous sweep.",
    val totalSweepsCompleted: Int = 0,
    val lastWalPagesTruncated: Int = 0
)

data class SnapshotBundleInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val sha256Checksum: String,
    val createdAt: Long = System.currentTimeMillis(),
    val memoryCount: Int = 0,
    val recipeCount: Int = 0,
    val incidentCount: Int = 0,
    val taskCount: Int = 0,
    val scriptCount: Int = 0,
    val verifiedIntegrity: Boolean = true,
    val isEncrypted: Boolean = false
)

enum class SseConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

data class SseStreamState(
    val status: SseConnectionStatus = SseConnectionStatus.DISCONNECTED,
    val endpointId: String = "",
    val endpointUrl: String = "",
    val reconnectAttempt: Int = 0,
    val nextBackoffMs: Long = 0L,
    val eventsReceived: Int = 0,
    val lastEventType: String = "",
    val lastEventPreview: String = "",
    val lastError: String? = null,
    val lastEventTimestamp: Long = 0L
)

data class TelemetrySample(
    val timestamp: Long = System.currentTimeMillis(),
    val tempC: Double = 31.4,
    val availRamPct: Float = 62f,
    val tasksCompleted: Int = 0,
    val eventsCount: Int = 0
)

data class CommandPaletteResult(
    val prompt: String,
    val title: String,
    val explanation: String,
    val bashScript: String,
    val diffPreview: String,
    val idempotencyProof: String,
    val category: String = "REMEDIATION_SCRIPT",
    val isExecuted: Boolean = false,
    val executionOutput: String = "",
    val isSuccess: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

data class LiveSqliteStats(
    val journalMode: String = "UNKNOWN",
    val synchronous: String = "UNKNOWN",
    val mmapSizeBytes: Long = 0L,
    val cacheSizePages: Long = 0L,
    val pageCount: Long = 0L,
    val freelistCount: Long = 0L,
    val dbSizeBytes: Long = 0L,
    val walSizeBytes: Long = 0L,
    val shmSizeBytes: Long = 0L,
    val capturedAt: Long = System.currentTimeMillis(),
    val isLiveReadback: Boolean = false
)

data class LanPeerNode(
    val serviceName: String,
    val host: String,
    val port: Int,
    val transportUri: String,
    val discoveredAt: Long = System.currentTimeMillis()
)




