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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.omniagent.data.model.QuetzalcoatlConfig
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuetzalcoatlMcpScreen(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val quetzalcoatlConfig by viewModel.quetzalcoatlConfig.collectAsStateWithLifecycle()
    val mcpTools = viewModel.mcpTools
    val selectedTool by viewModel.selectedMcpTool.collectAsStateWithLifecycle()
    val argumentsJson by viewModel.mcpArgumentsJson.collectAsStateWithLifecycle()
    val executionResult by viewModel.mcpExecutionResult.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecutingMcp.collectAsStateWithLifecycle()

    var showConfigDialog by remember { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    var subTab by remember { mutableStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("quetzalcoatl_mcp_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUETZALCOATL_V4 & MCP HUB",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Surface(
                    color = HiveCyanAccent.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "MCP v2024-11-05",
                        color = HiveCyanAccent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Model Context Protocol client/server orchestration, persistent SQLite memory brain, and self-healing intelligence.",
                style = MaterialTheme.typography.bodySmall,
                color = HiveTextSecondary
            )
        }

        // Segmented Sub-Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                0 to ("MCP Client & Hive" to Icons.Default.Hub),
                1 to ("Gemini & Code DB" to Icons.Default.AutoAwesome),
                2 to ("Memories Brain" to Icons.Default.Psychology),
                3 to ("Auto-Troubleshoot" to Icons.Default.Healing),
                4 to ("Server & QZ4" to Icons.Default.Terminal)
            )
            tabs.forEach { (index, pair) ->
                val (title, icon) = pair
                val isSelected = subTab == index
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { subTab = index }
                        .testTag("mcp_subtab_$index"),
                    color = if (isSelected) HiveAmberPrimary else HiveSurfaceDark,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSelected) HiveAmberPrimary else HiveDividerColor
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isSelected) HiveObsidian else HiveTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isSelected) HiveObsidian else HiveTextPrimary
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (subTab) {
                0 -> McpClientOrchestratorView(viewModel = viewModel)
                1 -> GeminiGovernorView(viewModel = viewModel)
                2 -> PersistentMemoriesView(viewModel = viewModel)
                3 -> AutoTroubleshootView(viewModel = viewModel)
                4 -> QuetzalcoatlServerView(
                    viewModel = viewModel,
                    quetzalcoatlConfig = quetzalcoatlConfig,
                    mcpTools = mcpTools,
                    selectedTool = selectedTool,
                    argumentsJson = argumentsJson,
                    executionResult = executionResult,
                    isExecuting = isExecuting,
                    onShowConfigDialog = { showConfigDialog = true },
                    onCopy = { label, text -> copyToClipboard(label, text) }
                )
            }
        }
    }

    // Configuration Dialog
    if (showConfigDialog) {
        var tempSocket by remember { mutableStateOf(quetzalcoatlConfig.endpointSocket) }
        var tempPort by remember { mutableStateOf(quetzalcoatlConfig.loopbackPort.toString()) }
        var tempSalt by remember { mutableStateOf(quetzalcoatlConfig.idempotencySalt) }

        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = {
                Text(
                    "Quetzalcoatl_v4 Coordinates",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveAmberPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tempSocket,
                        onValueChange = { tempSocket = it },
                        label = { Text("UDS Socket Path") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempPort,
                        onValueChange = { tempPort = it },
                        label = { Text("Loopback Port") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempSalt,
                        onValueChange = { tempSalt = it },
                        label = { Text("Idempotency Salt") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateQuetzalcoatlConfig(
                            quetzalcoatlConfig.copy(
                                endpointSocket = tempSocket,
                                loopbackPort = tempPort.toIntOrNull() ?: 8765,
                                idempotencySalt = tempSalt
                            )
                        )
                        showConfigDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary)
                ) {
                    Text("Apply Coordinates", color = HiveObsidian, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) {
                    Text("Cancel", color = HiveTextSecondary)
                }
            },
            containerColor = HiveSurfaceDark
        )
    }
}

@Composable
fun QuetzalcoatlServerView(
    viewModel: HiveViewModel,
    quetzalcoatlConfig: QuetzalcoatlConfig,
    mcpTools: List<com.example.omniagent.data.model.McpToolDefinition>,
    selectedTool: com.example.omniagent.data.model.McpToolDefinition,
    argumentsJson: String,
    executionResult: com.example.omniagent.data.model.McpExecutionResult?,
    isExecuting: Boolean,
    onShowConfigDialog: () -> Unit,
    onCopy: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "QUETZALCOATL_V4 & MCP HUB",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = HiveAmberPrimary
                    )
                    Surface(
                        color = HiveCyanAccent.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "MCP v2024-11-05",
                            color = HiveCyanAccent,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "Quetzalcoatl_v4 host agent extension layer & Model Context Protocol JSON-RPC 2.0 tool provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HiveTextSecondary
                )
            }
        }

        // Quetzalcoatl_v4 Extension Bridge Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("quetzalcoatl_bridge_card")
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(HiveStatusRunning, CircleShape)
                            )
                            Text(
                                text = "Quetzalcoatl_v4 Extension Node",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = HiveTextPrimary
                            )
                        }

                        Surface(
                            color = HiveStatusRunning.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "LINKED (${quetzalcoatlConfig.lastPingLatencyMs}ms)",
                                color = HiveStatusRunning,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Mode Selection Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "INTEGRATION MODE",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextMuted,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val modes = listOf(
                                "MCP_TOOL_PROVIDER" to "MCP Tools",
                                "AUTONOMOUS_EDGE" to "Edge Node",
                                "HYBRID_IPC" to "Hybrid IPC"
                            )
                            modes.forEach { (modeKey, label) ->
                                val isSelected = quetzalcoatlConfig.extensionMode == modeKey
                                OutlinedButton(
                                    onClick = {
                                        viewModel.updateQuetzalcoatlConfig(
                                            quetzalcoatlConfig.copy(extensionMode = modeKey)
                                        )
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSelected) HiveAmberPrimary.copy(alpha = 0.2f) else Color.Transparent,
                                        contentColor = if (isSelected) HiveAmberPrimary else HiveTextSecondary
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSelected) HiveAmberPrimary else HiveBorder
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // Endpoint & Socket Coordinates
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HiveObsidian, RoundedCornerShape(8.dp))
                            .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "UDS Socket:", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(text = quetzalcoatlConfig.endpointSocket, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveCyanAccent)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Loopback URL:", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(text = "http://127.0.0.1:${quetzalcoatlConfig.loopbackPort}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveTextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Idempotency Salt:", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveTextMuted)
                            Text(text = quetzalcoatlConfig.idempotencySalt, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HiveAmberPrimary)
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.pingQuetzalcoatl() },
                            colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("ping_quetzalcoatl_button")
                        ) {
                            Icon(Icons.Default.NetworkPing, contentDescription = "Ping", tint = HiveObsidian, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ping Bridge", color = HiveObsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { viewModel.executeQuetzalcoatlHook("HEARTBEAT_SYNC") },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveCyanAccent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("trigger_hook_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sync", tint = HiveCyanAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Lifecycle", color = HiveCyanAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Model Context Protocol (MCP) Tool Console
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("mcp_tool_console_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "MCP TOOL COMPATIBILITY SANDBOX",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextPrimary
                            )
                            Text(
                                text = "Execute JSON-RPC 2.0 tools with real Room persistence and zero mock layers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HiveTextSecondary
                            )
                        }

                        IconButton(
                            onClick = onShowConfigDialog,
                            modifier = Modifier.testTag("open_mcp_config_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "MCP Config", tint = HiveAmberPrimary)
                        }
                    }

                    // Horizontal Tool Selector Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "REGISTERED MCP TOOLS (${mcpTools.size})",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextMuted,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            mcpTools.forEach { tool ->
                                val isSelected = selectedTool.name == tool.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.selectMcpTool(tool) },
                                    label = {
                                        Text(
                                            text = tool.name,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = HiveAmberPrimary,
                                        selectedLabelColor = HiveObsidian,
                                        containerColor = HiveSurfaceCard,
                                        labelColor = HiveTextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = HiveBorder,
                                        selectedBorderColor = HiveAmberPrimary
                                    )
                                )
                            }
                        }
                    }

                    // Tool Description & Schema Info
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HiveObsidian, RoundedCornerShape(8.dp))
                            .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedTool.name,
                                fontWeight = FontWeight.Bold,
                                color = HiveAmberPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                            Surface(
                                color = HiveSurfaceCard,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = selectedTool.category,
                                    fontSize = 10.sp,
                                    color = HiveCyanAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = selectedTool.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = HiveTextSecondary
                        )
                    }

                    // JSON Arguments Editor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "JSON-RPC 'arguments' OBJECT",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextMuted,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "f(f(x)) = f(x) IDEMPOTENT",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveStatusRunning,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedTextField(
                            value = argumentsJson,
                            onValueChange = { viewModel.updateMcpArguments(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 100.dp)
                                .testTag("mcp_arguments_input"),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = HiveTextPrimary
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = HiveObsidian,
                                unfocusedContainerColor = HiveObsidian,
                                focusedBorderColor = HiveAmberPrimary,
                                unfocusedBorderColor = HiveBorder
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    // Dispatch Button
                    Button(
                        onClick = { viewModel.executeMcpToolCall() },
                        enabled = !isExecuting,
                        colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("execute_mcp_button")
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                color = HiveObsidian,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Dispatching MCP RPC...", color = HiveObsidian, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute", tint = HiveObsidian)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Execute '${selectedTool.name}' (JSON-RPC 2.0)",
                                color = HiveObsidian,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Execution Result Card
                    executionResult?.let { result ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HiveObsidian, RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (result.isError) MaterialTheme.colorScheme.error else HiveStatusRunning.copy(alpha = 0.5f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (result.isError) Icons.Default.Error else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (result.isError) MaterialTheme.colorScheme.error else HiveStatusRunning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (result.isError) "RPC ERROR" else "JSON-RPC 2.0 RESULT",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (result.isError) MaterialTheme.colorScheme.error else HiveStatusRunning
                                    )
                                    Text(
                                        text = "${result.latencyMs}ms",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HiveTextMuted
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { onCopy("MCP Response", result.responseJson) },
                                        modifier = Modifier.testTag("copy_mcp_response_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = HiveTextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.dismissMcpResult() }
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = HiveTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Text(
                                text = result.responseJson,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = HiveTextPrimary,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        // Export & Claude/Cursor/Quetzalcoatl Integration Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("mcp_export_card")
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
                        Text(
                            text = "MCP CLIENT CONFIGURATION",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextPrimary
                        )

                        TextButton(
                            onClick = {
                                onCopy("MCP Config JSON", viewModel.getMcpClientConfigJson())
                            },
                            modifier = Modifier.testTag("copy_mcp_config_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = HiveAmberPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy Config", color = HiveAmberPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Plug this into Quetzalcoatl_v4, Claude Desktop, or Cursor to give your AI assistants direct access to the Snapdragon 8 Gen 2 edge hive:",
                        style = MaterialTheme.typography.bodySmall,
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
                            text = viewModel.getMcpClientConfigJson(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = HiveCyanAccent,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}
