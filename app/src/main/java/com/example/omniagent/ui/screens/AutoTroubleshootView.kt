package com.example.omniagent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.omniagent.data.model.TroubleshootIncidentEntity
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@Composable
fun AutoTroubleshootView(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val triage by viewModel.healthTriage.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningDiagnostics.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val incidents by viewModel.incidents.collectAsStateWithLifecycle()
    val activeGeminiPlan by viewModel.activeRemediationPlan.collectAsStateWithLifecycle()
    val isGeminiAnalyzing by viewModel.isGeminiAnalyzing.collectAsStateWithLifecycle()
    val watchdogStatus by viewModel.watchdogStatus.collectAsStateWithLifecycle()
    val crashCaptureEnabled by viewModel.crashCaptureEnabled.collectAsStateWithLifecycle()

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareMarkdown(title: String, markdown: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Markdown"))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("auto_troubleshoot_view"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Triage Score Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (triage.overallScore >= 95) HiveEmeraldGreen.copy(alpha = 0.5f) else HiveAmberPrimary.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Healing, contentDescription = null, tint = HiveEmeraldGreen)
                            Text(
                                text = "AUTONOMOUS DIAGNOSTICS & SELF-HEALING",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveEmeraldGreen
                            )
                        }

                        Surface(
                            color = if (triage.overallScore >= 95) HiveEmeraldGreen.copy(alpha = 0.2f) else HiveAmberPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${triage.overallScore}% ${triage.overallStatus}",
                                color = if (triage.overallScore >= 95) HiveEmeraldGreen else HiveAmberPrimary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = triage.diagnosticSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextPrimary
                    )

                    // Run Autonomous Triage Button
                    Button(
                        onClick = { viewModel.runAutoTroubleshoot() },
                        enabled = !isScanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HiveEmeraldGreen,
                            contentColor = HiveObsidian
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_run_auto_troubleshoot")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(color = HiveObsidian, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Running Subsystem Diagnostics & Auto-Repair...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Run Full Health Triage & Auto-Repair", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Subsystems Matrix
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BARE-METAL ARM64 SUBSYSTEM STATUS",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveAmberPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubsystemStatusCard(
                        title = "UDS Socket",
                        status = triage.udsSocketStatus,
                        detail = "0600 POSIX / UDS",
                        isHealthy = triage.udsSocketStatus in setOf("ACTIVE", "RECOVERED", "LIVE_BOUND", "STANDBY"),
                        modifier = Modifier.weight(1f)
                    )
                    SubsystemStatusCard(
                        title = "SQLite WAL",
                        status = triage.sqliteWalStatus,
                        detail = "256MB MMAP",
                        isHealthy = triage.sqliteWalStatus == "CLEAN" || triage.sqliteWalStatus == "RECONFIGURED",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubsystemStatusCard(
                        title = "Kryo Thermals",
                        status = triage.thermalStatus,
                        detail = "Core 7 @ 3.36GHz",
                        isHealthy = triage.thermalStatus == "NOMINAL",
                        modifier = Modifier.weight(1f)
                    )
                    SubsystemStatusCard(
                        title = "Wake-Lock",
                        status = triage.wakeLockStatus,
                        detail = "/sys/power/wake_lock",
                        isHealthy = triage.wakeLockStatus == "HELD" || triage.wakeLockStatus == "ACQUIRED",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Background WorkManager Autonomous Watchdog Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("watchdog_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = HiveCyanAccent, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = "WORKMANAGER AUTONOMOUS WATCHDOG",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveCyanAccent
                                )
                                Text(
                                    text = "Every ${watchdogStatus.intervalMinutes}m • State: ${watchdogStatus.workState} • Sweeps: ${watchdogStatus.totalSweepsCompleted}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = watchdogStatus.isScheduled,
                            onCheckedChange = { viewModel.togglePeriodicWatchdog(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = HiveObsidian,
                                checkedTrackColor = HiveEmeraldGreen
                            ),
                            modifier = Modifier.testTag("switch_watchdog_periodic")
                        )
                    }

                    // Configurable Sweep Interval Chips (15m / 30m / 60m)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Interval:",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary
                        )
                        com.example.omniagent.data.watchdog.WatchdogScheduler.ALLOWED_INTERVALS.forEach { mins ->
                            val selected = watchdogStatus.intervalMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setWatchdogIntervalMinutes(mins) },
                                label = {
                                    Text(
                                        text = "${mins}m",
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
                                modifier = Modifier.testTag("chip_watchdog_interval_${mins}m")
                            )
                        }
                    }

                    Text(
                        text = watchdogStatus.lastSweepSummary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary
                    )

                    OutlinedButton(
                        onClick = { viewModel.triggerWatchdogSweepNow() },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_trigger_watchdog_now")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Immediate WAL Compaction & Watchdog Sweep", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Local Crash Capture (next-launch DB ingest)",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = crashCaptureEnabled,
                            onCheckedChange = { viewModel.setCrashCaptureEnabled(it) },
                            modifier = Modifier.testTag("switch_crash_capture")
                        )
                    }
                }
            }
        }

        // Active Gemini AI Remediation Plan Card
        if (activeGeminiPlan != null) {
            item {
                val plan = activeGeminiPlan!!
                Card(
                    colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, HiveAmberPrimary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("active_gemini_remediation_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = HiveAmberPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "GEMINI REMEDIATION PLAN (${plan.subsystem})",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveAmberPrimary
                                )
                            }
                            IconButton(onClick = { viewModel.dismissActiveRemediationPlan() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss Plan", tint = HiveTextMuted, modifier = Modifier.size(18.dp))
                            }
                        }

                        Text(
                            text = "Diagnosis: ${plan.rootCauseDiagnosis}",
                            fontSize = 11.sp,
                            color = HiveTextPrimary
                        )
                        Text(
                            text = plan.reasoningChain,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HiveObsidian, RoundedCornerShape(8.dp))
                                .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = plan.remediationBashScript,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent,
                                lineHeight = 14.sp
                            )
                        }

                        Text(
                            text = "Idempotency Proof: ${plan.idempotencyProof}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveEmeraldGreen
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.executeActiveGeminiRemediation() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HiveEmeraldGreen,
                                    contentColor = HiveObsidian
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_execute_gemini_plan")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (plan.executionStatus == "EXECUTED_VERIFIED") "Re-Run Verified Fix" else "Execute Gemini Fix",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { copyText("Gemini Remediation Script", plan.remediationBashScript) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Script", tint = HiveCyanAccent)
                            }
                        }
                    }
                }
            }
        }

        // Live Diagnostic Scan Log Output
        if (diagnosticLogs.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HiveCardDark),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HiveDividerColor)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AUTONOMOUS DIAGNOSTIC SCAN LOG",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveCyanAccent
                            )
                            Text(
                                text = "${diagnosticLogs.size} events",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextSecondary
                            )
                        }

                        HorizontalDivider(color = HiveDividerColor, thickness = 1.dp)

                        diagnosticLogs.forEach { logLine ->
                            val color = when {
                                logLine.contains("[HEALED]") || logLine.contains("[OK]") -> HiveEmeraldGreen
                                logLine.contains("[WARN]") || logLine.contains("[ALERT]") -> HiveAmberPrimary
                                logLine.contains("[COMPLETE]") -> HiveCyanAccent
                                else -> HiveTextPrimary
                            }
                            Text(
                                text = logLine,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = color
                            )
                        }
                    }
                }
            }
        }

        // Auto-Remediated Incidents & Healing Log
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INCIDENT AUDIT & SELF-HEALING HISTORY",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveAmberPrimary
                    )

                    if (incidents.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.clearIncidents() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Clear Audit", fontSize = 10.sp, color = HiveTextSecondary)
                        }
                    }
                }

                if (incidents.isEmpty()) {
                    Surface(
                        color = HiveSurfaceDark,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Zero active incidents. All bare-metal subsystems verified nominal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HiveTextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        incidents.forEach { incident ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    when (incident.severity) {
                                        "CRITICAL" -> HiveCrimsonRed.copy(alpha = 0.5f)
                                        "HIGH" -> HiveAmberPrimary.copy(alpha = 0.5f)
                                        else -> HiveDividerColor
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = HiveAmberPrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = incident.subsystem,
                                                    fontSize = 9.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = HiveAmberPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            Text(
                                                text = incident.incidentId,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                color = HiveTextPrimary
                                            )
                                        }

                                        Surface(
                                            color = HiveEmeraldGreen.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = incident.remediationStatus,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = HiveEmeraldGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Anomaly: ${incident.anomalyDescription}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HiveTextPrimary
                                    )

                                    Surface(
                                        color = HiveCardDark,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Root Cause: ${incident.rootCauseAnalysis}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HiveCyanAccent
                                            )
                                            Text(
                                                text = "Remediation: ${incident.remediationAction}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HiveEmeraldGreen
                                            )
                                            Text(
                                                text = "Output: ${incident.executionOutput}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HiveTextSecondary
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.analyzeIncidentWithGemini(incident) },
                                            enabled = !isGeminiAnalyzing,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.6f)),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_gemini_analyze_${incident.incidentId}")
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isGeminiAnalyzing) "Gemini Analyzing..." else "Diagnose & Synthesize Fix with Gemini",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                shareMarkdown(
                                                    "Incident ${incident.incidentId}",
                                                    com.example.omniagent.data.repository.HiveRepository.formatIncidentMarkdown(incident)
                                                )
                                            },
                                            modifier = Modifier.testTag("btn_share_incident_${incident.incidentId}")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = "Share incident Markdown", tint = HiveAmberPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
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
fun SubsystemStatusCard(
    title: String,
    status: String,
    detail: String,
    isHealthy: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isHealthy) HiveEmeraldGreen.copy(alpha = 0.3f) else HiveAmberPrimary.copy(alpha = 0.3f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isHealthy) HiveEmeraldGreen else HiveAmberPrimary)
                )
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveTextPrimary
                )
            }
            Text(
                text = status,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (isHealthy) HiveEmeraldGreen else HiveAmberPrimary
            )
            Text(
                text = detail,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = HiveTextSecondary
            )
        }
    }
}
