package com.example.omniagent.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.omniagent.data.model.HiveMemoryEntity
import com.example.omniagent.data.model.HiveMemoryFtsEntity
import com.example.omniagent.data.model.HiveTask
import com.example.omniagent.data.model.InstructionRecipeEntity
import com.example.omniagent.data.model.IpcLogEntity
import com.example.omniagent.data.model.IpcLogFtsEntity
import com.example.omniagent.data.model.McpEndpointEntity
import com.example.omniagent.data.model.TelemetrySampleEntity
import com.example.omniagent.data.model.TroubleshootIncidentEntity

@Database(
    entities = [
        HiveTask::class,
        HiveMemoryEntity::class,
        HiveMemoryFtsEntity::class,
        TroubleshootIncidentEntity::class,
        InstructionRecipeEntity::class,
        McpEndpointEntity::class,
        TelemetrySampleEntity::class,
        IpcLogEntity::class,
        IpcLogFtsEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class HiveDatabase : RoomDatabase() {
    abstract fun hiveTaskDao(): HiveTaskDao
    abstract fun hiveMemoryDao(): HiveMemoryDao
    abstract fun troubleshootIncidentDao(): TroubleshootIncidentDao
    abstract fun instructionRecipeDao(): InstructionRecipeDao
    abstract fun mcpEndpointDao(): McpEndpointDao
    abstract fun telemetrySampleDao(): TelemetrySampleDao
    abstract fun ipcLogDao(): IpcLogDao

    companion object {
        @Volatile
        private var INSTANCE: HiveDatabase? = null

        /**
         * v1 -> v2: Introduce persistent memories & troubleshoot incident tables with indexes.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hive_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `memory_key` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `source_agent` TEXT NOT NULL,
                        `importance` REAL NOT NULL,
                        `access_count` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `last_accessed_at` INTEGER NOT NULL,
                        `is_pinned` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_hive_memories_memory_key` ON `hive_memories` (`memory_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_memories_category` ON `hive_memories` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_memories_importance` ON `hive_memories` (`importance`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `troubleshoot_incidents` (
                        `incident_id` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `subsystem` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `anomaly_description` TEXT NOT NULL,
                        `root_cause_analysis` TEXT NOT NULL,
                        `remediation_action` TEXT NOT NULL,
                        `remediation_status` TEXT NOT NULL,
                        `execution_output` TEXT NOT NULL,
                        `learned_memory_key` TEXT,
                        PRIMARY KEY(`incident_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_troubleshoot_incidents_subsystem` ON `troubleshoot_incidents` (`subsystem`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_troubleshoot_incidents_remediation_status` ON `troubleshoot_incidents` (`remediation_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_troubleshoot_incidents_timestamp` ON `troubleshoot_incidents` (`timestamp`)")
            }
        }

        /**
         * v2 -> v3: Introduce instruction_recipes knowledge base table with unique recipe_key index.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `instruction_recipes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recipe_key` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `code_snippet` TEXT NOT NULL,
                        `informational_instructions` TEXT NOT NULL,
                        `is_executable_remediation` INTEGER NOT NULL,
                        `execution_command` TEXT NOT NULL,
                        `idempotency_verification_rule` TEXT NOT NULL,
                        `governing_tier` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_instruction_recipes_recipe_key` ON `instruction_recipes` (`recipe_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_instruction_recipes_category` ON `instruction_recipes` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_instruction_recipes_is_executable_remediation` ON `instruction_recipes` (`is_executable_remediation`)")
            }
        }

        /**
         * v3 -> v4: Add secondary query/pruning indexes on hive_tasks and hive_memories.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_tasks_status` ON `hive_tasks` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_tasks_created_at` ON `hive_tasks` (`created_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_memories_is_pinned` ON `hive_memories` (`is_pinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hive_memories_last_accessed_at` ON `hive_memories` (`last_accessed_at`)")
            }
        }

        /**
         * v4 -> v5: Introduce persisted custom MCP endpoints (with Keystore-encrypted auth tokens)
         * and 24-hour persisted telemetry history samples.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mcp_endpoints` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `transport_type` TEXT NOT NULL,
                        `target_uri` TEXT NOT NULL,
                        `encrypted_auth_token` TEXT NOT NULL,
                        `is_custom` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mcp_endpoints_transport_type` ON `mcp_endpoints` (`transport_type`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `telemetry_samples` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `temp_c` REAL NOT NULL,
                        `avail_ram_pct` REAL NOT NULL,
                        `tasks_completed` INTEGER NOT NULL,
                        `events_count` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_telemetry_samples_timestamp` ON `telemetry_samples` (`timestamp`)")
            }
        }

        /**
         * v5 -> v6: Add rotating ipc_logs table, DAG dependency/priority/retry columns on hive_tasks,
         * and optional SHA-256 certificate pin column on mcp_endpoints.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ipc_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `level` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `idempotency_key` TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ipc_logs_timestamp` ON `ipc_logs` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ipc_logs_level` ON `ipc_logs` (`level`)")

                db.execSQL("ALTER TABLE `hive_tasks` ADD COLUMN `priority` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `hive_tasks` ADD COLUMN `depends_on_key` TEXT")
                db.execSQL("ALTER TABLE `hive_tasks` ADD COLUMN `max_retries` INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE `hive_tasks` ADD COLUMN `next_retry_at` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `mcp_endpoints` ADD COLUMN `cert_pin_sha256` TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v6 -> v7: Add FTS4 virtual tables for fast full-text search across hive_memories and ipc_logs,
         * sync triggers, and initial index rebuild.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `hive_memories_fts` USING FTS4(`title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL, content=`hive_memories`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_hive_memories_fts_BEFORE_UPDATE` BEFORE UPDATE ON `hive_memories` BEGIN DELETE FROM `hive_memories_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_hive_memories_fts_BEFORE_DELETE` BEFORE DELETE ON `hive_memories` BEGIN DELETE FROM `hive_memories_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_hive_memories_fts_AFTER_UPDATE` AFTER UPDATE ON `hive_memories` BEGIN INSERT INTO `hive_memories_fts`(`docid`, `title`, `content`, `tags`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`content`, NEW.`tags`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_hive_memories_fts_AFTER_INSERT` AFTER INSERT ON `hive_memories` BEGIN INSERT INTO `hive_memories_fts`(`docid`, `title`, `content`, `tags`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`content`, NEW.`tags`); END"
                )
                db.execSQL("INSERT INTO `hive_memories_fts`(`hive_memories_fts`) VALUES('rebuild')")

                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `ipc_logs_fts` USING FTS4(`source` TEXT NOT NULL, `message` TEXT NOT NULL, content=`ipc_logs`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_ipc_logs_fts_BEFORE_UPDATE` BEFORE UPDATE ON `ipc_logs` BEGIN DELETE FROM `ipc_logs_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_ipc_logs_fts_BEFORE_DELETE` BEFORE DELETE ON `ipc_logs` BEGIN DELETE FROM `ipc_logs_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_ipc_logs_fts_AFTER_UPDATE` AFTER UPDATE ON `ipc_logs` BEGIN INSERT INTO `ipc_logs_fts`(`docid`, `source`, `message`) VALUES (NEW.`rowid`, NEW.`source`, NEW.`message`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_ipc_logs_fts_AFTER_INSERT` AFTER INSERT ON `ipc_logs` BEGIN INSERT INTO `ipc_logs_fts`(`docid`, `source`, `message`) VALUES (NEW.`rowid`, NEW.`source`, NEW.`message`); END"
                )
                db.execSQL("INSERT INTO `ipc_logs_fts`(`ipc_logs_fts`) VALUES('rebuild')")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7
        )

        fun getDatabase(context: Context): HiveDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HiveDatabase::class.java,
                    "android_agent_hive_runixlabs.db"
                )
                    // Core Architectural Invariant: Embedded SQLite WAL + 256MB Memory-Mapped I/O
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(*ALL_MIGRATIONS)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            // Enforce Snapdragon 8 Gen 2 memory-mapped page cache & WAL
                            db.execSQL("PRAGMA mmap_size = 268435456;") // 256MB MMAP
                            db.execSQL("PRAGMA journal_mode = WAL;")
                            db.execSQL("PRAGMA synchronous = NORMAL;")
                            db.execSQL("PRAGMA cache_size = -64000;") // 64MB cache
                            db.execSQL("PRAGMA temp_store = MEMORY;")
                        }
                    })
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
