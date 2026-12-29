package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.omniagent.data.model.McpEndpointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface McpEndpointDao {
    @Query("SELECT * FROM mcp_endpoints ORDER BY created_at ASC")
    fun getAllEndpoints(): Flow<List<McpEndpointEntity>>

    @Query("SELECT * FROM mcp_endpoints WHERE id = :id LIMIT 1")
    suspend fun getEndpointById(id: String): McpEndpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEndpoint(endpoint: McpEndpointEntity)

    @Query("DELETE FROM mcp_endpoints WHERE id = :id")
    suspend fun deleteEndpointById(id: String)

    @Query("SELECT COUNT(*) FROM mcp_endpoints")
    suspend fun countEndpoints(): Int
}
