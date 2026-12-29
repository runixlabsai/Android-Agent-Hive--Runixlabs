package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Persistent Memory entity for Android-Agent-Hive--Runixlabs.
 * Encapsulates episodic, procedural, and heuristic knowledge stored in SQLite WAL.
 */
@Entity(
    tableName = "hive_memories",
    indices = [
        Index(value = ["memory_key"], unique = true),
        Index(value = ["category"]),
        Index(value = ["importance"]),
        Index(value = ["is_pinned"]),
        Index(value = ["last_accessed_at"])
    ]
)
data class HiveMemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "memory_key")
    val memoryKey: String,

    @ColumnInfo(name = "category")
    val category: String, // AGENT_EXPERIENCE, TROUBLESHOOT_HEURISTIC, INCIDENT_RESOLUTION, SYSTEM_TOPOLOGY, USER_PREFERENCE, HARDWARE_BASELINE

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "tags")
    val tags: String, // Comma-separated search tags

    @ColumnInfo(name = "source_agent")
    val sourceAgent: String, // QUETZALCOATL_V4, ORCHESTRATOR, DIAGNOSTICS_ENGINE, MCP_CLIENT, USER

    @ColumnInfo(name = "importance")
    val importance: Float = 0.8f, // 0.0 to 1.0

    @ColumnInfo(name = "access_count")
    val accessCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "last_accessed_at")
    val lastAccessedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false
)

/**
 * Auto-Troubleshoot incident and self-healing log.
 * Tracks detected anomalies, root-cause analyses, and automated remediation actions.
 */
@Entity(
    tableName = "troubleshoot_incidents",
    indices = [
        Index(value = ["subsystem"]),
        Index(value = ["remediation_status"]),
        Index(value = ["timestamp"])
    ]
)
data class TroubleshootIncidentEntity(
    @PrimaryKey
    @ColumnInfo(name = "incident_id")
    val incidentId: String,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "subsystem")
    val subsystem: String, // UDS_SOCKET, SQLITE_WAL, THERMAL_THROTTLE, MCP_TRANSPORT, DAEMON_SUPERVISION, BATTERY_WAKELOCK, CONCURRENCY_DEADLOCK

    @ColumnInfo(name = "severity")
    val severity: String, // INFO, LOW, MEDIUM, HIGH, CRITICAL

    @ColumnInfo(name = "anomaly_description")
    val anomalyDescription: String,

    @ColumnInfo(name = "root_cause_analysis")
    val rootCauseAnalysis: String,

    @ColumnInfo(name = "remediation_action")
    val remediationAction: String,

    @ColumnInfo(name = "remediation_status")
    val remediationStatus: String, // DETECTED, ANALYZING, AUTO_REMEDIATED, RESOLVED, FALLBACK_APPLIED

    @ColumnInfo(name = "execution_output")
    val executionOutput: String,

    @ColumnInfo(name = "learned_memory_key")
    val learnedMemoryKey: String? = null
)
