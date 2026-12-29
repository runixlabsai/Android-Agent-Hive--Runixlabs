package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.omniagent.data.model.IpcLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IpcLogDao {

    @Query("SELECT * FROM ipc_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 500): Flow<List<IpcLogEntity>>

    @Query(
        """
        SELECT * FROM ipc_logs
        WHERE (:level = 'ALL' OR level = :level)
          AND (:query = '' OR message LIKE '%' || :query || '%' OR source LIKE '%' || :query || '%' OR COALESCE(idempotency_key, '') LIKE '%' || :query || '%')
        ORDER BY timestamp DESC, id DESC
        LIMIT :limit
        """
    )
    fun searchLogs(level: String = "ALL", query: String = "", limit: Int = 500): Flow<List<IpcLogEntity>>

    @Query(
        """
        SELECT l.* FROM ipc_logs l
        INNER JOIN ipc_logs_fts fts ON l.id = fts.rowid
        WHERE (:level = 'ALL' OR l.level = :level)
          AND ipc_logs_fts MATCH :ftsQuery
        ORDER BY l.timestamp DESC, l.id DESC
        LIMIT :limit
        """
    )
    fun searchLogsFts(level: String = "ALL", ftsQuery: String, limit: Int = 500): Flow<List<IpcLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: IpcLogEntity): Long

    @Query("DELETE FROM ipc_logs WHERE id NOT IN (SELECT id FROM ipc_logs ORDER BY timestamp DESC, id DESC LIMIT :maxRows)")
    suspend fun trimToLatest(maxRows: Int = 500): Int

    @Query("SELECT COUNT(*) FROM ipc_logs")
    suspend fun countLogs(): Int

    @Query("SELECT * FROM ipc_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getAllLogsForExport(limit: Int = 500): List<IpcLogEntity>

    @Query("DELETE FROM ipc_logs")
    suspend fun clearAll()
}
