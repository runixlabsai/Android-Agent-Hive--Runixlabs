package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.omniagent.data.model.HiveMemoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HiveMemoryDao {

    @Query("SELECT * FROM hive_memories ORDER BY is_pinned DESC, importance DESC, last_accessed_at DESC")
    fun getAllMemories(): Flow<List<HiveMemoryEntity>>

    @Query("SELECT * FROM hive_memories ORDER BY is_pinned DESC, importance DESC, last_accessed_at DESC LIMIT :limit")
    fun getRecentMemories(limit: Int = 250): Flow<List<HiveMemoryEntity>>

    @Query("SELECT * FROM hive_memories WHERE category = :category ORDER BY is_pinned DESC, importance DESC")
    fun getMemoriesByCategory(category: String): Flow<List<HiveMemoryEntity>>

    @Query("""
        SELECT * FROM hive_memories 
        WHERE title LIKE '%' || :query || '%' 
           OR content LIKE '%' || :query || '%' 
           OR tags LIKE '%' || :query || '%'
        ORDER BY is_pinned DESC, importance DESC
    """)
    fun searchMemories(query: String): Flow<List<HiveMemoryEntity>>

    @Query("""
        SELECT m.* FROM hive_memories m
        INNER JOIN hive_memories_fts fts ON m.id = fts.rowid
        WHERE hive_memories_fts MATCH :ftsQuery
        ORDER BY m.is_pinned DESC, m.importance DESC, m.last_accessed_at DESC
        LIMIT :limit
    """)
    fun searchMemoriesFts(ftsQuery: String, limit: Int = 200): Flow<List<HiveMemoryEntity>>

    @Query("SELECT * FROM hive_memories WHERE memory_key = :key LIMIT 1")
    suspend fun getMemoryByKey(key: String): HiveMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: HiveMemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: HiveMemoryEntity)

    @Query("UPDATE hive_memories SET access_count = access_count + 1, last_accessed_at = :timestamp WHERE id = :id")
    suspend fun recordMemoryAccess(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE hive_memories SET is_pinned = :isPinned WHERE id = :id")
    suspend fun togglePin(id: Long, isPinned: Boolean)

    @Delete
    suspend fun deleteMemory(memory: HiveMemoryEntity)

    @Query("DELETE FROM hive_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM hive_memories")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM hive_memories")
    fun getMemoryCount(): Flow<Int>
}
