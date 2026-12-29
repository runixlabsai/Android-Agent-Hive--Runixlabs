package com.example.omniagent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiveTopBar(
    activeDaemonsCount: Int,
    totalDaemons: Int,
    wakeLockActive: Boolean,
    isWideDexCapable: Boolean = false,
    isDexMultiPaneEnabled: Boolean = true,
    onOpenCommandPalette: () -> Unit = {},
    onOpenDisasterRecovery: () -> Unit = {},
    onToggleDexMultiPane: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = HiveAmberPrimary.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.5f))
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = "Android-Agent-Hive--Runixlabs",
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Android-Agent-Hive--Runixlabs",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = HiveTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = HiveCyanAccent.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "ARM64",
                                color = HiveCyanAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "Snapdragon 8 Gen 2 / Bare-Metal Termux Edge",
                        style = MaterialTheme.typography.bodySmall,
                        color = HiveTextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        actions = {
            // Global Gemini Command Palette (Ctrl+K) trigger
            IconButton(
                onClick = onOpenCommandPalette,
                modifier = Modifier.testTag("topbar_command_palette_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = "Gemini Command Palette (Ctrl+K)",
                    tint = HiveCyanAccent,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Atomic Disaster Recovery Bundle trigger
            IconButton(
                onClick = onOpenDisasterRecovery,
                modifier = Modifier.testTag("topbar_disaster_recovery_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Archive,
                    contentDescription = "Atomic Disaster Recovery Snapshot",
                    tint = HiveAmberPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // DeX Multi-Pane toggle when on expanded display
            if (isWideDexCapable) {
                IconButton(
                    onClick = onToggleDexMultiPane,
                    modifier = Modifier.testTag("topbar_dex_multipane_toggle")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                        contentDescription = "Toggle DeX Multi-Pane Telemetry",
                        tint = if (isDexMultiPaneEnabled) HiveEmeraldGreen else HiveTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Live Status Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = HiveSurfaceCard,
                border = BorderStroke(1.dp, HiveBorder),
                modifier = Modifier
                    .padding(end = 10.dp)
                    .testTag("hive_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (wakeLockActive) HiveStatusRunning else HiveStatusPending)
                    )
                    Text(
                        text = "$activeDaemonsCount/$totalDaemons SV",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HiveTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = HiveObsidian,
            titleContentColor = HiveTextPrimary
        ),
        modifier = modifier.testTag("hive_top_bar")
    )
}
