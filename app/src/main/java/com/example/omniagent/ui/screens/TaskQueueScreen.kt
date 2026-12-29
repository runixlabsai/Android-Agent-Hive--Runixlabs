package com.example.omniagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.omniagent.ui.HiveViewModel
import com.example.omniagent.ui.components.IdempotentDispatchDialog
import com.example.omniagent.ui.components.TaskCard
import com.example.ui.theme.*

@Composable
fun TaskQueueScreen(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.filteredTasks.collectAsStateWithLifecycle()
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()
    val activeFilter by viewModel.taskFilter.collectAsStateWithLifecycle()
    var showDispatchDialog by remember { mutableStateOf(false) }

    val completedCount = remember(allTasks) { allTasks.count { it.status == "COMPLETED" } }
    val activeCount = remember(allTasks) { allTasks.count { it.status == "RUNNING" || it.status == "PENDING" } }
    val idempotentHitCount = remember(allTasks) { allTasks.count { it.idempotentHits > 0 } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("task_queue_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary & Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "IDEMPOTENT TASK QUEUE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Text(
                    text = "Total: ${allTasks.size} | Active: $activeCount | Completed: $completedCount | Hits: $idempotentHitCount",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HiveTextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { viewModel.clearTaskHistory() },
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear History",
                        tint = HiveTextSecondary
                    )
                }

                Button(
                    onClick = { showDispatchDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("open_dispatch_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = HiveObsidian,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "NEW TASK",
                        color = HiveObsidian,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                "ALL" to "All (${allTasks.size})",
                "RUNNING" to "Active ($activeCount)",
                "COMPLETED" to "Done ($completedCount)",
                "IDEMPOTENT_HITS" to "Hits ($idempotentHitCount)"
            )
            filters.forEach { (key, label) ->
                val isSelected = activeFilter == key
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.setTaskFilter(key) },
                    label = {
                        Text(
                            text = label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HiveCyanAccent.copy(alpha = 0.2f),
                        selectedLabelColor = HiveCyanAccent,
                        containerColor = HiveSurfaceCard,
                        labelColor = HiveTextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = if (isSelected) HiveCyanAccent else HiveBorder
                    ),
                    modifier = Modifier.testTag("filter_chip_$key")
                )
            }
        }

        // DAG Dependency Chain & Retry Queue Strip
        val dagTasks = remember(allTasks) {
            allTasks.filter { !it.dependsOnKey.isNullOrBlank() || it.status == "WAITING_DEPENDENCY" || (it.status == "FAILED" && it.retryCount < it.maxRetries) }
        }
        if (dagTasks.isNotEmpty()) {
            val statusByKey = remember(allTasks) { allTasks.associateBy({ it.idempotencyKey }, { it.status }) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HiveSurfaceCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dag_dependency_strip")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAG DEPENDENCY CHAIN (${dagTasks.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent
                        )
                        TextButton(
                            onClick = { viewModel.triggerDagRetrySweep() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_dag_retry_sweep")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = "Run DAG retry sweep", modifier = Modifier.size(14.dp), tint = HiveAmberPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text("Retry Sweep", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = HiveAmberPrimary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dagTasks.take(8).forEach { node ->
                            val parentKey = node.dependsOnKey
                            val parentStatus = parentKey?.let { statusByKey[it] } ?: "MISSING"
                            val chipColor = when {
                                node.status == "COMPLETED" -> HiveEmeraldGreen
                                node.status == "WAITING_DEPENDENCY" -> HiveAmberPrimary
                                node.status == "FAILED" -> HiveCrimsonRed
                                else -> HiveCyanAccent
                            }
                            Surface(
                                color = HiveObsidian,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, chipColor.copy(alpha = 0.55f))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                    Text(
                                        text = if (parentKey != null) "${parentKey.take(12)} → ${node.idempotencyKey.take(12)}" else node.idempotencyKey.take(16),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = chipColor
                                    )
                                    Text(
                                        text = if (parentKey != null) {
                                            "parent=$parentStatus • self=${node.status}"
                                        } else {
                                            "retry ${node.retryCount}/${node.maxRetries} • ${node.status}"
                                        },
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HiveTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tasks List or Empty State
        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .testTag("empty_tasks_card"),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Tasks Matching Filter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = HiveTextPrimary
                        )
                        Text(
                            text = "Dispatch a new task to verify idempotent queue convergence, or clear the active filter.",
                            fontSize = 12.sp,
                            color = HiveTextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Button(
                            onClick = { showDispatchDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "DISPATCH NEW TASK",
                                color = HiveObsidian,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tasks, key = { it.idempotencyKey }) { task ->
                    TaskCard(
                        task = task,
                        onReplay = { key, payload ->
                            viewModel.dispatchTask(key, task.agentTarget, payload)
                        }
                    )
                }
            }
        }
    }

    if (showDispatchDialog) {
        IdempotentDispatchDialog(
            onDismiss = { showDispatchDialog = false },
            onDispatch = { key, target, payload, priority, dependsOnKey ->
                viewModel.dispatchTask(key, target, payload, priority, dependsOnKey)
            }
        )
    }
}
