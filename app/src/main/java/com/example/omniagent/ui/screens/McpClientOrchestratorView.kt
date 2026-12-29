package com.example.omniagent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.omniagent.data.model.HivePipelineStep
import com.example.omniagent.data.model.McpServerEndpoint
import com.example.omniagent.data.model.McpToolDefinition
import com.example.omniagent.data.model.SseConnectionStatus
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@Composable
fun McpClientOrchestratorView(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val endpoints by viewModel.clientEndpoints.collectAsStateWithLifecycle()
    val selectedEndpoint by viewModel.selectedClientEndpoint.collectAsStateWithLifecycle()
    val recentCalls by viewModel.recentClientCalls.collectAsStateWithLifecycle()
    val activePipeline by viewModel.activePipeline.collectAsStateWithLifecycle()
    val isPipelineRunning by viewModel.isPipelineRunning.collectAsStateWithLifecycle()
    val sseState by viewModel.sseStreamState.collectAsStateWithLifecycle()
    val strictLiveMode by viewModel.strictLiveMode.collectAsStateWithLifecycle()
    val lanPeers by viewModel.lanPeers.collectAsStateWithLifecycle()
    val isDiscoveringLan by viewModel.isDiscoveringLan.collectAsStateWithLifecycle()
    val isAdvertisingLan by viewModel.isAdvertisingLan.collectAsStateWithLifecycle()
    val lanDiscoveryStatus by viewModel.lanDiscoveryStatus.collectAsStateWithLifecycle()

    var selectedToolToInvoke by remember { mutableStateOf<McpToolDefinition?>(null) }
    var invokeArgumentsJson by remember { mutableStateOf("") }
    var pipelineTaskDescription by remember { mutableStateOf("Deploy idempotent Termux worker and synchronize Quetzalcoatl state") }
    var showEndpointDialog by remember { mutableStateOf(false) }
    var editingEndpoint by remember { mutableStateOf<McpServerEndpoint?>(null) }

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("mcp_client_orchestrator_view"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Hub, contentDescription = null, tint = HiveCyanAccent)
                            Text(
                                text = "MCP CLIENT & HIVE ORCHESTRATOR",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent
                            )
                        }
                        Surface(
                            color = HiveCyanAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "ACTIVE CLIENT",
                                color = HiveCyanAccent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Allows Android to initiate MCP connections to external agent daemons, discover remote tools, execute RPCs, and orchestrate multi-agent pipelines with persistent memories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "STRICT LIVE MODE",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (strictLiveMode) HiveAmberPrimary else HiveTextPrimary
                            )
                            Text(
                                text = if (strictLiveMode) "Fail fast when daemon is offline (no standby bridge)" else "Allow deterministic BRIDGE_STANDBY fallback",
                                fontSize = 10.sp,
                                color = HiveTextSecondary
                            )
                        }
                        Switch(
                            checked = strictLiveMode,
                            onCheckedChange = { viewModel.toggleStrictLiveMode(it) },
                            modifier = Modifier.testTag("switch_strict_live_mode")
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "mDNS LAN: $lanDiscoveryStatus",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        OutlinedButton(
                            onClick = {
                                if (isDiscoveringLan) viewModel.stopLanDiscovery() else viewModel.startLanDiscovery()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_discover_lan_peers")
                        ) {
                            Icon(Icons.Default.WifiFind, contentDescription = "Discover LAN MCP peers", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isDiscoveringLan) "Stop Scan" else "Discover LAN", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        OutlinedButton(
                            onClick = {
                                if (isAdvertisingLan) viewModel.stopLanAdvertising() else viewModel.startLanAdvertising()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_advertise_lan_node")
                        ) {
                            Text(
                                text = if (isAdvertisingLan) "Stop Advertise" else "Advertise Node",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isAdvertisingLan) HiveEmeraldGreen else HiveCyanAccent
                            )
                        }
                        }
                    }
                    if (lanPeers.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            lanPeers.forEach { peer ->
                                Surface(
                                    color = HiveObsidian,
                                    shape = RoundedCornerShape(6.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(peer.serviceName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HiveTextPrimary, fontFamily = FontFamily.Monospace)
                                            Text(peer.transportUri, fontSize = 10.sp, color = HiveCyanAccent, fontFamily = FontFamily.Monospace)
                                        }
                                        TextButton(
                                            onClick = { viewModel.registerLanPeer(peer) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Register", fontSize = 11.sp, color = HiveEmeraldGreen, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Registered Remote Server Endpoints
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TARGET MCP SERVER ENDPOINTS",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveAmberPrimary
                    )
                    TextButton(
                        onClick = {
                            editingEndpoint = null
                            showEndpointDialog = true
                        },
                        modifier = Modifier.testTag("btn_add_custom_endpoint")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add custom MCP endpoint",
                            tint = HiveCyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add Endpoint",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveCyanAccent
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    endpoints.forEach { ep ->
                        val isSelected = ep.id == selectedEndpoint.id
                        Surface(
                            modifier = Modifier
                                .clickable { viewModel.selectClientEndpoint(ep.id) }
                                .testTag("endpoint_chip_${ep.id}"),
                            color = if (isSelected) HiveCyanAccent.copy(alpha = 0.2f) else HiveSurfaceDark,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) HiveCyanAccent else HiveDividerColor
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (ep.isConnected) HiveEmeraldGreen else HiveAmberPrimary)
                                    )
                                    Text(
                                        text = ep.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isSelected) HiveCyanAccent else HiveTextPrimary
                                    )
                                }
                                Text(
                                    text = "${ep.transportType} • ${ep.pingLatencyMs}ms",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Endpoint Detail Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveDividerColor)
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
                        Column {
                            Text(
                                text = selectedEndpoint.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextPrimary
                            )
                            Text(
                                text = "URI: ${selectedEndpoint.targetUri}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent
                            )
                        }

                        Button(
                            onClick = { viewModel.discoverEndpointTools(selectedEndpoint.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = HiveCyanAccent, contentColor = HiveObsidian),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("btn_discover_tools")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Tools", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Metadata row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Server: ${selectedEndpoint.serverName} (v${selectedEndpoint.serverVersion})",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Tools: ${selectedEndpoint.discoveredTools.size} | Resources: ${selectedEndpoint.discoveredResources.size}",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveAmberPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (selectedEndpoint.isCustom) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedEndpoint.hasAuthToken) {
                                Surface(
                                    color = HiveEmeraldGreen.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "TOKEN AES-GCM",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = HiveEmeraldGreen,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    editingEndpoint = selectedEndpoint
                                    showEndpointDialog = true
                                },
                                modifier = Modifier.testTag("btn_edit_custom_endpoint")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit custom endpoint", tint = HiveCyanAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", fontSize = 11.sp, color = HiveCyanAccent)
                            }
                            TextButton(
                                onClick = { viewModel.deleteCustomMcpEndpoint(selectedEndpoint.id) },
                                modifier = Modifier.testTag("btn_delete_custom_endpoint")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete custom endpoint", tint = HiveCrimsonRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", fontSize = 11.sp, color = HiveCrimsonRed)
                            }
                        }
                    }
                }
            }
        }

        if (showEndpointDialog) {
            item {
                var epName by remember(editingEndpoint) { mutableStateOf(editingEndpoint?.name ?: "") }
                var epUri by remember(editingEndpoint) { mutableStateOf(editingEndpoint?.targetUri ?: "http://127.0.0.1:8765") }
                var epToken by remember(editingEndpoint) { mutableStateOf("") }
                var epCertPin by remember(editingEndpoint) { mutableStateOf(editingEndpoint?.certPinSha256 ?: "") }
                var epTransport by remember(editingEndpoint) {
                    mutableStateOf(
                        editingEndpoint?.transportType ?: com.example.omniagent.data.model.McpTransportType.HTTP_LOOPBACK
                    )
                }
                AlertDialog(
                    onDismissRequest = { showEndpointDialog = false },
                    containerColor = HiveSurfaceDark,
                    title = {
                        Text(
                            text = if (editingEndpoint == null) "Add Custom MCP Endpoint" else "Edit Custom MCP Endpoint",
                            color = HiveCyanAccent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = epName,
                                onValueChange = { epName = it },
                                label = { Text("Endpoint Name", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_endpoint_name")
                            )
                            OutlinedTextField(
                                value = epUri,
                                onValueChange = { epUri = it },
                                label = { Text("URI or Socket Path", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_endpoint_uri")
                            )
                            OutlinedTextField(
                                value = epToken,
                                onValueChange = { epToken = it },
                                label = {
                                    Text(
                                        if (editingEndpoint?.hasAuthToken == true) "New Bearer Token (leave blank to keep)" else "Optional Bearer Token (AES-GCM)",
                                        fontSize = 10.sp
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_endpoint_token")
                            )
                            OutlinedTextField(
                                value = epCertPin,
                                onValueChange = { epCertPin = it },
                                label = { Text("Optional SHA-256 Cert Pin (https://)", fontSize = 10.sp) },
                                placeholder = { Text("sha256/...", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_endpoint_cert_pin")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    com.example.omniagent.data.model.McpTransportType.HTTP_LOOPBACK to "HTTP",
                                    com.example.omniagent.data.model.McpTransportType.HTTP_SSE to "SSE",
                                    com.example.omniagent.data.model.McpTransportType.UNIX_DOMAIN_SOCKET to "UDS"
                                ).forEach { (type, label) ->
                                    FilterChip(
                                        selected = epTransport == type,
                                        onClick = { epTransport = type },
                                        label = { Text(label, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (epUri.isNotBlank()) {
                                    viewModel.saveCustomMcpEndpoint(
                                        id = editingEndpoint?.id,
                                        name = epName,
                                        transportType = epTransport,
                                        targetUri = epUri,
                                        authToken = epToken,
                                        certPinSha256 = epCertPin
                                    )
                                    showEndpointDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HiveCyanAccent, contentColor = HiveObsidian),
                            modifier = Modifier.testTag("btn_save_custom_endpoint")
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEndpointDialog = false }) {
                            Text("Cancel", color = HiveTextSecondary)
                        }
                    }
                )
            }
        }

        // 1b. Streaming HTTP SSE Live Transport Control Card
        item {
            val isStreamActive = sseState.status != SseConnectionStatus.DISCONNECTED
            val statusColor = when (sseState.status) {
                SseConnectionStatus.CONNECTED -> HiveEmeraldGreen
                SseConnectionStatus.CONNECTING, SseConnectionStatus.RECONNECTING -> HiveAmberPrimary
                SseConnectionStatus.DISCONNECTED -> HiveTextMuted
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("sse_stream_card")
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = "HTTP SSE STREAM • ${sseState.status.name}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                            Text(
                                text = "Events: ${sseState.eventsReceived} • Attempt: ${sseState.reconnectAttempt} • Backoff: ${sseState.nextBackoffMs}ms",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextSecondary
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (isStreamActive) {
                                    viewModel.disconnectSseStream()
                                } else {
                                    viewModel.connectSseStream(selectedEndpoint.id)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isStreamActive) HiveCrimsonRed else HiveEmeraldGreen
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isStreamActive) HiveCrimsonRed else HiveEmeraldGreen
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_sse_stream")
                        ) {
                            Text(
                                text = if (isStreamActive) "Stop SSE" else "Connect SSE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (sseState.lastEventPreview.isNotBlank()) {
                        Text(
                            text = "Last [${sseState.lastEventType}]: ${sseState.lastEventPreview}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent
                        )
                    } else if (!sseState.lastError.isNullOrBlank()) {
                        Text(
                            text = "Status: ${sseState.lastError}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveAmberPrimary
                        )
                    }
                }
            }
        }

        // 2. Discovered Tools from Remote Endpoint
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DISCOVERED MCP TOOLS ON '${selectedEndpoint.name.uppercase()}'",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveAmberPrimary
                )

                if (selectedEndpoint.discoveredTools.isEmpty()) {
                    Surface(
                        color = HiveSurfaceDark,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No tools indexed yet. Tap 'Sync Tools' above to initiate JSON-RPC tools/list discovery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HiveTextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedEndpoint.discoveredTools.forEach { tool ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, HiveDividerColor)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Build, contentDescription = null, tint = HiveAmberPrimary, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = tool.name,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                color = HiveTextPrimary
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                selectedToolToInvoke = tool
                                                invokeArgumentsJson = tool.defaultArgsJson
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary, contentColor = HiveObsidian),
                                            shape = RoundedCornerShape(4.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("btn_invoke_${tool.name}")
                                        ) {
                                            Text("Call Tool", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Text(
                                        text = tool.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HiveTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Hive Multi-Agent Orchestration Pipeline Runner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.4f))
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
                            Icon(Icons.Default.AccountTree, contentDescription = null, tint = HiveAmberPrimary)
                            Text(
                                text = "HIVE MULTI-AGENT ORCHESTRATOR",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveAmberPrimary
                            )
                        }
                        if (isPipelineRunning) {
                            CircularProgressIndicator(color = HiveAmberPrimary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }

                    Text(
                        text = "Orchestrates multi-agent execution across Quetzalcoatl, Termux POSIX, Llama.cpp, and Local Hive nodes, automatically injecting context from Persistent Memories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextSecondary
                    )

                    OutlinedTextField(
                        value = pipelineTaskDescription,
                        onValueChange = { pipelineTaskDescription = it },
                        label = { Text("Multi-Agent Goal / Task", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pipeline_goal_input"),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = HiveTextPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HiveAmberPrimary,
                            unfocusedBorderColor = HiveDividerColor,
                            focusedLabelColor = HiveAmberPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Button(
                        onClick = {
                            viewModel.runOrchestratedPipeline(
                                pipelineName = "Edge Deploy & Audit Pipeline",
                                taskDescription = pipelineTaskDescription
                            )
                        },
                        enabled = !isPipelineRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary, contentColor = HiveObsidian),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_run_hive_pipeline")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPipelineRunning) "Orchestrating Hive Agents..." else "Execute 4-Step Multi-Agent Pipeline",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Active Pipeline Stepper Display
                    activePipeline?.let { plan ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HiveCardDark, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = plan.name,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = HiveTextPrimary
                                )
                                Surface(
                                    color = if (plan.status == "COMPLETED") HiveEmeraldGreen.copy(alpha = 0.2f) else HiveAmberPrimary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = plan.status,
                                        color = if (plan.status == "COMPLETED") HiveEmeraldGreen else HiveAmberPrimary,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = plan.description,
                                fontSize = 11.sp,
                                color = HiveCyanAccent,
                                fontFamily = FontFamily.Monospace
                            )

                            HorizontalDivider(color = HiveDividerColor, thickness = 1.dp)

                            plan.steps.forEach { step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = when (step.status) {
                                            "COMPLETED" -> HiveEmeraldGreen
                                            "RUNNING" -> HiveAmberPrimary
                                            "FAILED" -> HiveCrimsonRed
                                            else -> HiveTextSecondary.copy(alpha = 0.3f)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${step.stepIndex}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = HiveObsidian
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = step.title,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = HiveTextPrimary
                                        )
                                        Text(
                                            text = "Tool: ${step.toolName} • Target: ${step.targetEndpointId.replace("endpoint-", "")}",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HiveTextSecondary
                                        )
                                        if (step.output.isNotEmpty()) {
                                            Text(
                                                text = "Result: ${step.output.take(120)}...",
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HiveEmeraldGreen
                                            )
                                        }
                                    }

                                    if (step.latencyMs > 0) {
                                        Text(
                                            text = "${step.latencyMs}ms",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HiveCyanAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Recent MCP Client Calls Log
        if (recentCalls.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "RECENT MCP CLIENT INVOCATIONS",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveAmberPrimary
                    )

                    recentCalls.take(4).forEach { call ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveDividerColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${call.endpointName} -> ${call.toolName}",
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = if (call.isError) HiveCrimsonRed else HiveEmeraldGreen
                                    )
                                    Text(
                                        text = "${call.latencyMs}ms",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = HiveCyanAccent
                                    )
                                }
                                val sourceBadgeColor = when (call.transportSource) {
                                    "LIVE_AF_UNIX", "LIVE_HTTP", "IN_PROCESS" -> HiveEmeraldGreen
                                    "LIVE_ERROR" -> HiveCrimsonRed
                                    else -> HiveAmberPrimary
                                }
                                Surface(
                                    color = sourceBadgeColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = call.transportSource,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = sourceBadgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = call.responseContent.take(200),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = HiveTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal to invoke single MCP tool
    selectedToolToInvoke?.let { tool ->
        AlertDialog(
            onDismissRequest = { selectedToolToInvoke = null },
            title = {
                Text(
                    text = "Invoke MCP Tool: ${tool.name}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    color = HiveAmberPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Target Endpoint: ${selectedEndpoint.name}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent
                    )
                    Text(
                        text = tool.description,
                        fontSize = 11.sp,
                        color = HiveTextSecondary
                    )
                    OutlinedTextField(
                        value = invokeArgumentsJson,
                        onValueChange = { invokeArgumentsJson = it },
                        label = { Text("Arguments (JSON)", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.invokeClientTool(selectedEndpoint.id, tool.name, invokeArgumentsJson)
                        selectedToolToInvoke = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary, contentColor = HiveObsidian)
                ) {
                    Text("Execute Call")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedToolToInvoke = null }) {
                    Text("Cancel", color = HiveTextSecondary)
                }
            },
            containerColor = HiveSurfaceDark
        )
    }
}
