package com.example.omniagent.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.omniagent.data.model.SnapshotBundleInfo
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Atomic Memory Snapshot & Disaster Recovery Bundle Dialog.
 * Produces real POSIX `.tar.gz` bundles with SHA-256 integrity digests and supports
 * zero-permission Android SAF export/import (Google Play compliant).
 */
@Composable
fun DisasterRecoveryDialog(
    memoryCount: Int,
    recipeCount: Int,
    incidentCount: Int,
    taskCount: Int,
    scriptCount: Int,
    snapshots: List<SnapshotBundleInfo>,
    isBusy: Boolean,
    lastStatus: String?,
    onDismiss: () -> Unit,
    onCreateLocalSnapshot: (encryptAtRest: Boolean) -> Unit,
    onExportToSafUri: (android.net.Uri, encryptAtRest: Boolean) -> Unit,
    onImportFromSafUri: (android.net.Uri) -> Unit,
    onRestoreLocalSnapshot: (SnapshotBundleInfo) -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }
    var encryptAtRest by remember { mutableStateOf(true) }

    // Zero-permission Android Storage Access Framework launchers
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) onExportToSafUri(uri, encryptAtRest)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportFromSafUri(uri)
    }

    fun copyChecksum(sha: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("SHA-256 Digest", sha))
        Toast.makeText(context, "SHA-256 checksum copied", Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 680.dp)
                .heightIn(max = 660.dp)
                .testTag("disaster_recovery_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = HiveSurfaceDark,
            border = BorderStroke(1.5.dp, HiveAmberPrimary.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = null,
                            tint = HiveAmberPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "ATOMIC SNAPSHOT & DISASTER RECOVERY",
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveAmberPrimary
                            )
                            Text(
                                text = "POSIX .tar.gz Manifest + SHA-256 Cryptographic Verification",
                                fontSize = 10.sp,
                                color = HiveTextSecondary
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Recovery Dialog", tint = HiveTextSecondary)
                    }
                }

                // Live State Manifest Summary
                Surface(
                    color = HiveObsidian,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HiveBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ManifestStat("MEMORIES", memoryCount, HiveCyanAccent)
                        ManifestStat("RECIPES", recipeCount, HiveAmberPrimary)
                        ManifestStat("INCIDENTS", incidentCount, HiveEmeraldGreen)
                        ManifestStat("TASKS", taskCount, HiveTextPrimary)
                        ManifestStat("RUNIT", scriptCount, HiveCyanAccent)
                    }
                }

                // Hardware-Backed Keystore AES-256-GCM Toggle
                Surface(
                    color = HiveObsidian,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (encryptAtRest) HiveEmeraldGreen.copy(alpha = 0.5f) else HiveBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (encryptAtRest) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (encryptAtRest) "Encryption enabled" else "Encryption disabled",
                                tint = if (encryptAtRest) HiveEmeraldGreen else HiveTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Encrypt at Rest (AES-256-GCM)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (encryptAtRest) HiveEmeraldGreen else HiveTextPrimary
                                )
                                Text(
                                    text = if (encryptAtRest) "Android Keystore envelope (.tar.gz.enc)" else "Standard compressed archive (.tar.gz)",
                                    fontSize = 9.sp,
                                    color = HiveTextMuted
                                )
                            }
                        }
                        Switch(
                            checked = encryptAtRest,
                            onCheckedChange = { encryptAtRest = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = HiveObsidian,
                                checkedTrackColor = HiveEmeraldGreen
                            ),
                            modifier = Modifier.testTag("switch_encrypt_snapshot")
                        )
                    }
                }

                // 1-Tap Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onCreateLocalSnapshot(encryptAtRest) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HiveAmberPrimary,
                            contentColor = HiveObsidian
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_create_local_snapshot")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snapshot", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val launchExport = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                val ext = if (encryptAtRest) ".tar.gz.enc" else ".tar.gz"
                                exportLauncher.launch("runixlabs_hive_state_$stamp$ext")
                            }
                            if (!encryptAtRest) {
                                com.example.omniagent.data.system.BiometricGate.requireAuth(
                                    context = context,
                                    title = "Authorize Unencrypted Export",
                                    subtitle = "Confirm exporting plaintext .tar.gz state archive",
                                    onAuthorized = launchExport,
                                    onDenied = { reason ->
                                        Toast.makeText(context, reason, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            } else {
                                launchExport()
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveCyanAccent),
                        border = BorderStroke(1.dp, HiveCyanAccent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_export_saf_snapshot")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (encryptAtRest) "Export .enc" else "Export .tar.gz", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            com.example.omniagent.data.system.BiometricGate.requireAuth(
                                context = context,
                                title = "Authorize Snapshot Restore",
                                subtitle = "Confirm importing external state archive via SAF",
                                onAuthorized = {
                                    importLauncher.launch(arrayOf("application/gzip", "application/x-gzip", "application/octet-stream", "*/*"))
                                },
                                onDenied = { reason ->
                                    Toast.makeText(context, reason, Toast.LENGTH_SHORT).show()
                                }
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HiveEmeraldGreen),
                        border = BorderStroke(1.dp, HiveEmeraldGreen),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_import_saf_snapshot")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(
                        color = HiveAmberPrimary,
                        trackColor = HiveBorder,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!lastStatus.isNullOrBlank()) {
                    Surface(
                        color = HiveEmeraldGreen.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, HiveEmeraldGreen.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lastStatus,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HiveEmeraldGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "LOCAL VERIFIED ARCHIVES (${snapshots.size})",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = HiveTextMuted
                )

                if (snapshots.isEmpty()) {
                    Surface(
                        color = HiveObsidian,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No local snapshots yet. Tap Snapshot or Export .tar.gz to build an atomic SHA-256 verified disaster recovery bundle.",
                            fontSize = 11.sp,
                            color = HiveTextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(snapshots, key = { it.filePath }) { snap ->
                            Surface(
                                color = HiveSurfaceCard,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, HiveBorder),
                                modifier = Modifier.fillMaxWidth()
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = snap.fileName,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = HiveTextPrimary,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (snap.isEncrypted) {
                                                    Surface(
                                                        color = HiveEmeraldGreen.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Lock,
                                                                contentDescription = "AES-256-GCM Encrypted",
                                                                tint = HiveEmeraldGreen,
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                            Text(
                                                                text = "AES-GCM",
                                                                fontSize = 8.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = HiveEmeraldGreen
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${snap.sizeBytes} bytes • ${dateFmt.format(Date(snap.createdAt))}",
                                                fontSize = 10.sp,
                                                color = HiveTextMuted
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { copyChecksum(snap.sha256Checksum) }) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = "Copy SHA-256",
                                                    tint = HiveCyanAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    com.example.omniagent.data.system.BiometricGate.requireAuth(
                                                        context = context,
                                                        title = "Authorize Local Restore",
                                                        subtitle = "Restore ${snap.fileName} into live Room database",
                                                        onAuthorized = { onRestoreLocalSnapshot(snap) },
                                                        onDenied = { reason ->
                                                            Toast.makeText(context, reason, Toast.LENGTH_SHORT).show()
                                                        }
                                                    )
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Verify & Restore", fontSize = 11.sp, color = HiveEmeraldGreen, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Text(
                                        text = "SHA-256: ${snap.sha256Checksum}",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HiveCyanAccent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(HiveObsidian, RoundedCornerShape(4.dp))
                                            .border(1.dp, HiveBorder, RoundedCornerShape(4.dp))
                                            .padding(6.dp)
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

@Composable
private fun ManifestStat(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            color = HiveTextMuted
        )
    }
}
