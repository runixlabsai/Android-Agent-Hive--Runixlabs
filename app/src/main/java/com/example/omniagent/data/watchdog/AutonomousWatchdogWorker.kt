package com.example.omniagent.data.watchdog

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.omniagent.data.db.HiveDatabase
import com.example.omniagent.data.model.TroubleshootIncidentEntity
import com.example.omniagent.data.model.WatchdogStatus
import com.example.omniagent.data.system.HiveStatusWidgetProvider
import com.example.omniagent.data.system.ThermalAlertNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager Autonomous Watchdog.
 * Runs unattended at the user-configured interval (15m / 30m / 60m) while minimized or in DeX:
 * 1. Executes atomic SQLite PRAGMA wal_checkpoint(TRUNCATE) compaction.
 * 2. Prunes stale PENDING tasks (>2h) and telemetry samples older than 24 hours.
 * 3. Logs remediation telemetry, optionally notifies on recovery, and refreshes home widget.
 */
class AutonomousWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val timestamp = System.currentTimeMillis()
        val intervalMinutes = WatchdogScheduler.readPersistedInterval(applicationContext)

        return@withContext try {
            val db = HiveDatabase.getDatabase(applicationContext)
            var checkpointedPages = 0
            var walBusy = 0

            // 1. Atomic SQLite WAL Compaction & 256MB MMAP verification
            db.openHelper.writableDatabase.let { sqLiteDb ->
                sqLiteDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                    if (cursor.moveToFirst()) {
                        walBusy = cursor.getInt(0)
                        checkpointedPages = cursor.getInt(2)
                    }
                }
                sqLiteDb.execSQL("PRAGMA mmap_size = 268435456;")
            }

            // 2. Prune stale PENDING tasks older than 2 hours (idempotent sweep)
            val twoHoursAgo = timestamp - TimeUnit.HOURS.toMillis(2)
            val prunedCount = try {
                db.hiveTaskDao().pruneStalePendingTasks(twoHoursAgo)
            } catch (_: Throwable) {
                0
            }

            // 3. Prune telemetry history samples older than 24 hours
            val telemetryCutoff = timestamp - TimeUnit.HOURS.toMillis(24)
            val telemetryPruned = try {
                db.telemetrySampleDao().pruneOlderThan(telemetryCutoff)
            } catch (_: Throwable) {
                0
            }

            // 3b. Long-term retention: completed tasks >14d, resolved incidents >30d, ipc_logs >500 rows
            val completedCutoff = timestamp - TimeUnit.DAYS.toMillis(14)
            val completedPruned = try {
                db.hiveTaskDao().pruneCompletedOlderThan(completedCutoff)
            } catch (_: Throwable) {
                0
            }

            val incidentCutoff = timestamp - TimeUnit.DAYS.toMillis(30)
            val incidentsPruned = try {
                db.troubleshootIncidentDao().pruneResolvedOlderThan(incidentCutoff)
            } catch (_: Throwable) {
                0
            }

            val ipcLogsTrimmed = try {
                db.ipcLogDao().trimToLatest(500)
            } catch (_: Throwable) {
                0
            }

            try {
                db.openHelper.writableDatabase.execSQL("PRAGMA optimize;")
            } catch (_: Throwable) {
                // Non-fatal
            }

            // 4. Log maintenance telemetry into incident history when stale items are repaired or WAL flushed
            if (prunedCount > 0 || checkpointedPages > 0 || walBusy > 0 || completedPruned > 0 || incidentsPruned > 0) {
                try {
                    db.troubleshootIncidentDao().insertIncident(
                        TroubleshootIncidentEntity(
                            incidentId = "WDG-${UUID.randomUUID().toString().take(6).uppercase()}",
                            timestamp = timestamp,
                            subsystem = "WORKMANAGER_WATCHDOG",
                            severity = "LOW",
                            anomalyDescription = "Autonomous maintenance sweep compacted $checkpointedPages WAL frames and pruned $prunedCount stale tasks.",
                            rootCauseAnalysis = "Periodic ${intervalMinutes}-minute preventive WAL compaction & retention hygiene.",
                            remediationAction = "PRAGMA wal_checkpoint(TRUNCATE); PRAGMA optimize;",
                            remediationStatus = "AUTO_REMEDIATED",
                            executionOutput = "WAL busy=$walBusy, checkpointed=$checkpointedPages, stale=$prunedCount, completed14d=$completedPruned, incidents30d=$incidentsPruned, ipcTrim=$ipcLogsTrimmed, telemetry24h=$telemetryPruned.",
                            learnedMemoryKey = "mem-sqlite-mmap-wal"
                        )
                    )
                } catch (_: Throwable) {
                    // Safe fallback
                }
            }

            // 5. Optional opt-in recovery notification
            ThermalAlertNotifier.notifyWatchdogRecovery(applicationContext, prunedCount, checkpointedPages)

            val prevCount = prefs.getInt(KEY_SWEEP_COUNT, 0) + 1
            val summary = "WAL compacted ($checkpointedPages frames) • Stale=$prunedCount • 14d/30d=$completedPruned/$incidentsPruned • LogTrim=$ipcLogsTrimmed • Sweep #$prevCount"

            prefs.edit()
                .putLong(KEY_LAST_SWEEP_TS, timestamp)
                .putString(KEY_LAST_SUMMARY, summary)
                .putInt(KEY_SWEEP_COUNT, prevCount)
                .putInt(KEY_LAST_WAL_PAGES, checkpointedPages)
                .apply()

            // Refresh home screen widget snapshot after compaction
            try {
                HiveStatusWidgetProvider.refreshAllWidgets(applicationContext)
            } catch (_: Throwable) {
                // Widget may not be placed
            }

            Result.success(
                workDataOf(
                    "summary" to summary,
                    "checkpointed_pages" to checkpointedPages,
                    "sweep_count" to prevCount,
                    "stale_cleaned" to prunedCount,
                    "telemetry_pruned" to telemetryPruned,
                    "completed_pruned" to completedPruned,
                    "incidents_pruned" to incidentsPruned,
                    "ipc_logs_trimmed" to ipcLogsTrimmed
                )
            )
        } catch (e: Exception) {
            val errSummary = "Watchdog sweep deferred: ${e.message}"
            prefs.edit()
                .putLong(KEY_LAST_SWEEP_TS, timestamp)
                .putString(KEY_LAST_SUMMARY, errSummary)
                .apply()
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "runixlabs_hive_autonomous_watchdog_periodic"
        const val UNIQUE_IMMEDIATE_WORK_NAME = "runixlabs_hive_autonomous_watchdog_immediate"
        const val PREFS_NAME = "runixlabs_hive_watchdog_prefs"
        const val KEY_LAST_SWEEP_TS = "last_sweep_ts"
        const val KEY_LAST_SUMMARY = "last_summary"
        const val KEY_SWEEP_COUNT = "sweep_count"
        const val KEY_LAST_WAL_PAGES = "last_wal_pages"
        const val KEY_INTERVAL_MINUTES = "interval_minutes"
    }
}

/**
 * Coordinates scheduling, cancellation, persisted interval selection (15/30/60m),
 * immediate triggers, and live status observation for the WorkManager Autonomous Watchdog.
 */
class WatchdogScheduler(private val context: Context) {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun schedulePeriodicWatchdog(intervalMinutes: Long = readPersistedInterval(context)) {
        val safeInterval = intervalMinutes.coerceIn(15L, 120L)
        persistInterval(context, safeInterval)

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(false)
            .setRequiresStorageNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<AutonomousWatchdogWorker>(
            safeInterval,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .addTag("runixlabs_hive_watchdog")
            .build()

        workManager.enqueueUniquePeriodicWork(
            AutonomousWatchdogWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelPeriodicWatchdog() {
        workManager.cancelUniqueWork(AutonomousWatchdogWorker.UNIQUE_PERIODIC_WORK_NAME)
    }

    fun triggerImmediateSweep() {
        val request = OneTimeWorkRequestBuilder<AutonomousWatchdogWorker>()
            .addTag("runixlabs_hive_watchdog_now")
            .build()

        workManager.enqueueUniqueWork(
            AutonomousWatchdogWorker.UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun observeWatchdogStatus(): Flow<WatchdogStatus> {
        return workManager
            .getWorkInfosForUniqueWorkFlow(AutonomousWatchdogWorker.UNIQUE_PERIODIC_WORK_NAME)
            .map { infos ->
                val prefs = context.getSharedPreferences(
                    AutonomousWatchdogWorker.PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                val persistedInterval = readPersistedInterval(context)
                val activeInfo = infos.firstOrNull()
                val scheduled = activeInfo != null &&
                    activeInfo.state != WorkInfo.State.CANCELLED &&
                    activeInfo.state != WorkInfo.State.FAILED

                WatchdogStatus(
                    isScheduled = scheduled,
                    intervalMinutes = persistedInterval,
                    workState = activeInfo?.state?.name ?: "INACTIVE",
                    lastSweepTimestamp = prefs.getLong(AutonomousWatchdogWorker.KEY_LAST_SWEEP_TS, 0L),
                    lastSweepSummary = prefs.getString(
                        AutonomousWatchdogWorker.KEY_LAST_SUMMARY,
                        "Watchdog armed (${persistedInterval}m interval). Ready for unattended WAL compaction."
                    ) ?: "Ready",
                    totalSweepsCompleted = prefs.getInt(AutonomousWatchdogWorker.KEY_SWEEP_COUNT, 0),
                    lastWalPagesTruncated = prefs.getInt(AutonomousWatchdogWorker.KEY_LAST_WAL_PAGES, 0)
                )
            }
    }

    companion object {
        val ALLOWED_INTERVALS = listOf(15L, 30L, 60L)

        fun persistInterval(context: Context, intervalMinutes: Long) {
            val safe = intervalMinutes.coerceIn(15L, 120L)
            context.getSharedPreferences(AutonomousWatchdogWorker.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(AutonomousWatchdogWorker.KEY_INTERVAL_MINUTES, safe)
                .apply()
        }

        fun readPersistedInterval(context: Context): Long {
            return context.getSharedPreferences(AutonomousWatchdogWorker.PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(AutonomousWatchdogWorker.KEY_INTERVAL_MINUTES, 30L)
                .coerceIn(15L, 120L)
        }
    }
}
