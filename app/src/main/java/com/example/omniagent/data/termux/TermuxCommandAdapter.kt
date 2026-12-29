package com.example.omniagent.data.termux

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class TermuxDispatchOutcome(
    val launched: Boolean,
    val usedShareFallback: Boolean,
    val sha256Digest: String,
    val message: String
)

data class ScriptPreflightReport(
    val lineCount: Int,
    val byteSize: Int,
    val riskLevel: String, // LOW, MEDIUM, HIGH
    val findings: List<String>,
    val previewLines: List<String>
)

/**
 * Opt-in Termux:RUN_COMMAND execution adapter with strict SHA-256 script hash
 * verification, dry-run pre-flight risk inspection, and safe zero-permission
 * ACTION_SEND / clipboard fallback when Termux or external execution is unavailable.
 */
object TermuxCommandAdapter {
    const val TERMUX_PACKAGE = "com.termux"
    const val TERMUX_SERVICE_CLASS = "com.termux.app.RunCommandService"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    private const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"
    private const val TERMUX_HOME = "/data/data/com.termux/files/home"

    fun computeScriptSha256(scriptContent: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(scriptContent.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun analyzeScriptPreflight(scriptContent: String): ScriptPreflightReport {
        val lines = scriptContent.lines()
        val byteSize = scriptContent.toByteArray(StandardCharsets.UTF_8).size
        val findings = mutableListOf<String>()
        var high = false
        var medium = false

        val lower = scriptContent.lowercase()
        if (Regex("""\brm\s+-[a-z]*r[a-z]*f|\bdd\s+if=|\bmkfs\b""").containsMatchIn(lower)) {
            findings.add("HIGH: Destructive filesystem operation detected (rm -rf / dd / mkfs)")
            high = true
        }
        if (Regex("""\bsudo\b|\bsu\s+-c|\bsu\s+root""").containsMatchIn(lower)) {
            findings.add("HIGH: Privilege escalation command detected (sudo / su)")
            high = true
        }
        if (Regex("""\bcurl\b|\bwget\b|\bnc\s+|\bssh\b|\bscp\b""").containsMatchIn(lower)) {
            findings.add("MEDIUM: Network call detected (curl / wget / nc / ssh)")
            medium = true
        }
        if (Regex("""\bchmod\b|\bchown\b|\bln\s+-s""").containsMatchIn(lower)) {
            findings.add("MEDIUM: Permission or symlink modification (chmod / chown / ln -s)")
            medium = true
        }
        if (!scriptContent.contains("set -euo pipefail") && !scriptContent.contains("set -e")) {
            findings.add("INFO: Script does not declare 'set -euo pipefail' fail-fast mode")
        }
        if (findings.isEmpty()) {
            findings.add("OK: Read/idempotent shell pattern — no elevated risk tokens found")
        }

        val risk = when {
            high -> "HIGH"
            medium -> "MEDIUM"
            else -> "LOW"
        }

        val preview = lines
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
            .take(5)
            .map { "+ ${it.trim().take(80)}" }

        return ScriptPreflightReport(
            lineCount = lines.size,
            byteSize = byteSize,
            riskLevel = risk,
            findings = findings,
            previewLines = preview
        )
    }

    fun isTermuxInstalled(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(TERMUX_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Dispatches a verified script to Termux's RunCommandService only after explicit user confirmation
     * of the expected SHA-256 hash. Falls back safely to ACTION_SEND when Termux is missing or denies access.
     */
    fun dispatchVerifiedScript(
        context: Context,
        title: String,
        scriptContent: String,
        confirmedSha256: String,
        runInBackground: Boolean = false
    ): TermuxDispatchOutcome {
        val actualHash = computeScriptSha256(scriptContent)
        if (!actualHash.equals(confirmedSha256, ignoreCase = true)) {
            return TermuxDispatchOutcome(
                launched = false,
                usedShareFallback = false,
                sha256Digest = actualHash,
                message = "SHA-256 mismatch detected; dispatch aborted for safety."
            )
        }

        if (isTermuxInstalled(context)) {
            val intent = Intent(ACTION_RUN_COMMAND).apply {
                component = ComponentName(TERMUX_PACKAGE, TERMUX_SERVICE_CLASS)
                putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH)
                putExtra(EXTRA_ARGUMENTS, arrayOf("-c", scriptContent))
                putExtra(EXTRA_WORKDIR, TERMUX_HOME)
                putExtra(EXTRA_BACKGROUND, runInBackground)
            }
            val started = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Throwable) {
                false
            }
            if (started) {
                return TermuxDispatchOutcome(
                    launched = true,
                    usedShareFallback = false,
                    sha256Digest = actualHash,
                    message = "Dispatched '$title' to Termux (SHA-256 ${actualHash.take(12)}...)."
                )
            }
        }

        // Safe fallback: copy to clipboard & launch standard Android share sheet
        copyToClipboard(context, title, scriptContent)
        val shared = launchShareSheet(context, title, scriptContent)
        return TermuxDispatchOutcome(
            launched = shared,
            usedShareFallback = true,
            sha256Digest = actualHash,
            message = if (isTermuxInstalled(context)) {
                "Termux RUN_COMMAND denied; copied & opened Share sheet (SHA-256 ${actualHash.take(12)}...)."
            } else {
                "Termux not installed; copied & opened Share sheet (SHA-256 ${actualHash.take(12)}...)."
            }
        )
    }

    fun launchShareSheet(context: Context, title: String, scriptContent: String): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, scriptContent)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Verified Script").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun copyToClipboard(context: Context, label: String, text: String) {
        try {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText(label, text))
        } catch (_: Throwable) {
            // Safe fallback
        }
    }
}
