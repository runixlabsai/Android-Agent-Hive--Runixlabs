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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.omniagent.data.model.SystemScript
import com.example.omniagent.data.termux.TermuxCommandAdapter
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@Composable
fun BaremetalScriptsScreen(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scripts = viewModel.systemScripts
    val selectedScript by viewModel.selectedScript.collectAsStateWithLifecycle()
    val activeScript = selectedScript ?: scripts.first()
    var isCopied by remember { mutableStateOf(false) }
    var showTermuxConfirmDialog by remember { mutableStateOf(false) }
    val termuxInstalled = remember(context) { TermuxCommandAdapter.isTermuxInstalled(context) }
    val activeScriptSha256 = remember(activeScript.content) {
        TermuxCommandAdapter.computeScriptSha256(activeScript.content)
    }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            kotlinx.coroutines.delay(2000)
            isCopied = false
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("baremetal_scripts_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "BARE-METAL DEPLOYMENT & DAEMONS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HiveAmberPrimary
                )
                Text(
                    text = "Zero-Container, 100% Idempotent Termux Native Blueprints (Snapdragon 8 Gen 2 / DeX)",
                    fontSize = 11.sp,
                    color = HiveTextSecondary
                )
            }
        }

        // Script Selector Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                scripts.forEach { script ->
                    val isSelected = activeScript.id == script.id
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) HiveAmberPrimary else HiveSurfaceCard,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) HiveAmberPrimary else HiveBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.selectScript(script) }
                            .testTag("select_script_${script.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (script.language == "python") Icons.Default.Terminal else Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isSelected) HiveObsidian else HiveCyanAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = script.title,
                                color = if (isSelected) HiveObsidian else HiveTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Invariant Verification Checklist Banner
        item {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = HiveStatusRunning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ARCHITECTURAL INVARIANTS ENFORCED IN THIS SCRIPT:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = HiveStatusRunning
                        )
                    }

                    val invariants = listOf(
                        "RUN-MANY SAFETY" to "Executing N times consecutively yields identical end state (f(f(x)) = f(x)).",
                        "CONVERGENT CONFIGS" to "Declarative templates & existence gates; no blind append (>>).",
                        "POSIX BOUNDARIES" to "\$PREFIX (/data/data/com.termux/files/usr) and \$HOME strictly observed.",
                        "ZERO CONTAINERS" to "Pure bare-metal Termux execution on Snapdragon 8 Gen 2.",
                        "BATTERY SURVIVABILITY" to "Process persistence via termux-wake-lock and POSIX signal traps."
                    )

                    invariants.forEach { (title, desc) ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "[x]",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Column {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextPrimary
                                )
                                Text(
                                    text = desc,
                                    fontSize = 10.sp,
                                    color = HiveTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Script Details & Target Path
        item {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCardElevated),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(HiveBorder))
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
                        Column {
                            Text(
                                text = activeScript.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = HiveTextPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "TARGET PATH: ${activeScript.targetPath}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveAmberPrimary
                            )
                        }

                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText(activeScript.title, activeScript.content)
                                clipboard.setPrimaryClip(clip)
                                isCopied = true
                                Toast.makeText(context, "Copied ${activeScript.title} to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCopied) HiveStatusRunning else HiveAmberPrimary
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("copy_script_button")
                        ) {
                            Icon(
                                imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = HiveObsidian,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isCopied) "COPIED" else "COPY",
                                color = HiveObsidian,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Text(
                        text = activeScript.description,
                        fontSize = 12.sp,
                        color = HiveTextSecondary
                    )

                    Text(
                        text = "IDEMPOTENCY SIGNATURE: ${activeScript.idempotencySignature}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveCyanAccent
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showTermuxConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HiveEmeraldGreen,
                                contentColor = HiveObsidian
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_run_in_termux")
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (termuxInstalled) "RUN IN TERMUX (VERIFY HASH)" else "DISPATCH / SHARE (TERMUX)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Full Script Content Code Box
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HiveObsidian,
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("script_code_viewer")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = activeScript.content,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }

    if (showTermuxConfirmDialog) {
        val preflight = remember(activeScript.content) {
            TermuxCommandAdapter.analyzeScriptPreflight(activeScript.content)
        }
        val riskColor = when (preflight.riskLevel) {
            "HIGH" -> HiveCrimsonRed
            "MEDIUM" -> HiveAmberPrimary
            else -> HiveEmeraldGreen
        }
        AlertDialog(
            onDismissRequest = { showTermuxConfirmDialog = false },
            containerColor = HiveSurfaceDark,
            title = {
                Text(
                    text = "Confirm Script Hash & Dry-Run",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = HiveAmberPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (termuxInstalled) {
                            "Termux detected. Review the dry-run risk check and confirm the SHA-256 digest before dispatching '${activeScript.title}'."
                        } else {
                            "Termux (com.termux) is not installed. Confirming will copy the script and open the Android Share sheet."
                        },
                        fontSize = 11.sp,
                        color = HiveTextSecondary
                    )
                    Surface(
                        color = HiveObsidian,
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, riskColor.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "PRE-FLIGHT RISK: ${preflight.riskLevel} • ${preflight.lineCount} lines • ${preflight.byteSize} B",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = riskColor
                            )
                            preflight.findings.forEach { finding ->
                                Text(
                                    text = "• $finding",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextSecondary
                                )
                            }
                        }
                    }
                    if (preflight.previewLines.isNotEmpty()) {
                        Surface(
                            color = HiveObsidian,
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder)
                        ) {
                            Text(
                                text = "DRY-RUN DIFF PREVIEW:\n" + preflight.previewLines.joinToString("\n"),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveEmeraldGreen,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Surface(
                        color = HiveObsidian,
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HiveBorder)
                    ) {
                        Text(
                            text = "SHA-256:\n$activeScriptSha256",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        com.example.omniagent.data.system.BiometricGate.requireAuth(
                            context = context,
                            title = "Authorize Script Dispatch",
                            subtitle = "Confirm Termux execution for ${activeScript.title}",
                            onAuthorized = {
                                val outcome = TermuxCommandAdapter.dispatchVerifiedScript(
                                    context = context,
                                    title = activeScript.title,
                                    scriptContent = activeScript.content,
                                    confirmedSha256 = activeScriptSha256
                                )
                                Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                                showTermuxConfirmDialog = false
                            },
                            onDenied = { reason ->
                                Toast.makeText(context, reason, Toast.LENGTH_SHORT).show()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HiveEmeraldGreen,
                        contentColor = HiveObsidian
                    ),
                    modifier = Modifier.testTag("btn_confirm_termux_dispatch")
                ) {
                    Text(if (termuxInstalled) "Verify & Execute" else "Copy & Share", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTermuxConfirmDialog = false }) {
                    Text("Cancel", color = HiveTextSecondary)
                }
            }
        )
    }
}
