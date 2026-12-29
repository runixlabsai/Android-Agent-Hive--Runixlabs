package com.example.omniagent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.data.model.HardwareMetrics
import com.example.ui.theme.*

@Composable
fun HardwareMetricsBanner(
    metrics: HardwareMetrics,
    onToggleWakeLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hardware_metrics_banner"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Device & Mode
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
                        imageVector = Icons.Default.Memory,
                        contentDescription = "Snapdragon 8 Gen 2",
                        tint = HiveAmberPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = metrics.deviceModel,
                            style = MaterialTheme.typography.titleSmall,
                            color = HiveTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = metrics.soc,
                            style = MaterialTheme.typography.bodySmall,
                            color = HiveTextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }

                // DeX Mode Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HiveCyanSecondary.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(HiveCyanAccent)
                        )
                        Text(
                            text = if (metrics.isDexMode) "SAMSUNG DeX ACTIVE" else "TABLET MODE",
                            color = HiveCyanAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            HorizontalDivider(color = HiveBorder.copy(alpha = 0.6f))

            // Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Metric 1: CPU Clocks
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "CPU CORES",
                            fontSize = 10.sp,
                            color = HiveTextMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "X3 3.36G | A715 2.8G",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Metric 2: SQLite WAL & MMAP
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = HiveCyanAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SQLITE PERSISTENCE",
                            fontSize = 10.sp,
                            color = HiveTextMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "WAL | 256MB MMAP",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Metric 3: Battery & Thermals
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Power,
                            contentDescription = null,
                            tint = HiveStatusRunning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "THERMALS / PWR",
                            fontSize = 10.sp,
                            color = HiveTextMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "${metrics.batteryPercent}% | ${metrics.batteryTempC}°C",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // WakeLock Survivability Toggle Row
            val wakeLockBg by animateColorAsState(
                targetValue = if (metrics.termuxWakeLockActive) HiveStatusRunning.copy(alpha = 0.15f) else HiveStatusFailed.copy(alpha = 0.15f),
                label = "wakeLockBg"
            )
            val wakeLockBorder by animateColorAsState(
                targetValue = if (metrics.termuxWakeLockActive) HiveStatusRunning else HiveStatusFailed,
                label = "wakeLockBorder"
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, wakeLockBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleWakeLock)
                    .testTag("wakelock_toggle_button"),
                color = wakeLockBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "WakeLock",
                            tint = if (metrics.termuxWakeLockActive) HiveStatusRunning else HiveStatusFailed,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (metrics.termuxWakeLockActive)
                                    "termux-wake-lock: PERSISTENT LOCK ACTIVE"
                                else
                                    "termux-wake-lock: UNLOCKED (DEEP SLEEP ALLOWED)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = HiveTextPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Battery & Process Lifecycle Survivability Invariant",
                                fontSize = 10.sp,
                                color = HiveTextMuted
                            )
                        }
                    }

                    Text(
                        text = if (metrics.termuxWakeLockActive) "TAP TO UNLOCK" else "TAP TO LOCK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (metrics.termuxWakeLockActive) HiveStatusRunning else HiveStatusFailed,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
