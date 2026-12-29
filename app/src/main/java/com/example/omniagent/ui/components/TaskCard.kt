package com.example.omniagent.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.data.model.HiveTask
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TaskCard(
    task: HiveTask,
    onReplay: (key: String, payload: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    val isCompleted = task.status == "COMPLETED"
    val isWaitingDep = task.status == "WAITING_DEPENDENCY"
    val isRunning = task.status == "RUNNING" || task.status == "PENDING"
    val isIdempotentHit = task.idempotentHits > 0

    val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val formattedTime = remember(task.createdAt) { dateFormat.format(Date(task.createdAt)) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_card_${task.idempotencyKey}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isIdempotentHit) HiveSurfaceCardElevated else HiveSurfaceCard
        ),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(
                if (isIdempotentHit) HiveCyanAccent.copy(alpha = 0.6f) else HiveBorder
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Idempotency Key & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            isCompleted -> Icons.Default.CheckCircle
                            isRunning -> Icons.Default.HourglassTop
                            else -> Icons.Default.Cached
                        },
                        contentDescription = null,
                        tint = when {
                            isCompleted -> HiveStatusRunning
                            isRunning -> HiveAmberPrimary
                            else -> HiveStatusFailed
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = task.idempotencyKey,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        maxLines = 1
                    )
                }

                // Idempotent Hits Indicator
                if (isIdempotentHit) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = HiveCyanAccent.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "HITS: ${task.idempotentHits} [f(f(x)) SAFE]",
                            color = HiveCyanAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = (if (isCompleted) HiveStatusRunning else HiveAmberPrimary).copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = task.status,
                            color = if (isCompleted) HiveStatusRunning else HiveAmberPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Target Agent & Hash
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TARGET: ${task.agentTarget} | ${task.workerId}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Text(
                    text = formattedTime,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HiveTextMuted
                )
            }

            if (task.priority > 0 || !task.dependsOnKey.isNullOrBlank() || isWaitingDep) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.priority > 0) {
                        val prioLabel = if (task.priority >= 2) "P2 CRITICAL" else "P1 HIGH"
                        val prioColor = if (task.priority >= 2) HiveCrimsonRed else HiveAmberPrimary
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = prioColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = prioLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = prioColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (!task.dependsOnKey.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = HiveCyanAccent.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "AFTER: ${task.dependsOnKey}",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Payload preview
            Text(
                text = task.payload,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = HiveTextSecondary,
                maxLines = if (isExpanded) 10 else 2
            )

            // Bottom row: Hash & Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HASH: ${task.contentHash.take(16)}...",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HiveTextMuted
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Test Idempotent Replay Button
                    OutlinedButton(
                        onClick = { onReplay(task.idempotencyKey, task.payload) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("replay_task_${task.idempotencyKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Test Replay",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Test Replay",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Toggle Output Accordion
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = HiveSurfaceDark,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { isExpanded = !isExpanded }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isExpanded) "Hide Trace" else "View Trace",
                                fontSize = 10.sp,
                                color = HiveTextSecondary,
                                fontFamily = FontFamily.Monospace
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = HiveTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Expanded Execution Output
            AnimatedVisibility(visible = isExpanded) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HiveObsidian,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .border(1.dp, HiveBorder, RoundedCornerShape(6.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "EXECUTION LOG & POSIX TRACE:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = HiveAmberPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.output.ifBlank { "[Pending completion by bare-metal supervisor]" },
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextPrimary
                        )
                    }
                }
            }
        }
    }
}
