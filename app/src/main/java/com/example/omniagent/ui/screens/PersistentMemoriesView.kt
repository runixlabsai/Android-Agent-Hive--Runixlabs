package com.example.omniagent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import com.example.omniagent.data.model.HiveMemoryEntity
import com.example.omniagent.ui.HiveViewModel
import com.example.ui.theme.*

@Composable
fun PersistentMemoriesView(
    viewModel: HiveViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val searchBatch by viewModel.memorySearchBatch.collectAsStateWithLifecycle()
    val scoredMemories = searchBatch.results
    val allMemories by viewModel.allMemories.collectAsStateWithLifecycle()
    val searchQuery by viewModel.memorySearchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.memoryCategoryFilter.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareMarkdown(title: String, markdown: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Markdown"))
    }

    val categories = listOf(
        "ALL" to "All Memories",
        "HARDWARE_BASELINE" to "Hardware Baseline",
        "SYSTEM_TOPOLOGY" to "Topology",
        "TROUBLESHOOT_HEURISTIC" to "Troubleshoot Heuristics",
        "AGENT_EXPERIENCE" to "Agent Experiences",
        "USER_INJECTED" to "User Injected"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("persistent_memories_view"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Overview Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = HiveAmberPrimary)
                            Text(
                                text = "PERSISTENT MEMORY BRAIN",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = HiveAmberPrimary
                            )
                        }

                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary, contentColor = HiveObsidian),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_inject_memory")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Inject Knowledge", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Embedded SQLite WAL knowledge store with 256MB MMAP buffer. Preserves episodic agent experiences, auto-troubleshoot heuristics, and Snapdragon architectural baselines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextSecondary
                    )

                    // Stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(color = HiveCardDark, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Total: ${allMemories.size} Memories",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveCyanAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = HiveCardDark, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Pinned: ${allMemories.count { it.isPinned }}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveAmberPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = HiveCardDark, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Recall: ${searchBatch.latencyMicros}µs",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HiveEmeraldGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Search Bar & Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setMemorySearchQuery(it) },
                    placeholder = { Text("Search knowledge, tags, heuristics...", fontSize = 12.sp, fontFamily = FontFamily.Monospace) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HiveTextSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setMemorySearchQuery("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = HiveTextSecondary)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_search_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HiveAmberPrimary,
                        unfocusedBorderColor = HiveDividerColor
                    ),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = HiveTextPrimary)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { (catKey, catLabel) ->
                        val isSelected = catKey == selectedCategory
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.setMemoryCategoryFilter(catKey) },
                            label = { Text(catLabel, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HiveAmberPrimary,
                                selectedLabelColor = HiveObsidian,
                                containerColor = HiveSurfaceDark,
                                labelColor = HiveTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = if (isSelected) HiveAmberPrimary else HiveDividerColor
                            )
                        )
                    }
                }
            }
        }

        // Memories List
        if (scoredMemories.isEmpty()) {
            item {
                Surface(
                    color = HiveSurfaceDark,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No memories found matching filter. Tap 'Inject Knowledge' to add a persistent heuristic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(scoredMemories, key = { it.memory.id }) { scored ->
                val memory = scored.memory
                Card(
                    colors = CardDefaults.cardColors(containerColor = HiveSurfaceDark),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (memory.isPinned) HiveAmberPrimary.copy(alpha = 0.6f) else HiveDividerColor
                    ),
                    modifier = Modifier.testTag("memory_card_${memory.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Title & Pin Row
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
                                Surface(
                                    color = when (memory.category) {
                                        "HARDWARE_BASELINE" -> HiveCyanAccent.copy(alpha = 0.2f)
                                        "SYSTEM_TOPOLOGY" -> HiveIndigoAccent.copy(alpha = 0.2f)
                                        "TROUBLESHOOT_HEURISTIC" -> HiveAmberPrimary.copy(alpha = 0.2f)
                                        else -> HiveEmeraldGreen.copy(alpha = 0.2f)
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = memory.category.replace("_", " "),
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = when (memory.category) {
                                            "HARDWARE_BASELINE" -> HiveCyanAccent
                                            "SYSTEM_TOPOLOGY" -> HiveIndigoAccent
                                            "TROUBLESHOOT_HEURISTIC" -> HiveAmberPrimary
                                            else -> HiveEmeraldGreen
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                if (searchQuery.isNotBlank()) {
                                    Surface(
                                        color = HiveCyanAccent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "${(scored.score * 100).toInt()}%",
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = HiveCyanAccent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = memory.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextPrimary,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.togglePinMemory(memory.id, !memory.isPinned) }
                                ) {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (memory.isPinned) HiveAmberPrimary else HiveTextSecondary.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { copyText(memory.title, memory.content) }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = HiveTextSecondary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        shareMarkdown(
                                            memory.title,
                                            com.example.omniagent.data.repository.HiveRepository.formatMemoryMarkdown(memory)
                                        )
                                    },
                                    modifier = Modifier.testTag("btn_share_memory_${memory.id}")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share Markdown", tint = HiveCyanAccent, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.deleteMemory(memory.id) }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = HiveCrimsonRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Content Box
                        Surface(
                            color = HiveCardDark,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = memory.content,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = HiveTextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        // Tags and Metadata Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                memory.tags.split(",").take(4).forEach { tag ->
                                    if (tag.isNotBlank()) {
                                        Text(
                                            text = "#${tag.trim()}",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HiveCyanAccent
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Agent: ${memory.sourceAgent}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HiveTextSecondary
                                )
                                Text(
                                    text = "Hits: ${memory.accessCount}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = HiveAmberPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal to inject custom knowledge into persistent memories
    if (showAddDialog) {
        var inputTitle by remember { mutableStateOf("") }
        var inputCategory by remember { mutableStateOf("TROUBLESHOOT_HEURISTIC") }
        var inputContent by remember { mutableStateOf("") }
        var inputTags by remember { mutableStateOf("baremetal,heuristics,arm64") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = "Inject Knowledge into SQLite Memory",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    color = HiveAmberPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = inputTitle,
                        onValueChange = { inputTitle = it },
                        label = { Text("Title / Heuristic Name", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )

                    OutlinedTextField(
                        value = inputContent,
                        onValueChange = { inputContent = it },
                        label = { Text("Content / Operational Rule", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )

                    OutlinedTextField(
                        value = inputTags,
                        onValueChange = { inputTags = it },
                        label = { Text("Tags (comma-separated)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (inputTitle.isNotBlank() && inputContent.isNotBlank()) {
                            viewModel.insertCustomMemory(
                                title = inputTitle,
                                category = inputCategory,
                                content = inputContent,
                                tags = inputTags,
                                importance = 0.9f
                            )
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HiveAmberPrimary, contentColor = HiveObsidian)
                ) {
                    Text("Commit to Brain")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = HiveTextSecondary)
                }
            },
            containerColor = HiveSurfaceDark
        )
    }
}
