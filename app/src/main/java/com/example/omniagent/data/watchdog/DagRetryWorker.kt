package com.example.omniagent.data.watchdog

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.omniagent.data.db.HiveDatabase
import com.example.omniagent.data.repository.HiveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Durable WorkManager retry worker that survives process death.
 * Promotes FAILED DAG tasks whose `retry_count < max_retries` and `next_retry_at <= now`
 * back to `PENDING` with updated exponential backoff timestamps, and unlocks any
 * `WAITING_DEPENDENCY` downstream tasks whose parent has reached `COMPLETED`.
 */
class DagRetryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        return@withContext try {
            val db = HiveDatabase.getDatabase(applicationContext)
            val dao = db.hiveTaskDao()
            val now = System.currentTimeMillis()

            val dueTasks = dao.getRetryDueTasks(now)
            var requeuedCount = 0
            for (task in dueTasks) {
                val nextDelay = HiveRepository.computeRetryBackoffMs(task.retryCount + 1)
                dao.markTaskRetryQueued(task.idempotencyKey, now + nextDelay)
                requeuedCount++
            }

            val waitingTasks = dao.getWaitingDependencyTasks()
            var unlockedCount = 0
            for (child in waitingTasks) {
                val depKey = child.dependsOnKey ?: continue
                val parent = dao.getTaskByIdempotencyKey(depKey)
                if (parent?.status == "COMPLETED") {
                    dao.markTaskRetryQueued(child.idempotencyKey, 0L)
                    unlockedCount++
                }
            }

            Result.success(
                workDataOf(
                    "requeued_count" to requeuedCount,
                    "unlocked_count" to unlockedCount
                )
            )
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_RETRY_WORK_NAME = "runixlabs_dag_retry_sweep"

        fun enqueueDelayedRetry(context: Context, delayMs: Long = 10_000L) {
            val safeDelay = delayMs.coerceIn(1_000L, TimeUnit.MINUTES.toMillis(15))
            val req = OneTimeWorkRequestBuilder<DagRetryWorker>()
                .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
                .addTag("runixlabs_dag_retry")
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_RETRY_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
