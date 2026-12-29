package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ipc_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["level"])
    ]
)
data class IpcLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "source")
    val source: String,

    @ColumnInfo(name = "level")
    val level: String,

    @ColumnInfo(name = "message")
    val message: String,

    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String? = null
) {
    fun toDomain(): IpcLogEntry = IpcLogEntry(
        timestamp = timestamp,
        source = source,
        level = level,
        message = message,
        idempotencyKey = idempotencyKey
    )
}
