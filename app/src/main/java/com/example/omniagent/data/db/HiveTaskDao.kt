package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.omniagent.data.model.HiveTask
import kotlinx.coroutines.flow.Flow

@Dao
interface HiveTaskDao {
    @Query("SELECT * FROM hive_tasks ORDER BY created_at DESC")
    fun getAllTasks(): Flow<List<HiveTask>>

    @Query("SELECT * FROM hive_tasks ORDER BY created_at DESC LIMIT :limit")
    fun getRecentTasks(limit: Int = 200): Flow<List<HiveTask>>

    @Query("SELECT * FROM hive_tasks WHERE idempotency_key = :key LIMIT 1")
    suspend fun getTaskByIdempotencyKey(key: String): HiveTask?

    @Query("SELECT * FROM hive_tasks WHERE content_hash = :hash LIMIT 1")
    suspend fun getTaskByContentHash(hash: String): HiveTask?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTask(task: HiveTask): Long

    @Update
    suspend fun updateTask(task: HiveTask)

    @Query("UPDATE hive_tasks SET idempotent_hits = idempotent_hits + 1 WHERE idempotency_key = :key")
    suspend fun incrementIdempotentHits(key: String)

    @Query("UPDATE hive_tasks SET status = :status, output = :output, completed_at = :completedAt WHERE idempotency_key = :key")
    suspend fun updateTaskCompletion(key: String, status: String, output: String, completedAt: Long)

    @Delete
    suspend fun deleteTask(task: HiveTask)

    @Query("DELETE FROM hive_tasks")
    suspend fun clearAllTasks()

    @Query("SELECT COUNT(*) FROM hive_tasks WHERE status = 'COMPLETED'")
    fun getCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hive_tasks WHERE status = 'PENDING' OR status = 'RUNNING'")
    fun getActiveCount(): Flow<Int>

    @Query("DELETE FROM hive_tasks WHERE status = 'PENDING' AND created_at < :cutoffMillis")
    suspend fun pruneStalePendingTasks(cutoffMillis: Long): Int

    @Query("DELETE FROM hive_tasks WHERE status = 'COMPLETED' AND COALESCE(completed_at, created_at) < :cutoffMillis")
    suspend fun pruneCompletedOlderThan(cutoffMillis: Long): Int

    @Query("SELECT * FROM hive_tasks WHERE status = 'WAITING_DEPENDENCY' ORDER BY priority DESC, created_at ASC")
    suspend fun getWaitingDependencyTasks(): List<HiveTask>

    @Query(
        """
        SELECT * FROM hive_tasks
        WHERE status = 'FAILED'
          AND retry_count < max_retries
          AND next_retry_at > 0
          AND next_retry_at <= :nowMillis
        ORDER BY priority DESC, next_retry_at ASC
        """
    )
    suspend fun getRetryDueTasks(nowMillis: Long): List<HiveTask>

    @Query(
        """
        UPDATE hive_tasks
        SET status = 'PENDING',
            retry_count = retry_count + 1,
            next_retry_at = :nextRetryAt
        WHERE idempotency_key = :key
        """
    )
    suspend fun markTaskRetryQueued(key: String, nextRetryAt: Long)

    @Query(
        """
        UPDATE hive_tasks
        SET status = 'FAILED',
            output = :output,
            next_retry_at = :nextRetryAt
        WHERE idempotency_key = :key
        """
    )
    suspend fun scheduleTaskRetry(key: String, output: String, nextRetryAt: Long)
}
