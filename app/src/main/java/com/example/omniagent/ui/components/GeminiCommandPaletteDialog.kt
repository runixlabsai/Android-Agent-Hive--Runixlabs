package com.example.omniagent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.omniagent.data.model.CommandPaletteResult
import com.example.ui.theme.*

/**
 * Global Gemini Edge Command Palette & REPL HUD (callable via Ctrl+K in Samsung DeX or TopBar pill).
 * Synthesizes idempotent POSIX Bash remediation scripts from natural language,
 * displays a live unified diff & idempotency proof, and supports 1-stroke Execute & Verify.
 */
@Composable
fun GeminiCommandPaletteDialog(
    isAnalyzing: Boolean,
    result: CommandPaletteResult?,
    onDismiss: () -> Unit,
    onSubmitPrompt: (String) -> Unit,
    onExecuteAndVerify: (saveToDb: Boolean) -> Unit,
    onClearResult: () -> Unit,
    streamingPreview: String = ""
) {
    var promptText by remember { mutableStateOf("") }
    var saveToCodeDb by remember { mutableStateOf(true) }

    val quickCommands = listOf(
        "Free up stale WAL pages and lock 256MB MMAP",
        "Restart failed runit daemons and drain queues",
        "Probe AF_UNIX UDS socket & verify 0600 permissions",
        "Throttle inference to Snapdragon Efficiency cores"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 720.dp)
                .heightIn(max = 680.dp)
                .testTag("gemini_command_palette_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = HiveSurfaceDark,
            border = BorderStroke(1.5.dp, HiveCyanAccent.copy(alpha = 0.7f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = HiveCyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "GEMINI EDGE COMMAND PALETTE",
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveTextPrimary
                                )
                                Surface(
                                    color = HiveAmberPrimary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "Ctrl+K",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = HiveAmberPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Natural language -> Idempotent POSIX script -> Diff & Execute",
                                fontSize = 10.sp,
                                color = HiveTextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_command_palette_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Command Palette",
                            tint = HiveTextSecondary
                        )
                    }
                }

                // Prompt Input Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text(
                                "Ask Gemini to remediate, compact WAL, tune affinity...",
                                fontSize = 12.sp,
                                color = HiveTextMuted
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_palette_input"),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = HiveTextPrimary
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = HiveObsidian,
                            unfocusedContainerColor = HiveObsidian,
                            focusedBorderColor = HiveCyanAccent,
                            unfocusedBorderColor = HiveBorder
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Button(
                        onClick = {
                            if (promptText.isNotBlank()) {
                                onSubmitPrompt(promptText.trim())
                            }
                        },
                        enabled = !isAnalyzing && promptText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HiveCyanAccent,
                            contentColor = HiveObsidian
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("command_palette_synthesize_button")
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                color = HiveObsidian,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Synthesize", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Synthesize", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                // Quick-Action Natural Language Suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickCommands.forEachIndexed { idx, cmd ->
                        SuggestionChip(
                            onClick = {
                                promptText = cmd
                                onSubmitPrompt(cmd)
                            },
                            label = {
                                Text(
                                    text = cmd,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextPrimary
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = HiveSurfaceCard
                            ),
                            border = BorderStroke(1.dp, HiveBorder),
                            modifier = Modifier.testTag("palette_quick_chip_$idx")
                        )
                    }
                }

                // Live SSE Streaming Preview while synthesizing
                if (isAnalyzing && streamingPreview.isNotBlank()) {
                    Surface(
                        color = HiveObsidian,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("command_palette_streaming_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "STREAMING RESPONSE (SSE)...",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveCyanAccent
                            )
                            Text(
                                text = streamingPreview,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextPrimary,
                                maxLines = 8,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }

                // Synthesized Script, Diff Viewer, & Single-Stroke Execute Panel
                if (result != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = HiveSurfaceCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = result.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HiveAmberPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onClearResult) {
                                        Text("Clear", fontSize = 11.sp, color = HiveTextSecondary)
                                    }
                                }

                                Text(
                                    text = result.explanation,
                                    fontSize = 11.sp,
                                    color = HiveTextSecondary
                                )

                                // State Diff Preview
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(HiveObsidian, RoundedCornerShape(8.dp))
                                        .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "STATE TRANSITION DIFF",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = HiveTextMuted
                                    )
                                    result.diffPreview.lines().forEach { line ->
                                        val color = when {
                                            line.startsWith("+") && !line.startsWith("+++") -> HiveEmeraldGreen
                                            line.startsWith("-") && !line.startsWith("---") -> HiveCrimsonRed
                                            else -> HiveTextSecondary
                                        }
                                        Text(
                                            text = line,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = color
                                        )
                                    }
                                }

                                // Generated POSIX Bash Script
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(HiveObsidian, RoundedCornerShape(8.dp))
                                        .border(1.dp, HiveCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "GENERATED IDEMPOTENT BASH SCRIPT",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = HiveCyanAccent
                                    )
                                    Text(
                                        text = result.bashScript,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HiveTextPrimary,
                                        lineHeight = 14.sp
                                    )
                                }

                                Text(
                                    text = "Idempotency Proof: ${result.idempotencyProof}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveEmeraldGreen
                                )

                                // Save toggle + Execute & Verify button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = saveToCodeDb,
                                            onCheckedChange = { saveToCodeDb = it },
                                            colors = CheckboxDefaults.colors(checkedColor = HiveAmberPrimary)
                                        )
                                        Text(
                                            text = "Persist to Code DB",
                                            fontSize = 11.sp,
                                            color = HiveTextSecondary
                                        )
                                    }

                                    Button(
                                        onClick = { onExecuteAndVerify(saveToCodeDb) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = HiveEmeraldGreen,
                                            contentColor = HiveObsidian
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("command_palette_execute_button")
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (result.isExecuted) "Re-Run (Idempotent)" else "Execute & Verify",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                // Live Verification Output
                                if (result.isExecuted && result.executionOutput.isNotBlank()) {
                                    Surface(
                                        color = HiveObsidian,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, HiveEmeraldGreen.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "VERIFIED EXECUTION OUTPUT",
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = HiveEmeraldGreen
                                            )
                                            Text(
                                                text = result.executionOutput,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HiveTextPrimary,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
