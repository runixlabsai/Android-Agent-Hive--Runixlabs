package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "telemetry_samples",
    indices = [
        Index(value = ["timestamp"])
    ]
)
data class TelemetrySampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val timestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "temp_c")
    val tempC: Double,

    @ColumnInfo(name = "avail_ram_pct")
    val availRamPct: Float,

    @ColumnInfo(name = "tasks_completed")
    val tasksCompleted: Int,

    @ColumnInfo(name = "events_count")
    val eventsCount: Int
) {
    fun toDomain(): TelemetrySample = TelemetrySample(
        timestamp = timestamp,
        tempC = tempC,
        availRamPct = availRamPct,
        tasksCompleted = tasksCompleted,
        eventsCount = eventsCount
    )
}
