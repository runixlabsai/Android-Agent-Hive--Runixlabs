package com.example.omniagent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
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
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun IdempotentDispatchDialog(
    onDismiss: () -> Unit,
    onDispatch: (key: String, target: String, payload: String, priority: Int, dependsOnKey: String?) -> Unit
) {
    var idempotencyKey by remember {
        mutableStateOf("idemp-${UUID.randomUUID().toString().substring(0, 8)}")
    }
    var selectedTarget by remember { mutableStateOf("ARCHITECT") }
    var selectedPriority by remember { mutableIntStateOf(0) }
    var dependsOnKey by remember { mutableStateOf("") }
    var payload by remember {
        mutableStateOf("VERIFY_IDEMPOTENT_CONVERGENCE: check-and-replace markers in \$PREFIX/etc")
    }

    val agentTargets = listOf(
        "ARCHITECT" to "Architect Core (Idempotency Verifier)",
        "CODER_NEOVIM" to "Neovim Systems Coder (Atomic Swap)",
        "LLAMA_INFERENCE" to "Llama Edge Runner (NEON/dotprod)",
        "AUDIT_TELEMETRY" to "SQLite WAL / MMAP Inspector",
        "POSIX_DAEMON" to "POSIX Daemon (UDS / Loopback)"
    )

    val samplePresets = listOf(
        "Verify Idempotency DAG" to "VERIFY_IDEMPOTENT_DAG: check-and-replace markers in \$PREFIX",
        "Llama 7B Code Gen" to "PROMPT: Generate runit run script with SIGTERM trap handler for llama-server",
        "Audit SQLite WAL" to "PRAGMA mmap_size = 268435456; PRAGMA page_count; PRAGMA integrity_check;",
        "Neovim Atomic Swap" to "ATOMIC_SWAP: neovim/lua/omni/init.lua with SHA256 integrity hash"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .testTag("dispatch_task_dialog"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorderActive))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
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
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = HiveCyanAccent
                        )
                        Text(
                            text = "Idempotent Task Dispatch",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = HiveTextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_dispatch_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = HiveTextSecondary
                        )
                    }
                }

                Text(
                    text = "Core Invariant: Every dispatch is strictly idempotent and re-entrant. Duplicate submissions of identical keys trigger automatic duplicate suppression (f(f(x)) = f(x)).",
                    fontSize = 11.sp,
                    color = HiveTextSecondary
                )

                // Idempotency Key Input
                OutlinedTextField(
                    value = idempotencyKey,
                    onValueChange = { idempotencyKey = it },
                    label = { Text("Idempotency Key (UNIQUE)", fontFamily = FontFamily.Monospace) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                idempotencyKey = "idemp-${UUID.randomUUID().toString().substring(0, 8)}"
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Regenerate Key",
                                tint = HiveAmberPrimary
                            )
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_idempotency_key"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HiveCyanAccent,
                        unfocusedBorderColor = HiveBorder,
                        focusedLabelColor = HiveCyanAccent,
                        unfocusedLabelColor = HiveTextMuted
                    )
                )

                // Agent Target Selection
                Text(
                    text = "SELECT AGENT TARGET:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    agentTargets.forEach { (targetId, targetLabel) ->
                        val isSelected = selectedTarget == targetId
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) HiveAmberPrimary.copy(alpha = 0.15f) else HiveSurfaceDark,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) HiveAmberPrimary else HiveBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTarget = targetId }
                                .testTag("select_agent_$targetId")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedTarget = targetId },
                                    colors = RadioButtonDefaults.colors(selectedColor = HiveAmberPrimary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = targetId,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isSelected) HiveAmberPrimary else HiveTextPrimary
                                    )
                                    Text(
                                        text = targetLabel,
                                        fontSize = 10.sp,
                                        color = HiveTextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Payload Presets
                Text(
                    text = "SAMPLE BARE-METAL PRESETS:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    samplePresets.take(2).forEach { (label, presetPayload) ->
                        OutlinedButton(
                            onClick = { payload = presetPayload },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextSecondary
                            )
                        }
                    }
                }

                // Task Payload Input
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text("Task Payload / Instruction", fontFamily = FontFamily.Monospace) },
                    minLines = 3,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_task_payload"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HiveCyanAccent,
                        unfocusedBorderColor = HiveBorder,
                        focusedLabelColor = HiveCyanAccent,
                        unfocusedLabelColor = HiveTextMuted
                    )
                )

                // Priority & DAG Dependency
                Text(
                    text = "PRIORITY & DAG DEPENDENCY (OPTIONAL):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "NORMAL", 1 to "HIGH", 2 to "CRITICAL").forEach { (prio, label) ->
                        FilterChip(
                            selected = selectedPriority == prio,
                            onClick = { selectedPriority = prio },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("priority_chip_$prio")
                        )
                    }
                }

                OutlinedTextField(
                    value = dependsOnKey,
                    onValueChange = { dependsOnKey = it },
                    label = { Text("Depends On Key (optional)", fontFamily = FontFamily.Monospace) },
                    placeholder = { Text("e.g. init-bootstrap-wal-mmap-001", fontSize = 11.sp) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_depends_on_key"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HiveCyanAccent,
                        unfocusedBorderColor = HiveBorder,
                        focusedLabelColor = HiveCyanAccent,
                        unfocusedLabelColor = HiveTextMuted
                    )
                )

                // Dispatch Button
                Button(
                    onClick = {
                        if (idempotencyKey.isNotBlank() && payload.isNotBlank()) {
                            onDispatch(
                                idempotencyKey.trim(),
                                selectedTarget,
                                payload.trim(),
                                selectedPriority,
                                dependsOnKey.trim().takeIf { it.isNotEmpty() }
                            )
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_dispatch_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = HiveObsidian,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DISPATCH TASK (IDEMPOTENT)",
                        color = HiveObsidian,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
