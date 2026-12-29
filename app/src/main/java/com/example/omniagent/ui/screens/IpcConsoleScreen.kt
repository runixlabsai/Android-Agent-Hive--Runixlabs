package com.example.omniagent.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IpcConsoleScreen(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val logs by viewModel.ipcLogs.collectAsStateWithLifecycle()
    val liveStats by viewModel.liveSqliteStats.collectAsStateWithLifecycle()
    val udsMetrics by viewModel.udsChannelMetrics.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("ALL") }

    val dateFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }
    val numFormat = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val exportLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportIpcLogsToSafUri(uri, asJson = false)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportIpcLogsToSafUri(uri, asJson = true)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLiveSqliteStats()
    }

    val filteredLogs = remember(logs, searchQuery, selectedLevel) {
        val q = searchQuery.trim().lowercase(Locale.US)
        logs.filter { entry ->
            val levelOk = selectedLevel == "ALL" || entry.level.equals(selectedLevel, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                entry.message.lowercase(Locale.US).contains(q) ||
                entry.source.lowercase(Locale.US).contains(q) ||
                (entry.idempotencyKey?.lowercase(Locale.US)?.contains(q) == true)
            levelOk && queryOk
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("ipc_console_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.ipc_console_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Text(
                    text = stringResource(R.string.ipc_console_subtitle),
                    fontSize = 11.sp,
                    color = HiveTextSecondary
                )
            }
        }

        // Live SQLite PRAGMA & File Sizes Matrix Card
        item {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder)),
                modifier = Modifier.testTag("live_sqlite_matrix_card")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cable,
                                contentDescription = null,
                                tint = HiveCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "LIVE SQLITE PRAGMA MATRIX",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = (if (liveStats.isLiveReadback) HiveEmeraldGreen else HiveAmberPrimary).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (liveStats.isLiveReadback) "LIVE READBACK" else "STANDBY",
                                color = if (liveStats.isLiveReadback) HiveEmeraldGreen else HiveAmberPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshLiveSqliteStats() },
                            modifier = Modifier.testTag("btn_refresh_sqlite_stats")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh live SQLite PRAGMA stats",
                                tint = HiveCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = HiveBorder.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("journal_mode", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text(liveStats.journalMode, fontSize = 12.sp, color = HiveTextPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text("synchronous", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text(liveStats.synchronous, fontSize = 11.sp, color = HiveTextPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("mmap_size", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text("${numFormat.format(liveStats.mmapSizeBytes)} B", fontSize = 11.sp, color = HiveCyanAccent, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text("cache_size", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text(numFormat.format(liveStats.cacheSizePages), fontSize = 11.sp, color = HiveTextPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("pages / free", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text("${liveStats.pageCount} / ${liveStats.freelistCount}", fontSize = 11.sp, color = HiveAmberPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text("UDS", fontSize = 10.sp, color = HiveTextMuted, fontFamily = FontFamily.Monospace)
                            Text(
                                text = if (udsMetrics.isNativeSocketBound) "BOUND" else "STANDBY",
                                fontSize = 11.sp,
                                color = if (udsMetrics.isNativeSocketBound) HiveEmeraldGreen else HiveAmberPrimary,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HiveObsidian, RoundedCornerShape(6.dp))
                            .border(1.dp, HiveBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ".db: ${formatBytes(liveStats.dbSizeBytes)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextPrimary
                        )
                        Text(
                            text = "-wal: ${formatBytes(liveStats.walSizeBytes)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent
                        )
                        Text(
                            text = "-shm: ${formatBytes(liveStats.shmSizeBytes)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveAmberPrimary
                        )
                    }
                }
            }
        }

        // Native AF_UNIX LocalSocket Channel Telemetry Card
        item {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (udsMetrics.isNativeSocketBound) HiveEmeraldGreen.copy(alpha = 0.6f) else HiveCyanAccent.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("native_af_unix_channel_card")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NATIVE AF_UNIX (LocalSocket) CHANNEL",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent
                            )
                            Text(
                                text = "Transport: ${udsMetrics.activeTransport}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextSecondary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (udsMetrics.isNativeSocketBound) HiveEmeraldGreen.copy(alpha = 0.18f) else HiveAmberPrimary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${udsMetrics.lastProbeMicros} μs",
                                color = if (udsMetrics.isNativeSocketBound) HiveEmeraldGreen else HiveAmberPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "FS Path: ${udsMetrics.socketPath}\nAbstract: @${udsMetrics.abstractNamespace}\nStatus: ${udsMetrics.lastProbeStatus} • Perms: ${udsMetrics.socketPermissions}\nFrames: ${udsMetrics.totalFramesTransferred} • Bytes: ${udsMetrics.totalBytesTransferred}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        lineHeight = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HiveObsidian, RoundedCornerShape(6.dp))
                            .border(1.dp, HiveBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    )

                    Button(
                        onClick = { viewModel.probeNativeUdsChannel() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HiveCyanAccent,
                            contentColor = HiveObsidian
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_probe_af_unix_socket")
                    ) {
                        Text(
                            text = "Probe AF_UNIX LocalSocket (FILESYSTEM + ABSTRACT)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // IPC Log Stream Header, Filters, Search & Export Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PERSISTENT IPC LOG (${filteredLogs.size}/${logs.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = HiveAmberPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { exportLogLauncher.launch("runixlabs_ipc_logs.log") },
                            modifier = Modifier.testTag("btn_export_ipc_log")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Export IPC logs as .log",
                                tint = HiveCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        TextButton(
                            onClick = { exportJsonLauncher.launch("runixlabs_ipc_logs.json") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_ipc_json")
                        ) {
                            Text("JSON", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = HiveCyanAccent)
                        }
                        IconButton(
                            onClick = { viewModel.clearIpcLogs() },
                            modifier = Modifier.testTag("btn_clear_ipc_logs")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = stringResource(R.string.ipc_clear_logs_action),
                                tint = HiveTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter by source, message, or key...", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HiveTextSecondary) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = HiveTextPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_ipc_log_search")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "INFO", "SUCCESS", "WARN", "ERROR").forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = lvl },
                            label = {
                                Text(
                                    text = lvl,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ipc_level_chip_$lvl")
                        )
                    }
                }
            }
        }

        // Live Log Entries
        items(filteredLogs) { entry ->
            val timestampStr = remember(entry.timestamp) { dateFormat.format(Date(entry.timestamp)) }
            val levelColor = when (entry.level) {
                "SUCCESS" -> HiveStatusRunning
                "WARN" -> HiveStatusPending
                "ERROR" -> HiveStatusFailed
                else -> HiveCyanAccent
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = HiveObsidian,
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (entry.level) {
                            "SUCCESS" -> Icons.Default.CheckCircle
                            "WARN" -> Icons.Default.Warning
                            "ERROR" -> Icons.Default.ErrorOutline
                            else -> Icons.Default.Info
                        },
                        contentDescription = null,
                        tint = levelColor,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[${entry.source}]",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = levelColor
                            )
                            Text(
                                text = timestampStr,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextMuted
                            )
                        }
                        Text(
                            text = entry.message,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextPrimary
                        )
                        if (entry.idempotencyKey != null) {
                            Text(
                                text = "Key: ${entry.idempotencyKey}",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveAmberPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    return when {
        bytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }
}
