package com.example.omniagent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.data.model.DaemonInfo
import com.example.omniagent.data.model.DaemonState
import com.example.ui.theme.*

@Composable
fun DaemonCard(
    daemon: DaemonInfo,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = daemon.state == DaemonState.RUNNING

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daemon_card_${daemon.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = HiveSurfaceCardElevated),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Name & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) HiveStatusRunning else HiveStatusFailed)
                    )
                    Text(
                        text = daemon.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = HiveTextPrimary,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Status pill
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = (if (isRunning) HiveStatusRunning else HiveStatusFailed).copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        (if (isRunning) HiveStatusRunning else HiveStatusFailed).copy(alpha = 0.5f)
                    )
                ) {
                    Text(
                        text = if (isRunning) "RUNIT: UP" else "RUNIT: DOWN",
                        color = if (isRunning) HiveStatusRunning else HiveStatusFailed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Binary path & IPC
            Text(
                text = daemon.binaryPath,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HiveAmberPrimary,
                maxLines = 1
            )

            // Telemetry: PID, Uptime, Memory, CPU
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PID: ${if (isRunning) daemon.pid else "--"}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextSecondary
                    )
                    Text(
                        text = "MEM: ${if (isRunning) "%.1f MB".format(daemon.memoryMb) else "--"}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextSecondary
                    )
                }

                Column {
                    Text(
                        text = "IPC: ${daemon.ipcEndpoint}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent
                    )
                    Text(
                        text = "CPU: ${if (isRunning) "%.1f%%".format(daemon.cpuPercent) else "0.0%"}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextSecondary
                    )
                }

                // Control Button
                Button(
                    onClick = onToggle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) HiveStatusFailed.copy(alpha = 0.8f) else HiveStatusRunning.copy(alpha = 0.8f)
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("toggle_daemon_${daemon.id}")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isRunning) "Stop service" else "Start service",
                        tint = HiveTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRunning) "sv down" else "sv up",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveTextPrimary
                    )
                }
            }
        }
    }
}
