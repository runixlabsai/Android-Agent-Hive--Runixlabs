package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

/**
 * Room FTS4 virtual table mirroring searchable text columns of [HiveMemoryEntity]
 * for sub-millisecond full-text lookup on large memory stores.
 */
@Fts4(contentEntity = HiveMemoryEntity::class)
@Entity(tableName = "hive_memories_fts")
data class HiveMemoryFtsEntity(
    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "tags")
    val tags: String
)

/**
 * Room FTS4 virtual table mirroring searchable columns of [IpcLogEntity].
 */
@Fts4(contentEntity = IpcLogEntity::class)
@Entity(tableName = "ipc_logs_fts")
data class IpcLogFtsEntity(
    @ColumnInfo(name = "source")
    val source: String,

    @ColumnInfo(name = "message")
    val message: String
)

object FtsQuerySanitizer {
    /**
     * Converts free-form user search text into a safe SQLite FTS4 MATCH expression
     * using quoted prefix tokens (e.g. `"wal"* "mmap"*`), avoiding syntax exceptions
     * on punctuation such as hyphens, colons, or unmatched quotes.
     */
    fun toPrefixMatchQuery(raw: String): String {
        val tokens = raw
            .split(Regex("[^A-Za-z0-9_]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(8)
        return tokens.joinToString(" ") { "\"$it\"*" }
    }
}
