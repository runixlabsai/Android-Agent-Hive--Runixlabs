package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.omniagent.data.model.TelemetrySampleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TelemetrySampleDao {
    @Query("SELECT * FROM (SELECT * FROM telemetry_samples ORDER BY timestamp DESC LIMIT :limit) ORDER BY timestamp ASC")
    fun observeRecentSamples(limit: Int = 120): Flow<List<TelemetrySampleEntity>>

    @Query("SELECT * FROM telemetry_samples WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    suspend fun getSamplesSince(sinceTimestamp: Long): List<TelemetrySampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: TelemetrySampleEntity): Long

    @Query("DELETE FROM telemetry_samples WHERE timestamp < :cutoffTimestamp")
    suspend fun pruneOlderThan(cutoffTimestamp: Long): Int

    @Query("SELECT COUNT(*) FROM telemetry_samples")
    suspend fun countSamples(): Int
}
