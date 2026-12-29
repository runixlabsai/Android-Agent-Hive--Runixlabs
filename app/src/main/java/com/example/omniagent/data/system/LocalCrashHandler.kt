package com.example.omniagent.data.system

import android.content.Context
import com.example.omniagent.data.model.TroubleshootIncidentEntity
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.UUID

/**
 * Opt-in local uncaught exception handler that writes crash diagnostics synchronously
 * to an app-private JSON file (`filesDir/last_crash.json`) before chaining to the
 * previous handler. On next launch, [consumePendingCrashIncident] safely ingests it
 * into Room `troubleshoot_incidents` without touching SQLite on a crashing thread.
 */
class LocalCrashHandler(
    private val appContext: Context,
    private val previousHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val prefs = WorkspacePreferences(appContext).load()
            if (prefs.crashCaptureEnabled) {
                writePendingCrashFile(appContext, thread.name, throwable)
            }
        } catch (_: Throwable) {
            // Never mask the original exception
        } finally {
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val CRASH_FILE_NAME = "last_crash.json"

        @Volatile
        private var installed = false

        fun installIfEnabled(context: Context) {
            val appCtx = context.applicationContext
            if (!WorkspacePreferences(appCtx).load().crashCaptureEnabled) return
            if (installed) return
            synchronized(this) {
                if (installed) return
                val current = Thread.getDefaultUncaughtExceptionHandler()
                if (current !is LocalCrashHandler) {
                    Thread.setDefaultUncaughtExceptionHandler(LocalCrashHandler(appCtx, current))
                }
                installed = true
            }
        }

        fun writePendingCrashFile(context: Context, threadName: String, throwable: Throwable): File {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = sw.toString().take(2500)
            val json = JSONObject().apply {
                put("incidentId", "CRASH-${UUID.randomUUID().toString().take(8).uppercase()}")
                put("timestamp", System.currentTimeMillis())
                put("thread", threadName)
                put("exceptionClass", throwable.javaClass.name)
                put("message", (throwable.message ?: "Uncaught exception").take(400))
                put("stackTrace", trace)
            }
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            file.writeText(json.toString())
            return file
        }

        fun consumePendingCrashIncident(context: Context): TroubleshootIncidentEntity? {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (!file.exists()) return null
            return try {
                val obj = JSONObject(file.readText())
                val incident = TroubleshootIncidentEntity(
                    incidentId = obj.optString("incidentId", "CRASH-${UUID.randomUUID().toString().take(8).uppercase()}"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    subsystem = "APP_CRASH_CAPTURE",
                    severity = "CRITICAL",
                    anomalyDescription = "${obj.optString("exceptionClass", "Throwable")}: ${obj.optString("message", "Uncaught error")} (thread=${obj.optString("thread", "unknown")})",
                    rootCauseAnalysis = "Captured by opt-in LocalCrashHandler prior to process termination.",
                    remediationAction = "Inspect captured stack trace and verify affected subsystem state.",
                    remediationStatus = "OPEN",
                    executionOutput = obj.optString("stackTrace", ""),
                    learnedMemoryKey = "mem-local-crash-capture"
                )
                file.delete()
                incident
            } catch (_: Throwable) {
                runCatching { file.delete() }
                null
            }
        }
    }
}
