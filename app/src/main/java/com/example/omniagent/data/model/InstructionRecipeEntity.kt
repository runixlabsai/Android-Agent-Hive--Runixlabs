package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entity representing an entry in the Database of Code and Informational Instructions.
 * Stores production POSIX scripts, runit supervisor configs, SQLite WAL tunings,
 * MCP protocol specifications, and automated remediation recipes governed by Gemini AI.
 */
@Entity(
    tableName = "instruction_recipes",
    indices = [
        Index(value = ["recipe_key"], unique = true),
        Index(value = ["category"]),
        Index(value = ["is_executable_remediation"])
    ]
)
data class InstructionRecipeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "recipe_key")
    val recipeKey: String,

    @ColumnInfo(name = "category")
    val category: String, // POSIX_AUTOMATION, RUNIT_SUPERVISOR, SQLITE_WAL_MMAP, MCP_PROTOCOL, REMEDIATION_SCRIPT, SNAPDRAGON_AFFINITY

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "summary")
    val summary: String,

    @ColumnInfo(name = "code_snippet")
    val codeSnippet: String,

    @ColumnInfo(name = "informational_instructions")
    val informationalInstructions: String,

    @ColumnInfo(name = "is_executable_remediation")
    val isExecutableRemediation: Boolean = false,

    @ColumnInfo(name = "execution_command")
    val executionCommand: String = "",

    @ColumnInfo(name = "idempotency_verification_rule")
    val idempotencyVerificationRule: String,

    @ColumnInfo(name = "governing_tier")
    val governingTier: String = "CORE_INVARIANT", // CORE_INVARIANT, CRITICAL_HEALING, DIAGNOSTIC_RECIPE, GEMINI_SYNTHESIZED

    @ColumnInfo(name = "last_updated_timestamp")
    val lastUpdatedTimestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "version")
    val version: String = "1.0"
)

data class GeminiRemediationPlan(
    val incidentId: String,
    val subsystem: String,
    val rootCauseDiagnosis: String,
    val reasoningChain: String,
    val remediationBashScript: String,
    val idempotencyProof: String,
    val expectedOutcome: String,
    val isAutoExecutable: Boolean = true,
    val executionStatus: String = "PENDING"
)

data class RemediationExecutionReport(
    val scriptKey: String,
    val title: String,
    val isSuccess: Boolean,
    val returnCode: Int,
    val executionLog: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class GeminiGovernorState(
    val isGoverningActive: Boolean = true,
    val activeModel: String = "gemini-3.5-flash",
    val apiKeyConfigured: Boolean = false,
    val autoHealingEnabled: Boolean = true,
    val lastGovernanceCheck: Long = System.currentTimeMillis(),
    val totalScriptsExecuted: Int = 0,
    val totalSelfHealedIncidents: Int = 0,
    val latestAIAnalysis: String = "Gemini Governor active. Monitoring 6 bare-metal subsystems."
)
