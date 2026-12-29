package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Task entity enforcing ABSOLUTE IDEMPOTENCY via unique index on [idempotencyKey].
 * Re-entrant safe: duplicate submissions of the same key or content hash are
 * recognized and deduplicated without side effects ($f(f(x)) = f(x)$).
 */
@Entity(
    tableName = "hive_tasks",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["content_hash"]),
        Index(value = ["status"]),
        Index(value = ["created_at"])
    ]
)
data class HiveTask(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,

    @ColumnInfo(name = "content_hash")
    val contentHash: String,

    @ColumnInfo(name = "agent_target")
    val agentTarget: String, // ARCHITECT, CODER_NEOVIM, LLAMA_INFERENCE, AUDIT_TELEMETRY, POSIX_DAEMON

    @ColumnInfo(name = "payload")
    val payload: String,

    @ColumnInfo(name = "status")
    val status: String, // PENDING, RUNNING, COMPLETED, FAILED, IDEMPOTENT_SKIPPED

    @ColumnInfo(name = "worker_id")
    val workerId: String,

    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,

    @ColumnInfo(name = "output")
    val output: String = "",

    @ColumnInfo(name = "idempotent_hits")
    val idempotentHits: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null,

    @ColumnInfo(name = "priority")
    val priority: Int = 0, // 0=NORMAL, 1=HIGH, 2=CRITICAL

    @ColumnInfo(name = "depends_on_key")
    val dependsOnKey: String? = null,

    @ColumnInfo(name = "max_retries")
    val maxRetries: Int = 3,

    @ColumnInfo(name = "next_retry_at")
    val nextRetryAt: Long = 0L
)
