package com.example.omniagent.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.omniagent.data.model.InstructionRecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstructionRecipeDao {

    @Query("SELECT * FROM instruction_recipes ORDER BY is_executable_remediation DESC, id ASC")
    fun getAllRecipes(): Flow<List<InstructionRecipeEntity>>

    @Query("SELECT * FROM instruction_recipes WHERE category = :category ORDER BY id ASC")
    fun getRecipesByCategory(category: String): Flow<List<InstructionRecipeEntity>>

    @Query("SELECT * FROM instruction_recipes WHERE is_executable_remediation = 1 ORDER BY id ASC")
    fun getExecutableRemediations(): Flow<List<InstructionRecipeEntity>>

    @Query("""
        SELECT * FROM instruction_recipes
        WHERE title LIKE '%' || :query || '%'
           OR summary LIKE '%' || :query || '%'
           OR code_snippet LIKE '%' || :query || '%'
           OR informational_instructions LIKE '%' || :query || '%'
        ORDER BY is_executable_remediation DESC, id ASC
    """)
    fun searchRecipes(query: String): Flow<List<InstructionRecipeEntity>>

    @Query("SELECT * FROM instruction_recipes WHERE recipe_key = :key LIMIT 1")
    suspend fun getRecipeByKey(key: String): InstructionRecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: InstructionRecipeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(recipes: List<InstructionRecipeEntity>)

    @Update
    suspend fun updateRecipe(recipe: InstructionRecipeEntity)

    @Delete
    suspend fun deleteRecipe(recipe: InstructionRecipeEntity)

    @Query("DELETE FROM instruction_recipes WHERE id = :id")
    suspend fun deleteRecipeById(id: Long)

    @Query("SELECT COUNT(*) FROM instruction_recipes")
    fun getRecipeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM instruction_recipes WHERE is_executable_remediation = 1")
    fun getRemediationScriptCount(): Flow<Int>
}
