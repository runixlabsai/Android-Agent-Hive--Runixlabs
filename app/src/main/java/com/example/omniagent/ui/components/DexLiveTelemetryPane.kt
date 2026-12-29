package com.example.omniagent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.data.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Samsung DeX Adaptive Multi-Pane Canvas — Supporting Right Live Telemetry & Console Pane.
 * Displays real-time Snapdragon Hardware Governor gauges, AF_UNIX UDS channel metrics,
 * WorkManager Autonomous Watchdog status, and live IPC / Gemini Governor console simultaneously.
 */
@Composable
fun DexLiveTelemetryPane(
    governorState: HardwareGovernorState,
    udsMetrics: UdsChannelMetrics,
    watchdogStatus: WatchdogStatus,
    geminiState: GeminiGovernorState,
    ipcLogs: List<IpcLogEntry>,
    telemetryHistory: List<TelemetrySample> = emptyList(),
    onProbeUds: () -> Unit,
    onSweepWatchdog: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onOpenDisasterRecovery: () -> Unit,
    modifier: Modifier = Modifier.width(340.dp)
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Surface(
        color = HiveSurfaceDark,
        border = BorderStroke(1.dp, HiveBorder),
        modifier = modifier
            .fillMaxHeight()
            .testTag("dex_live_telemetry_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Pane Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(HiveCyanAccent)
                    )
                    Text(
                        text = "DeX LIVE TELEMETRY",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveCyanAccent
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onOpenCommandPalette) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Open Ctrl+K Command Palette",
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onOpenDisasterRecovery) {
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = "Open Disaster Recovery",
                            tint = HiveEmeraldGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 1. Snapdragon Thermal Governor & Core Affinity Gauge
            Surface(
                color = HiveObsidian,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (governorState.isThrottledToEfficiency) HiveAmberPrimary.copy(alpha = 0.6f) else HiveBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SNAPDRAGON GOVERNOR",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveAmberPrimary
                        )
                        Text(
                            text = "${"%.1f".format(governorState.skinOrBatteryTempC)}°C • ${governorState.batteryPercent}%",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (governorState.isThrottledToEfficiency) HiveAmberPrimary else HiveEmeraldGreen
                        )
                    }
                    Text(
                        text = governorState.activeCoreAffinity,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary
                    )
                    LinearProgressIndicator(
                        progress = { ((governorState.skinOrBatteryTempC - 20.0) / 30.0).toFloat().coerceIn(0.05f, 1f) },
                        color = if (governorState.isThrottledToEfficiency) HiveAmberPrimary else HiveCyanAccent,
                        trackColor = HiveBorder,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Thermal: ${governorState.thermalStatusLabel}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextMuted
                        )
                        Text(
                            text = "Lock: ${governorState.wakeLockDosingMode.name}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent
                        )
                    }
                    if (governorState.totalRamMb > 0L) {
                        Text(
                            text = "RAM: ${"%.1f".format(governorState.availRamMb / 1024.0)}/${"%.1f".format(governorState.totalRamMb / 1024.0)} GB • Net: ${governorState.networkTransport}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (governorState.isLowMemory) HiveCrimsonRed else HiveTextSecondary
                        )
                    }
                    CompactThermalSparkline(samples = telemetryHistory)
                }
            }

            // 2. AF_UNIX UDS & WorkManager Watchdog Dual Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = HiveObsidian,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HiveBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("AF_UNIX UDS", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = HiveCyanAccent)
                        Text("${udsMetrics.lastProbeMicros} μs", fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = HiveTextPrimary)
                        Text(
                            text = if (udsMetrics.isNativeSocketBound) "NATIVE FD" else "STANDBY",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (udsMetrics.isNativeSocketBound) HiveEmeraldGreen else HiveTextMuted
                        )
                        TextButton(
                            onClick = onProbeUds,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Probe FD", fontSize = 10.sp, color = HiveCyanAccent, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                Surface(
                    color = HiveObsidian,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HiveBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("WATCHDOG", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = HiveEmeraldGreen)
                        Text("${watchdogStatus.intervalMinutes}m LOOP", fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = HiveTextPrimary)
                        Text(
                            text = "${watchdogStatus.totalSweepsCompleted} sweeps",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextMuted
                        )
                        TextButton(
                            onClick = onSweepWatchdog,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Sweep Now", fontSize = 10.sp, color = HiveEmeraldGreen, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            // 3. Gemini Governor Status Strip
            Surface(
                color = HiveSurfaceCard,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GEMINI GOVERNOR (${geminiState.activeModel})",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveCyanAccent
                        )
                        Text(
                            text = "Healed: ${geminiState.totalSelfHealedIncidents} • Scripts: ${geminiState.totalScriptsExecuted}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary
                        )
                    }
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = HiveAmberPrimary, modifier = Modifier.size(16.dp))
                }
            }

            HorizontalDivider(color = HiveBorder)

            // 4. Live IPC & Remediation Stream
            Text(
                text = "LIVE IPC & GOVERNOR CONSOLE (${ipcLogs.size})",
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = HiveAmberPrimary
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(ipcLogs.take(25)) { entry ->
                    val accent = when (entry.level) {
                        "SUCCESS" -> HiveEmeraldGreen
                        "WARN" -> HiveAmberPrimary
                        "ERROR" -> HiveCrimsonRed
                        else -> HiveCyanAccent
                    }
                    Surface(
                        color = HiveObsidian,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, HiveBorder.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(7.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${entry.source}]",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    text = timeFmt.format(Date(entry.timestamp)),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextMuted
                                )
                            }
                            Text(
                                text = entry.message,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextPrimary,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
