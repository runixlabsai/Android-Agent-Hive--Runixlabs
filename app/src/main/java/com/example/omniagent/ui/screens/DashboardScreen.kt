package com.example.omniagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.ui.HiveViewModel
import com.example.omniagent.ui.components.DaemonCard
import com.example.omniagent.ui.components.HardwareMetricsBanner
import com.example.omniagent.ui.components.LiveTelemetryChartCard
import com.example.ui.theme.*

@Composable
fun DashboardScreen(
    viewModel: HiveViewModel,
    onNavigateToTasks: () -> Unit,
    onNavigateToMcp: () -> Unit = { viewModel.selectTab(4) },
    modifier: Modifier = Modifier
) {
    val hardwareMetrics by viewModel.hardwareMetrics.collectAsStateWithLifecycle()
    val governorState by viewModel.hardwareGovernorState.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val watchdogStatus by viewModel.watchdogStatus.collectAsStateWithLifecycle()
    val daemons by viewModel.daemons.collectAsStateWithLifecycle()
    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val quetzalcoatlConfig by viewModel.quetzalcoatlConfig.collectAsStateWithLifecycle()
    val replayRunning by viewModel.replayTestRunning.collectAsStateWithLifecycle()
    val replayLogs by viewModel.replayLog.collectAsStateWithLifecycle()
    val healthTriage by viewModel.healthTriage.collectAsStateWithLifecycle()
    val memories by viewModel.allMemories.collectAsStateWithLifecycle()
    val recipes by viewModel.allInstructionRecipes.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("dashboard_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Snapdragon 8 Gen 2 & DeX Hardware Banner
        item {
            HardwareMetricsBanner(
                metrics = hardwareMetrics,
                onToggleWakeLock = { viewModel.toggleWakeLock() }
            )
        }

        // 1b. Native Snapdragon Thermal Governor, Smart Wake-Lock Dosing & Edge Resilience Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("snapdragon_governor_card"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(
                        if (governorState.isThrottledToEfficiency) HiveAmberPrimary.copy(alpha = 0.7f) else HiveEmeraldGreen.copy(alpha = 0.5f)
                    )
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SNAPDRAGON THERMAL GOVERNOR & DOSING",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (governorState.isThrottledToEfficiency) HiveAmberPrimary else HiveEmeraldGreen
                            )
                            Text(
                                text = "Affinity: ${governorState.activeCoreAffinity}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextPrimary
                            )
                            Text(
                                text = "Thermal: ${governorState.thermalStatusLabel} (${"%.1f".format(governorState.skinOrBatteryTempC)}°C) • Watchdog: ${watchdogStatus.intervalMinutes}m",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextSecondary
                            )
                        }

                        IconButton(
                            onClick = { viewModel.refreshHardwareGovernor() },
                            modifier = Modifier.testTag("btn_refresh_telemetry")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh live Android telemetry",
                                tint = HiveCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        TextButton(
                            onClick = { viewModel.testThermalThrottleShift(!governorState.isThrottledToEfficiency) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_toggle_thermal_throttle")
                        ) {
                            Text(
                                text = if (governorState.isThrottledToEfficiency) "Restore X3" else "Test >=42°C",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveAmberPrimary
                            )
                        }
                    }

                    // Live Android RAM, Network & Power Save Telemetry Strip
                    val ramText = if (governorState.totalRamMb > 0L) {
                        val availGb = governorState.availRamMb / 1024.0
                        val totalGb = governorState.totalRamMb / 1024.0
                        "${"%.1f".format(availGb)}/${"%.1f".format(totalGb)} GB Free"
                    } else {
                        "Scanning..."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(HiveObsidian)
                            .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("SYSTEM RAM", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(
                                text = ramText,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (governorState.isLowMemory) HiveStatusFailed else HiveCyanAccent
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("TRANSPORT", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(
                                text = governorState.networkTransport,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (governorState.networkTransport == "OFFLINE") HiveStatusPending else HiveEmeraldGreen
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("POWER / DOZE", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(
                                text = when {
                                    governorState.isPowerSaveMode -> "SAVER ON"
                                    governorState.isIgnoringBatteryOptimizations -> "UNRESTRICTED"
                                    else -> "STANDARD"
                                },
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (governorState.isPowerSaveMode) HiveAmberPrimary else HiveTextPrimary
                            )
                        }
                    }

                    // Smart Wake-Lock Dosing Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.omniagent.data.model.WakeLockDosingMode.entries.forEach { mode ->
                            val selected = governorState.wakeLockDosingMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setWakeLockDosingMode(mode) },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            com.example.omniagent.data.model.WakeLockDosingMode.AUTOMATIC -> "Auto Dose"
                                            com.example.omniagent.data.model.WakeLockDosingMode.PERFORMANCE_LOCK -> "Perf Lock"
                                            com.example.omniagent.data.model.WakeLockDosingMode.IDLE_PARTIAL -> "Idle Low"
                                        },
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HiveCyanAccent,
                                    selectedLabelColor = HiveObsidian,
                                    containerColor = HiveObsidian,
                                    labelColor = HiveTextSecondary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Quick Launchers: Ctrl+K Command Palette & Atomic Disaster Recovery Bundle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.openCommandPalette() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dashboard_open_palette_btn")
                        ) {
                            Text("Ctrl+K Gemini REPL", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.openDisasterRecovery() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveAmberPrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveAmberPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dashboard_open_recovery_btn")
                        ) {
                            Text("DR Snapshot (.tar.gz)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 1c. Live Thermal, RAM & Throughput Canvas Chart with 24h SAF Export
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            val thermalAlertsEnabled by viewModel.thermalAlertsEnabled.collectAsStateWithLifecycle()
            val biometricGateEnabled by viewModel.biometricGateEnabled.collectAsStateWithLifecycle()

            val csvExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
            ) { uri ->
                if (uri != null) viewModel.exportTelemetryToSafUri(uri, asCsv = true)
            }
            val jsonExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) viewModel.exportTelemetryToSafUri(uri, asCsv = false)
            }
            val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    viewModel.setThermalAlertsEnabled(true)
                } else {
                    viewModel.setThermalAlertsEnabled(false)
                    android.widget.Toast.makeText(
                        context,
                        "Notification permission denied; thermal alerts remain off.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveTelemetryChartCard(
                    samples = telemetryHistory,
                    onExportCsv = { csvExportLauncher.launch("runixlabs_telemetry_24h.csv") },
                    onExportJson = { jsonExportLauncher.launch("runixlabs_telemetry_24h.json") }
                )

                // Opt-in Security & Alerting Controls
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HiveSurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder),
                    modifier = Modifier.fillMaxWidth().testTag("security_alerts_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OPT-IN ALERTS & BIOMETRIC LOCK",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveAmberPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Thermal & Watchdog Alerts",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HiveTextPrimary
                                )
                                Text(
                                    text = "Notify on SEVERE/CRITICAL thermal shift or task recovery",
                                    fontSize = 10.sp,
                                    color = HiveTextSecondary
                                )
                            }
                            Switch(
                                checked = thermalAlertsEnabled,
                                onCheckedChange = { enable ->
                                    if (enable && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                                        !com.example.omniagent.data.system.ThermalAlertNotifier.hasNotificationPermission(context)
                                    ) {
                                        notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.setThermalAlertsEnabled(enable)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = HiveObsidian,
                                    checkedTrackColor = HiveCyanAccent
                                ),
                                modifier = Modifier.testTag("switch_thermal_alerts")
                            )
                        }

                        HorizontalDivider(color = HiveBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Biometric Action Gate",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HiveTextPrimary
                                )
                                Text(
                                    text = "Require lock-screen auth for Termux dispatch, DR restore, and unencrypted export",
                                    fontSize = 10.sp,
                                    color = HiveTextSecondary
                                )
                            }
                            Switch(
                                checked = biometricGateEnabled,
                                onCheckedChange = { viewModel.setBiometricGateEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = HiveObsidian,
                                    checkedTrackColor = HiveEmeraldGreen
                                ),
                                modifier = Modifier.testTag("switch_biometric_gate")
                            )
                        }
                    }
                }
            }
        }

        // 2. Core Invariant: Idempotency Replay Test Action Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("idempotency_proof_card"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(HiveCyanAccent.copy(alpha = 0.6f))
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = HiveCyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Idempotency Invariant Verification",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveTextPrimary
                                )
                                Text(
                                    text = "RUN-MANY SAFETY: f(f(x)) = f(x) Live Proof",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveCyanAccent
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.runIdempotencyReplayTest() },
                            enabled = !replayRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = HiveCyanAccent),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("run_replay_test_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = HiveObsidian,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (replayRunning) "VERIFYING..." else "RUN 3X TEST",
                                color = HiveObsidian,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Text(
                        text = "Dispatches the exact same task 3 consecutive times in rapid succession. Runs 2 and 3 must produce 0 duplicate executions and zero side effects, verifying absolute re-entrancy.",
                        fontSize = 11.sp,
                        color = HiveTextSecondary
                    )

                    if (replayLogs.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(HiveObsidian)
                                .border(1.dp, HiveBorder, RoundedCornerShape(6.dp))
                                .padding(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                replayLogs.takeLast(10).forEach { log ->
                                    Text(
                                        text = log,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = when {
                                            log.contains("COMPLETED") || log.contains("SUCCESS") -> HiveStatusRunning
                                            log.contains("HIT") -> HiveCyanAccent
                                            log.contains("Run ") -> HiveAmberPrimary
                                            else -> HiveTextSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quetzalcoatl_v4 Extension & MCP Bridge Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quetzalcoatl_dashboard_banner"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(HiveAmberPrimary.copy(alpha = 0.5f))
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Extension,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Quetzalcoatl & Hive MCP Hub",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = HiveTextPrimary
                                )
                                Surface(
                                    color = if (healthTriage.overallScore >= 95) HiveStatusRunning.copy(alpha = 0.15f) else HiveAmberPrimary.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "${healthTriage.overallScore}% HEALTH",
                                        color = if (healthTriage.overallScore >= 95) HiveStatusRunning else HiveAmberPrimary,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${recipes.size} Code Recipes • ${memories.size} Memories • Gemini Governor Active",
                                fontSize = 11.sp,
                                color = HiveTextSecondary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onNavigateToMcp,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveAmberPrimary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HiveAmberPrimary),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("open_mcp_hub_button")
                    ) {
                        Text("MCP HUB", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        // 3. Supervised Daemons (termux-services / runit)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SUPERVISED DAEMONS (RUNIT)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Text(
                    text = "${daemons.count { it.state == com.example.omniagent.data.model.DaemonState.RUNNING }}/${daemons.size} ACTIVE",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HiveStatusRunning,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(daemons, key = { it.id }) { daemon ->
            DaemonCard(
                daemon = daemon,
                onToggle = { viewModel.toggleDaemon(daemon.id) }
            )
        }

        // 4. Agent Swarm Fleet
        item {
            Text(
                text = "AUTONOMOUS AGENT FLEET",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = HiveAmberPrimary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(agents, key = { it.id }) { agent ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_card_${agent.id}"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = agent.name,
                                fontWeight = FontWeight.Bold,
                                color = HiveTextPrimary,
                                fontSize = 13.sp
                            )
                            Text(
                                text = agent.role,
                                fontSize = 11.sp,
                                color = HiveTextSecondary
                            )
                            Text(
                                text = agent.modelTarget,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = HiveStatusRunning.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = agent.status,
                                color = HiveStatusRunning,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${agent.tasksCompleted} Tasks Done",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextMuted
                        )
                    }
                }
            }
        }
    }
}
