package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.omniagent.data.model.TroubleshootIncidentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TroubleshootIncidentDao {

    @Query("SELECT * FROM troubleshoot_incidents ORDER BY timestamp DESC")
    fun getAllIncidents(): Flow<List<TroubleshootIncidentEntity>>

    @Query("SELECT * FROM troubleshoot_incidents ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentIncidents(limit: Int = 200): Flow<List<TroubleshootIncidentEntity>>

    @Query("SELECT * FROM troubleshoot_incidents WHERE remediation_status != 'RESOLVED' AND remediation_status != 'AUTO_REMEDIATED' ORDER BY timestamp DESC")
    fun getActiveIncidents(): Flow<List<TroubleshootIncidentEntity>>

    @Query("SELECT * FROM troubleshoot_incidents WHERE incident_id = :id LIMIT 1")
    suspend fun getIncidentById(id: String): TroubleshootIncidentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncident(incident: TroubleshootIncidentEntity)

    @Update
    suspend fun updateIncident(incident: TroubleshootIncidentEntity)

    @Query("UPDATE troubleshoot_incidents SET remediation_status = :status, execution_output = :output WHERE incident_id = :id")
    suspend fun updateRemediationStatus(id: String, status: String, output: String)

    @Delete
    suspend fun deleteIncident(incident: TroubleshootIncidentEntity)

    @Query("DELETE FROM troubleshoot_incidents")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM troubleshoot_incidents WHERE remediation_status = 'AUTO_REMEDIATED' OR remediation_status = 'RESOLVED'")
    fun getRemediatedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM troubleshoot_incidents")
    fun getTotalIncidentCount(): Flow<Int>

    @Query("DELETE FROM troubleshoot_incidents WHERE (remediation_status = 'RESOLVED' OR remediation_status = 'AUTO_REMEDIATED') AND timestamp < :cutoffMillis")
    suspend fun pruneResolvedOlderThan(cutoffMillis: Long): Int
}
