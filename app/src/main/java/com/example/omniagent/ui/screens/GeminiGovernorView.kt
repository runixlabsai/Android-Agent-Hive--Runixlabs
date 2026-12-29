package com.example.omniagent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.omniagent.data.model.InstructionRecipeEntity
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@Composable
fun GeminiGovernorView(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val governorState by viewModel.governorState.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isGeminiAnalyzing.collectAsStateWithLifecycle()
    val recipes by viewModel.filteredInstructionRecipes.collectAsStateWithLifecycle()
    val allRecipes by viewModel.allInstructionRecipes.collectAsStateWithLifecycle()
    val searchQuery by viewModel.recipeSearchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.recipeCategoryFilter.collectAsStateWithLifecycle()
    val recentReports by viewModel.recentRemediationReports.collectAsStateWithLifecycle()

    var synthesisPrompt by remember { mutableStateOf("") }
    var synthesisCategory by remember { mutableStateOf("REMEDIATION_SCRIPT") }
    var expandedRecipeId by remember { mutableStateOf<Long?>(null) }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareMarkdown(title: String, markdown: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Markdown"))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("gemini_governor_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Gemini Intelligence Governor Header Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("gemini_governor_banner")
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(HiveCyanAccent)
                            )
                            Column {
                                Text(
                                    text = "GEMINI INTELLIGENCE GOVERNOR",
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveCyanAccent
                                )
                                Text(
                                    text = "Model: ${governorState.activeModel} • ${if (governorState.apiKeyConfigured) "LIVE CLOUD + EDGE" else "DETERMINISTIC EDGE CORE"}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextSecondary
                                )
                            }
                        }

                        Surface(
                            color = HiveEmeraldGreen.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${allRecipes.size} RECIPES",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveEmeraldGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = governorState.latestAIAnalysis,
                        fontSize = 11.sp,
                        color = HiveTextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill(
                            label = "SCRIPTS RUN",
                            value = "${governorState.totalScriptsExecuted}",
                            accent = HiveAmberPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = "SELF-HEALED",
                            value = "${governorState.totalSelfHealedIncidents}",
                            accent = HiveEmeraldGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = "EXECUTABLE",
                            value = "${allRecipes.count { it.isExecutableRemediation }}",
                            accent = HiveCyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Synthesize New Code / Remediation Script On-The-Fly
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceCard),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("gemini_recipe_synthesizer_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "SYNTHESIZE REMEDIATION OR INSTRUCTION RECIPE",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveAmberPrimary
                        )
                    }

                    OutlinedTextField(
                        value = synthesisPrompt,
                        onValueChange = { synthesisPrompt = it },
                        placeholder = {
                            Text(
                                "e.g. Create an idempotent WAL backup script with flock mutex...",
                                fontSize = 12.sp,
                                color = HiveTextMuted
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_recipe_prompt_input"),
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
                        shape = RoundedCornerShape(8.dp),
                        minLines = 2
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (synthesisPrompt.isNotBlank()) {
                                    viewModel.synthesizeCodeRecipeWithGemini(synthesisPrompt, synthesisCategory)
                                    synthesisPrompt = ""
                                }
                            },
                            enabled = !isAnalyzing && synthesisPrompt.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HiveAmberPrimary,
                                contentColor = HiveObsidian
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_synthesize_recipe")
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    color = HiveObsidian,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Synthesizing...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Synthesize & Persist", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.openCommandPalette() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                            border = BorderStroke(1.dp, HiveCyanAccent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_repl_from_governor")
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ctrl+K REPL", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. Search & Category Filter for Database of Code & Informational Instructions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DATABASE OF CODE & INFORMATIONAL INSTRUCTIONS",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveAmberPrimary
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setRecipeSearchQuery(it) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search recipes", tint = HiveTextSecondary) },
                    placeholder = { Text("Search POSIX scripts, PRAGMA rules, runit configs...", fontSize = 12.sp, color = HiveTextMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recipe_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = HiveObsidian,
                        unfocusedContainerColor = HiveObsidian,
                        focusedBorderColor = HiveCyanAccent,
                        unfocusedBorderColor = HiveBorder
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                val categories = listOf(
                    "ALL" to "All",
                    "SQLITE_WAL_MMAP" to "SQLite WAL",
                    "RUNIT_SUPERVISOR" to "Runit",
                    "MCP_PROTOCOL" to "AF_UNIX/MCP",
                    "SNAPDRAGON_AFFINITY" to "Snapdragon",
                    "POSIX_AUTOMATION" to "POSIX",
                    "REMEDIATION_SCRIPT" to "Remediation"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { (catKey, label) ->
                        val selected = selectedCategory == catKey
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setRecipeCategoryFilter(catKey) },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HiveCyanAccent,
                                selectedLabelColor = HiveObsidian,
                                containerColor = HiveSurfaceDark,
                                labelColor = HiveTextSecondary
                            )
                        )
                    }
                }
            }
        }

        // 4. Recipe Cards
        items(recipes, key = { it.recipeKey }) { recipe ->
            val isExpanded = expandedRecipeId == recipe.id
            InstructionRecipeCard(
                recipe = recipe,
                isExpanded = isExpanded,
                onToggleExpand = {
                    expandedRecipeId = if (isExpanded) null else recipe.id
                },
                onExecute = { viewModel.executeRemediationRecipe(recipe) },
                onCopyCode = { copyToClipboard(recipe.title, recipe.codeSnippet) },
                onShare = {
                    shareMarkdown(
                        recipe.title,
                        com.example.omniagent.data.repository.HiveRepository.formatRecipeMarkdown(recipe)
                    )
                },
                onDelete = { viewModel.deleteInstructionRecipe(recipe.id) }
            )
        }

        // 5. Recent Automated Remediation Execution Audit Log
        if (recentReports.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT REMEDIATION EXECUTIONS (${recentReports.size})",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveEmeraldGreen,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(recentReports.take(5)) { report ->
                Surface(
                    color = HiveObsidian,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (report.isSuccess) HiveEmeraldGreen.copy(alpha = 0.45f) else HiveCrimsonRed.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = report.title,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (report.isSuccess) HiveEmeraldGreen else HiveCrimsonRed
                            )
                            Text(
                                text = "RC=${report.returnCode}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveTextMuted
                            )
                        }
                        Text(
                            text = report.executionLog,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextSecondary,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HiveObsidian,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HiveBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = HiveTextMuted
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun InstructionRecipeCard(
    recipe: InstructionRecipeEntity,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onExecute: () -> Unit,
    onCopyCode: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (recipe.governingTier == "GEMINI_SYNTHESIZED") HiveCyanAccent.copy(alpha = 0.5f) else HiveBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recipe_card_${recipe.recipeKey}")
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = HiveAmberPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = recipe.category,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveAmberPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = HiveCyanAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = recipe.governingTier,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveCyanAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse recipe" else "Expand recipe",
                        tint = HiveTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = recipe.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = HiveTextPrimary
            )

            Text(
                text = recipe.summary,
                fontSize = 11.sp,
                color = HiveTextSecondary
            )

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Code Snippet Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HiveObsidian, RoundedCornerShape(8.dp))
                            .border(1.dp, HiveBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PRODUCTION SCRIPT / CODE",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = HiveCyanAccent
                        )
                        Text(
                            text = recipe.codeSnippet,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveTextPrimary,
                            lineHeight = 14.sp
                        )
                    }

                    // Informational Instructions & Idempotency Proof
                    Surface(
                        color = HiveSurfaceCard,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "INFORMATIONAL INSTRUCTIONS",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveAmberPrimary
                            )
                            Text(
                                text = recipe.informationalInstructions,
                                fontSize = 11.sp,
                                color = HiveTextSecondary
                            )
                            HorizontalDivider(color = HiveBorder, modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = "Idempotency Proof: ${recipe.idempotencyVerificationRule}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveEmeraldGreen
                            )
                        }
                    }
                }
            }

            // Action Row (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (recipe.isExecutableRemediation) {
                    Button(
                        onClick = onExecute,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HiveEmeraldGreen,
                            contentColor = HiveObsidian
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_exec_recipe_${recipe.recipeKey}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run Remediation", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                } else {
                    Text(
                        text = "Reference Pattern",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopyCode) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy script",
                            tint = HiveCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("btn_share_recipe_${recipe.recipeKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Markdown",
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (recipe.governingTier == "GEMINI_SYNTHESIZED") {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete synthesized recipe",
                                tint = HiveCrimsonRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
