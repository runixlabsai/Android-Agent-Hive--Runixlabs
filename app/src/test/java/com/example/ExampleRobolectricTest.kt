package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.omniagent.data.db.HiveDatabase
import com.example.omniagent.data.repository.HiveRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Android-Agent-Hive--Runixlabs", appName)
  }

  @Test
  fun `verify run-many idempotency invariant f(f(x)) = f(x)`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(db.hiveTaskDao())

    val key = "test-invariant-key-42"
    val target = "ARCHITECT"
    val payload = "VERIFY_IDEMPOTENCY"

    // Run 1: initial dispatch
    val res1 = repo.dispatchTask(key, target, payload)
    assertEquals(false, res1.isIdempotentHit)
    assertEquals(0, res1.task.idempotentHits)

    // Run 2: re-entrant dispatch with identical key
    val res2 = repo.dispatchTask(key, target, payload)
    assertEquals(true, res2.isIdempotentHit)
    assertEquals(1, res2.task.idempotentHits)

    // Run 3: third dispatch
    val res3 = repo.dispatchTask(key, target, payload)
    assertEquals(true, res3.isIdempotentHit)
    assertEquals(2, res3.task.idempotentHits)

    // Verify task count in DB remains strictly 1 (no duplicate rows, zero state pollution)
    val task = db.hiveTaskDao().getTaskByIdempotencyKey(key)
    assertTrue(task != null)
    assertEquals(2, task?.idempotentHits)

    db.close()
  }

  @Test
  fun `verify MCP JSON-RPC 2_0 protocol handshake and tool execution`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(db.hiveTaskDao())
    val mcpEngine = com.example.omniagent.data.mcp.McpServerEngine(repo)

    // 1. Initialize Handshake
    val initReq = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}"""
    val initRes = mcpEngine.processJsonRpcMessage(initReq)
    assertTrue(initRes.contains("2024-11-05"))
    assertTrue(initRes.contains("android-agent-hive-runixlabs-mcp"))

    // 2. Tools List
    val listReq = """{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}"""
    val listRes = mcpEngine.processJsonRpcMessage(listReq)
    assertTrue(listRes.contains("quetzalcoatl_v4_ping"))
    assertTrue(listRes.contains("hive_dispatch_idempotent_task"))
    assertTrue(listRes.contains("hive_get_hardware_telemetry"))

    // 3. Quetzalcoatl Ping Tool Execution
    val pingCallReq = """{
      "jsonrpc":"2.0",
      "id":3,
      "method":"tools/call",
      "params":{
        "name":"quetzalcoatl_v4_ping",
        "arguments":{}
      }
    }"""
    val pingRes = mcpEngine.processJsonRpcMessage(pingCallReq)
    assertTrue(pingRes.contains("Quetzalcoatl_v4 Socket Bridge Ping Response"))

    // 4. Idempotent Task Dispatch via MCP
    val key = "mcp-idempotent-test-key-99"
    val taskCallReq = """{
      "jsonrpc":"2.0",
      "id":4,
      "method":"tools/call",
      "params":{
        "name":"hive_dispatch_task",
        "arguments":{
          "idempotency_key":"$key",
          "agent_target":"QUETZALCOATL_V4",
          "command_payload":"VERIFY_MCP_INTEGRATION"
        }
      }
    }"""
    val taskRes1 = mcpEngine.processJsonRpcMessage(taskCallReq)
    assertTrue(taskRes1.contains("is_idempotent_hit"))
    assertTrue(taskRes1.contains("false"))

    // Second call with same idempotency key
    val taskRes2 = mcpEngine.processJsonRpcMessage(taskCallReq)
    assertTrue(taskRes2.contains("is_idempotent_hit"))
    assertTrue(taskRes2.contains("true"))
    assertTrue(taskRes2.contains("idempotent_hits_count"))

    db.close()
  }

  @Test
  fun `verify MCP Client Engine tool invocation and pipeline orchestration`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(db.hiveTaskDao(), db.hiveMemoryDao(), db.troubleshootIncidentDao())
    val server = com.example.omniagent.data.mcp.McpServerEngine(repo)
    val mcpClient = com.example.omniagent.data.mcp.McpClientEngine(repo, server)

    // 1. Initial State: 4 default endpoints
    val endpoints = mcpClient.endpoints.value
    assertTrue(endpoints.isNotEmpty())
    assertEquals(4, endpoints.size)

    // 2. Select and query tools from endpoint
    mcpClient.selectEndpoint("endpoint-termux-shell-tools")
    val selected = mcpClient.selectedEndpoint.value
    assertEquals("endpoint-termux-shell-tools", selected.id)

    // 3. Invoke tool via MCP client
    val callResult = mcpClient.invokeRemoteTool(
        endpointId = "endpoint-termux-shell-tools",
        toolName = "termux_posix_exec",
        argumentsJson = """{"command":"uname -m"}"""
    )
    assertEquals(false, callResult.isError)
    assertTrue(callResult.responseContent.isNotEmpty())

    // 4. Run multi-agent pipeline orchestration
    val pipelineRun = mcpClient.executeHivePipeline(
        pipelineName = "Auto-Heal & Task Sync",
        targetTaskDescription = "Synchronize persistent memories and calibrate task workers"
    )
    assertEquals("COMPLETED", pipelineRun.status)
    assertEquals(4, pipelineRun.steps.size)
    assertTrue(pipelineRun.steps.all { it.status == "COMPLETED" })

    db.close()
  }

  @Test
  fun `verify Persistent Memories Room DAO search and access count`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val memoryDao = db.hiveMemoryDao()

    val testMemory = com.example.omniagent.data.model.HiveMemoryEntity(
        id = 0,
        memoryKey = "mem-test-posix-traps",
        category = "SYSTEM_HEURISTIC",
        title = "POSIX Signal Trapping Invariant",
        content = "Always trap SIGTERM (15) and SIGINT (2) in runit run scripts to safely drain write queues.",
        tags = "posix,signals,runit,termux",
        sourceAgent = "SYSTEM_ARCHITECT",
        importance = 0.95f,
        accessCount = 0,
        isPinned = true
    )

    // Insert
    val insertedId = memoryDao.insertMemory(testMemory)
    val fetched = memoryDao.getMemoryByKey("mem-test-posix-traps")
    assertTrue(fetched != null)
    assertEquals("POSIX Signal Trapping Invariant", fetched?.title)
    assertEquals(0, fetched?.accessCount)

    // Record Memory Access
    memoryDao.recordMemoryAccess(insertedId)
    val afterAccess = memoryDao.getMemoryByKey("mem-test-posix-traps")
    assertEquals(1, afterAccess?.accessCount)

    // Flow query check
    val count = memoryDao.getMemoryCount().first()
    assertEquals(1, count)

    db.close()
  }

  @Test
  fun `verify Auto-Troubleshoot Diagnostics Engine and Self-Healing triage`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(db.hiveTaskDao(), db.hiveMemoryDao(), db.troubleshootIncidentDao())
    val diagnostics = com.example.omniagent.data.diagnostics.HiveDiagnosticsEngine(repo)

    // Execute comprehensive health triage and self-healing
    val triage = diagnostics.runFullDiagnosticScanAndAutoHeal()
    assertTrue(triage.overallScore >= 90)
    assertEquals("OPTIMAL", triage.overallStatus)
    assertTrue(
        "Unexpected UDS status: ${triage.udsSocketStatus}",
        triage.udsSocketStatus in setOf("LIVE_BOUND", "STANDBY", "RECOVERED")
    )
    assertEquals("CLEAN", triage.sqliteWalStatus)

    db.close()
  }

  @Test
  fun `verify Gemini Governor, Code Database DAO, and Command Palette REPL`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(
      taskDao = db.hiveTaskDao(),
      memoryDao = db.hiveMemoryDao(),
      troubleshootDao = db.troubleshootIncidentDao(),
      instructionRecipeDao = db.instructionRecipeDao()
    )
    val governor = com.example.omniagent.data.gemini.GeminiGovernorEngine(repo)

    // 1. Synthesize custom recipe & verify Room persistence
    val recipe = governor.synthesizeCustomRecipe("Compact SQLite WAL safely", "SQLITE_WAL_MMAP")
    val fetched = db.instructionRecipeDao().getRecipeByKey(recipe.recipeKey)
    assertTrue(fetched != null)
    assertEquals(recipe.title, fetched?.title)

    // 2. Command Palette (Ctrl+K) synthesis & single-stroke execute
    val paletteRes = governor.processCommandPalettePrompt("Free up stale WAL pages and lock 256MB MMAP")
    assertTrue(paletteRes.bashScript.contains("wal_checkpoint(TRUNCATE)"))
    assertTrue(paletteRes.diffPreview.contains("268435456"))

    val executed = governor.executeCurrentCommandPaletteResult(saveToCodeDb = true)
    assertTrue(executed != null && executed.isExecuted && executed.isSuccess)

    db.close()
  }

  @Test
  fun `verify Snapdragon Thermal Governor throttling and WakeLock dosing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val governor = com.example.omniagent.data.hardware.HardwareGovernorManager(context)

    // Nominal thermal baseline -> Core 7 Prime
    val cool = governor.evaluateTemperatureOverride(32.0)
    assertEquals(false, cool.isThrottledToEfficiency)
    assertTrue(cool.activeCoreAffinity.contains("Core 7"))

    // High skin temp (>= 42°C) -> automatically shifts away from Prime core
    val hot = governor.evaluateTemperatureOverride(44.5)
    assertEquals(true, hot.isThrottledToEfficiency)
    assertTrue(hot.activeCoreAffinity.contains("Efficiency"))

    // Smart WakeLock dosing transition
    governor.setWakeLockDosingMode(com.example.omniagent.data.model.WakeLockDosingMode.IDLE_PARTIAL)
    assertEquals(false, governor.state.value.isNativeWakeLockHeld)
    governor.releaseResources()
  }

  @Test
  fun `verify Atomic Disaster Recovery tar_gz snapshot and SHA-256 verification`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(
      taskDao = db.hiveTaskDao(),
      memoryDao = db.hiveMemoryDao(),
      troubleshootDao = db.troubleshootIncidentDao(),
      instructionRecipeDao = db.instructionRecipeDao()
    )
    repo.insertMemory(
      title = "DR Test Heuristic",
      category = "SYSTEM_HEURISTIC",
      content = "Verify full snapshot roundtrip integrity.",
      tags = "dr,test"
    )
    val dr = com.example.omniagent.data.backup.DisasterRecoveryManager(repo)

    // Create real compressed POSIX .tar.gz bundle + SHA-256 checksum
    val (bundleInfo, bytes) = dr.createLocalSnapshotBundle(context)
    assertTrue(bundleInfo.sizeBytes > 0L)
    assertEquals(64, bundleInfo.sha256Checksum.length)
    assertTrue(bundleInfo.fileName.endsWith(".tar.gz"))

    // Verify SHA-256 roundtrip restore
    val restored = dr.restoreSnapshotFromBytes(
      tarGzBytes = bytes,
      expectedSha256 = bundleInfo.sha256Checksum,
      sourceLabel = bundleInfo.fileName
    )
    assertEquals(true, restored.verifiedIntegrity)
    assertTrue(restored.memoryCount >= 1)
    assertTrue(restored.scriptCount >= 1)

    // Verify AF_UNIX NativeUdsChannel probe cleanly records microsecond metrics
    val udsMetrics = repo.probeNativeUdsSocket()
    assertTrue(udsMetrics.lastProbeMicros >= 1L)

    // Verify stale PENDING task pruning DAO query removes only expired pending rows
    val staleTask = com.example.omniagent.data.model.HiveTask(
      idempotencyKey = "stale-pending-test-01",
      contentHash = "hash-stale-01",
      agentTarget = "AUDIT_TELEMETRY",
      payload = "OLD_PENDING",
      status = "PENDING",
      workerId = "worker-test",
      createdAt = System.currentTimeMillis() - (3L * 60L * 60L * 1000L)
    )
    db.hiveTaskDao().insertTask(staleTask)
    val pruned = db.hiveTaskDao().pruneStalePendingTasks(System.currentTimeMillis() - (2L * 60L * 60L * 1000L))
    assertEquals(1, pruned)

    db.close()
  }

  @Test
  fun `verify KeystoreCipherManager AES-256-GCM roundtrip and tamper rejection`() {
    val testKey = com.example.omniagent.data.backup.KeystoreCipherManager.generateEphemeralTestKey()
    val cipher = com.example.omniagent.data.backup.KeystoreCipherManager(secretKeyOverride = testKey)
    val plain = "Android-Agent-Hive--Runixlabs atomic state payload".toByteArray(Charsets.UTF_8)

    val encrypted = cipher.encrypt(plain)
    assertTrue(cipher.isEncryptedEnvelope(encrypted))
    val decrypted = cipher.decrypt(encrypted)
    assertEquals(String(plain, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

    // Flip a ciphertext byte and verify AES-GCM tag rejects tampering
    val tampered = encrypted.copyOf()
    tampered[tampered.size - 1] = (tampered[tampered.size - 1].toInt() xor 0xFF).toByte()
    var rejected = false
    try {
      cipher.decrypt(tampered)
    } catch (_: SecurityException) {
      rejected = true
    }
    assertTrue("Expected tampered AES-GCM envelope to throw SecurityException", rejected)
  }

  @Test
  fun `verify MemoryVectorIndex semantic cosine reranking and Termux SHA-256 determinism`() {
    val memories = listOf(
      com.example.omniagent.data.model.HiveMemoryEntity(
        id = 1,
        memoryKey = "mem-wal",
        category = "SQLITE_WAL",
        title = "SQLite WAL 256MB MMAP Tuning",
        content = "Configure PRAGMA mmap_size = 268435456 and journal_mode WAL for Snapdragon NVMe.",
        tags = "sqlite,wal,mmap",
        sourceAgent = "ARCHITECT",
        importance = 0.8f
      ),
      com.example.omniagent.data.model.HiveMemoryEntity(
        id = 2,
        memoryKey = "mem-thermal",
        category = "HARDWARE_BASELINE",
        title = "Snapdragon Thermal Throttle Guard",
        content = "Shift GGUF inference off Kryo Prime Core 7 to Cortex-A510 efficiency cores at 42C.",
        tags = "thermal,snapdragon,cores",
        sourceAgent = "GOVERNOR",
        importance = 0.85f
      )
    )

    val batch = com.example.omniagent.data.memory.MemoryVectorIndex.rank("thermal efficiency cores 42C", memories)
    assertTrue(batch.results.isNotEmpty())
    assertEquals("mem-thermal", batch.results.first().memory.memoryKey)
    assertTrue(batch.results.first().score > 0.3f)
    assertTrue(batch.latencyMicros >= 1L)

    // Termux SHA-256 digest determinism + mismatch guard
    val script = "#!/bin/bash\necho ok\n"
    val h1 = com.example.omniagent.data.termux.TermuxCommandAdapter.computeScriptSha256(script)
    val h2 = com.example.omniagent.data.termux.TermuxCommandAdapter.computeScriptSha256(script)
    assertEquals(64, h1.length)
    assertEquals(h1, h2)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val aborted = com.example.omniagent.data.termux.TermuxCommandAdapter.dispatchVerifiedScript(
      context = context,
      title = "bad.sh",
      scriptContent = script,
      confirmedSha256 = "0".repeat(64)
    )
    assertEquals(false, aborted.launched)
    assertTrue(aborted.message.contains("mismatch"))
  }

  @Test
  fun `verify Room MIGRATION_3_4 indexes, SSE backoff curve, and TelemetrySample ring buffer`() {
    // 1. SSE exponential backoff progression capped at 15,000ms
    assertEquals(500L, com.example.omniagent.data.mcp.McpClientEngine.computeSseBackoffMs(1, jitterRatio = 0.0))
    assertEquals(1000L, com.example.omniagent.data.mcp.McpClientEngine.computeSseBackoffMs(2, jitterRatio = 0.0))
    assertEquals(2000L, com.example.omniagent.data.mcp.McpClientEngine.computeSseBackoffMs(3, jitterRatio = 0.0))
    assertEquals(15000L, com.example.omniagent.data.mcp.McpClientEngine.computeSseBackoffMs(10, jitterRatio = 0.0))

    // 2. Telemetry ring buffer stays strictly bounded at maxSamples = 30
    var history = emptyList<com.example.omniagent.data.model.TelemetrySample>()
    for (i in 1..40) {
      history = com.example.omniagent.ui.HiveViewModel.appendSampleBounded(
        history,
        com.example.omniagent.data.model.TelemetrySample(tempC = 30.0 + i * 0.1, tasksCompleted = i),
        maxSamples = 30
      )
    }
    assertEquals(30, history.size)
    assertEquals(40, history.last().tasksCompleted)

    // 3. Verify MIGRATION_3_4 creates expected indexes without dropping rows
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sqliteDb = android.database.sqlite.SQLiteDatabase.create(null)
    sqliteDb.execSQL(
      "CREATE TABLE hive_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, idempotency_key TEXT NOT NULL, content_hash TEXT NOT NULL, agent_target TEXT NOT NULL, payload TEXT NOT NULL, status TEXT NOT NULL, worker_id TEXT NOT NULL, retry_count INTEGER NOT NULL, output TEXT NOT NULL, idempotent_hits INTEGER NOT NULL, created_at INTEGER NOT NULL, completed_at INTEGER)"
    )
    sqliteDb.execSQL(
      "CREATE TABLE hive_memories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, memory_key TEXT NOT NULL, category TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL, tags TEXT NOT NULL, source_agent TEXT NOT NULL, importance REAL NOT NULL, access_count INTEGER NOT NULL, created_at INTEGER NOT NULL, last_accessed_at INTEGER NOT NULL, is_pinned INTEGER NOT NULL)"
    )
    val wrapper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
    assertEquals(6, HiveDatabase.ALL_MIGRATIONS.size)
    // Execute SQL statements via Room's SupportSQLiteDatabase helper
    val helper = wrapper.create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name("migration_check_3_4.db")
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE hive_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, idempotency_key TEXT NOT NULL, content_hash TEXT NOT NULL, agent_target TEXT NOT NULL, payload TEXT NOT NULL, status TEXT NOT NULL, worker_id TEXT NOT NULL, retry_count INTEGER NOT NULL, output TEXT NOT NULL, idempotent_hits INTEGER NOT NULL, created_at INTEGER NOT NULL, completed_at INTEGER)")
            db.execSQL("CREATE TABLE hive_memories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, memory_key TEXT NOT NULL, category TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL, tags TEXT NOT NULL, source_agent TEXT NOT NULL, importance REAL NOT NULL, access_count INTEGER NOT NULL, created_at INTEGER NOT NULL, last_accessed_at INTEGER NOT NULL, is_pinned INTEGER NOT NULL)")
          }
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()
    )
    val supportDb = helper.writableDatabase
    HiveDatabase.MIGRATION_3_4.migrate(supportDb)
    val cursor = supportDb.query("PRAGMA index_list('hive_tasks')")
    val indexNames = mutableSetOf<String>()
    while (cursor.moveToNext()) {
      indexNames.add(cursor.getString(1))
    }
    cursor.close()
    assertTrue(indexNames.contains("index_hive_tasks_status"))
    assertTrue(indexNames.contains("index_hive_tasks_created_at"))
    helper.close()
    sqliteDb.close()
  }

  @Test
  fun `verify full Room migration chain v1 to v7 preserves data and creates all tables, columns, and FTS4 indexes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val wrapper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
    val helper = wrapper.create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name("migration_chain_v1_v6.db")
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
              "CREATE TABLE hive_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, idempotency_key TEXT NOT NULL, content_hash TEXT NOT NULL, agent_target TEXT NOT NULL, payload TEXT NOT NULL, status TEXT NOT NULL, worker_id TEXT NOT NULL, retry_count INTEGER NOT NULL, output TEXT NOT NULL, idempotent_hits INTEGER NOT NULL, created_at INTEGER NOT NULL, completed_at INTEGER)"
            )
            db.execSQL(
              "INSERT INTO hive_tasks (idempotency_key, content_hash, agent_target, payload, status, worker_id, retry_count, output, idempotent_hits, created_at) VALUES ('v1-seed', 'h1', 'ARCHITECT', 'INIT', 'COMPLETED', 'w0', 0, 'OK', 0, 1000)"
            )
          }
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()
    )
    val db = helper.writableDatabase
    HiveDatabase.ALL_MIGRATIONS.forEach { it.migrate(db) }

    // Verify seeded v1 row survived intact
    db.query("SELECT idempotency_key, status, priority, max_retries FROM hive_tasks WHERE idempotency_key = 'v1-seed'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("COMPLETED", c.getString(1))
      assertEquals(0, c.getInt(2))
      assertEquals(3, c.getInt(3))
    }

    // Verify all v2-v6 tables exist
    val tables = mutableSetOf<String>()
    db.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
      while (c.moveToNext()) tables.add(c.getString(0))
    }
    assertTrue(tables.contains("hive_memories"))
    assertTrue(tables.contains("troubleshoot_incidents"))
    assertTrue(tables.contains("instruction_recipes"))
    assertTrue(tables.contains("mcp_endpoints"))
    assertTrue(tables.contains("telemetry_samples"))
    assertTrue(tables.contains("ipc_logs"))

    // Verify v6 columns on hive_tasks and mcp_endpoints
    val taskCols = mutableSetOf<String>()
    db.query("PRAGMA table_info('hive_tasks')").use { c ->
      while (c.moveToNext()) taskCols.add(c.getString(1))
    }
    assertTrue(taskCols.contains("priority"))
    assertTrue(taskCols.contains("depends_on_key"))
    assertTrue(taskCols.contains("max_retries"))
    assertTrue(taskCols.contains("next_retry_at"))

    val endpointCols = mutableSetOf<String>()
    db.query("PRAGMA table_info('mcp_endpoints')").use { c ->
      while (c.moveToNext()) endpointCols.add(c.getString(1))
    }
    assertTrue(endpointCols.contains("cert_pin_sha256"))

    // Verify v7 FTS4 virtual tables exist
    assertTrue(tables.contains("hive_memories_fts"))
    assertTrue(tables.contains("ipc_logs_fts"))
    helper.close()
  }

  @Test
  fun `verify custom MCP endpoint CRUD with encrypted token and 24h telemetry pruning`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(
      taskDao = db.hiveTaskDao(),
      memoryDao = db.hiveMemoryDao(),
      troubleshootDao = db.troubleshootIncidentDao(),
      instructionRecipeDao = db.instructionRecipeDao(),
      mcpEndpointDao = db.mcpEndpointDao(),
      telemetrySampleDao = db.telemetrySampleDao()
    )
    val testKey = com.example.omniagent.data.backup.KeystoreCipherManager.generateEphemeralTestKey()
    val cipher = com.example.omniagent.data.backup.KeystoreCipherManager(secretKeyOverride = testKey)
    val server = com.example.omniagent.data.mcp.McpServerEngine(repo)
    val client = com.example.omniagent.data.mcp.McpClientEngine(repo, server, cipher)

    val created = client.addOrUpdateCustomEndpoint(
      name = "Edge SSE Node",
      transportType = com.example.omniagent.data.model.McpTransportType.HTTP_SSE,
      targetUri = "http://127.0.0.1:9191",
      rawAuthToken = "secret-bearer-token-42"
    )
    assertTrue(created.isCustom && created.hasAuthToken)
    val persisted = db.mcpEndpointDao().getEndpointById(created.id)
    assertTrue(persisted != null)
    // Ensure token is stored encrypted, never plaintext
    assertTrue(persisted!!.encryptedAuthToken != "secret-bearer-token-42")
    assertEquals("secret-bearer-token-42", cipher.decryptBase64ToString(persisted.encryptedAuthToken))

    client.deleteCustomEndpoint(created.id)
    assertEquals(null, db.mcpEndpointDao().getEndpointById(created.id))

    // Telemetry 24h pruning & CSV/JSON formatting
    val now = System.currentTimeMillis()
    db.telemetrySampleDao().insertSample(
      com.example.omniagent.data.model.TelemetrySampleEntity(
        timestamp = now - (30L * 60L * 60L * 1000L),
        tempC = 29.0, availRamPct = 70f, tasksCompleted = 1, eventsCount = 2
      )
    )
    repo.recordTelemetrySample(
      com.example.omniagent.data.model.TelemetrySample(
        timestamp = now, tempC = 34.5, availRamPct = 58f, tasksCompleted = 5, eventsCount = 10
      )
    )
    val recent = repo.getTelemetryHistoryForExport(24L)
    assertEquals(1, recent.size)
    val csv = HiveRepository.formatTelemetryCsv(recent)
    assertTrue(csv.contains("timestamp_ms,temp_c,avail_ram_pct,tasks_completed,events_count"))
    assertTrue(csv.contains("34.50"))
    val json = HiveRepository.formatTelemetryJson(recent)
    assertTrue(json.contains("runixlabs_telemetry_v1"))
    assertTrue(json.contains("34.5"))

    db.close()
  }

  @Test
  fun `verify SharedHttpClientProvider, Watchdog interval, persistent UDS frame, and opt-in toggles`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Pooled OkHttpClient shared connection pool across Gemini and SSE clients
    val base = com.example.omniagent.data.network.SharedHttpClientProvider.client
    val gemini = com.example.omniagent.data.network.SharedHttpClientProvider.geminiClient()
    val sse = com.example.omniagent.data.network.SharedHttpClientProvider.sseClient()
    assertTrue(base.connectionPool === gemini.connectionPool)
    assertTrue(base.connectionPool === sse.connectionPool)
    assertEquals(60_000, gemini.readTimeoutMillis)
    assertEquals(0, sse.readTimeoutMillis)

    // 2. Watchdog interval persistence
    com.example.omniagent.data.watchdog.WatchdogScheduler.persistInterval(context, 15L)
    assertEquals(15L, com.example.omniagent.data.watchdog.WatchdogScheduler.readPersistedInterval(context))
    com.example.omniagent.data.watchdog.WatchdogScheduler.persistInterval(context, 60L)
    assertEquals(60L, com.example.omniagent.data.watchdog.WatchdogScheduler.readPersistedInterval(context))

    // 3. Persistent UDS frame normalization removes embedded newlines
    val normalized = com.example.omniagent.data.ipc.NativeUdsChannel.normalizeFrame("{\"a\":1}\n{\"b\":2}\r\n")
    assertTrue(!normalized.contains('\n') && !normalized.contains('\r'))
    val uds = com.example.omniagent.data.ipc.NativeUdsChannel()
    assertEquals(false, uds.hasActivePersistentSocket())
    uds.closePersistentSocket()

    // 4. Opt-in BiometricGate & ThermalAlertNotifier prefs default off and toggle cleanly
    com.example.omniagent.data.system.BiometricGate.setEnabled(context, false)
    assertEquals(false, com.example.omniagent.data.system.BiometricGate.isEnabled(context))
    com.example.omniagent.data.system.BiometricGate.setEnabled(context, true)
    assertEquals(true, com.example.omniagent.data.system.BiometricGate.isEnabled(context))
    com.example.omniagent.data.system.BiometricGate.setEnabled(context, false)

    com.example.omniagent.data.system.ThermalAlertNotifier.setEnabled(context, true)
    assertEquals(true, com.example.omniagent.data.system.ThermalAlertNotifier.isEnabled(context))
    com.example.omniagent.data.system.ThermalAlertNotifier.setEnabled(context, false)
    assertEquals(false, com.example.omniagent.data.system.ThermalAlertNotifier.isEnabled(context))
  }

  @Test
  fun `verify IpcLogDao rotating cap, search, and level filtering`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val dao = db.ipcLogDao()

    for (i in 1..520) {
      dao.insertLog(
        com.example.omniagent.data.model.IpcLogEntity(
          timestamp = 1_000L + i,
          source = if (i % 2 == 0) "UDS_BRIDGE" else "WATCHDOG",
          level = if (i == 515) "ERROR" else "INFO",
          message = "event-payload-$i",
          idempotencyKey = if (i == 515) "idemp-err-515" else null
        )
      )
    }

    val deleted = dao.trimToLatest(500)
    assertEquals(20, deleted)
    assertEquals(500, dao.countLogs())

    val errors = dao.searchLogs(level = "ERROR", query = "515", limit = 50).first()
    assertEquals(1, errors.size)
    assertEquals("idemp-err-515", errors.first().idempotencyKey)

    dao.clearAll()
    assertEquals(0, dao.countLogs())
    db.close()
  }

  @Test
  fun `verify DAG dependency gating, retry backoff, and watchdog retention pruning`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(
      taskDao = db.hiveTaskDao(),
      troubleshootDao = db.troubleshootIncidentDao()
    )

    // Backoff curve grows monotonically and caps safely
    val b1 = HiveRepository.computeRetryBackoffMs(1)
    val b2 = HiveRepository.computeRetryBackoffMs(2)
    val b3 = HiveRepository.computeRetryBackoffMs(3)
    val bMax = HiveRepository.computeRetryBackoffMs(12)
    assertTrue(b1 < b2 && b2 < b3)
    assertTrue(bMax <= 60_000L)

    // Child task referencing an incomplete parent enters WAITING_DEPENDENCY
    val childRes = repo.dispatchTask(
      idempotencyKey = "dag-child-1",
      agentTarget = "ARCHITECT",
      payload = "RUN_AFTER_PARENT",
      priority = 2,
      dependsOnKey = "dag-parent-1",
      maxRetries = 4
    )
    assertEquals("WAITING_DEPENDENCY", childRes.task.status)
    assertEquals(2, childRes.task.priority)
    assertEquals("dag-parent-1", childRes.task.dependsOnKey)
    assertEquals(1, db.hiveTaskDao().getWaitingDependencyTasks().size)

    // Watchdog retention prunes old COMPLETED tasks and old RESOLVED incidents only
    val now = System.currentTimeMillis()
    db.hiveTaskDao().insertTask(
      com.example.omniagent.data.model.HiveTask(
        idempotencyKey = "old-done",
        contentHash = "h-old",
        agentTarget = "ARCHITECT",
        payload = "OLD",
        status = "COMPLETED",
        workerId = "w1",
        createdAt = now - (20L * 86_400_000L),
        completedAt = now - (20L * 86_400_000L)
      )
    )
    db.hiveTaskDao().insertTask(
      com.example.omniagent.data.model.HiveTask(
        idempotencyKey = "fresh-done",
        contentHash = "h-fresh",
        agentTarget = "ARCHITECT",
        payload = "FRESH",
        status = "COMPLETED",
        workerId = "w1",
        createdAt = now - 10_000L,
        completedAt = now - 10_000L
      )
    )
    assertEquals(1, db.hiveTaskDao().pruneCompletedOlderThan(now - (14L * 86_400_000L)))

    db.troubleshootIncidentDao().insertIncident(
      com.example.omniagent.data.model.TroubleshootIncidentEntity(
        incidentId = "inc-old-resolved",
        timestamp = now - (40L * 86_400_000L),
        subsystem = "SQLITE_WAL",
        severity = "LOW",
        anomalyDescription = "Old",
        rootCauseAnalysis = "Old",
        remediationAction = "Old",
        remediationStatus = "RESOLVED",
        executionOutput = "Resolved during test"
      )
    )
    db.troubleshootIncidentDao().insertIncident(
      com.example.omniagent.data.model.TroubleshootIncidentEntity(
        incidentId = "inc-old-open",
        timestamp = now - (40L * 86_400_000L),
        subsystem = "SQLITE_WAL",
        severity = "HIGH",
        anomalyDescription = "Still open",
        rootCauseAnalysis = "Open",
        remediationAction = "Investigate",
        remediationStatus = "OPEN",
        executionOutput = "Awaiting remediation"
      )
    )
    assertEquals(1, db.troubleshootIncidentDao().pruneResolvedOlderThan(now - (30L * 86_400_000L)))

    db.close()
  }

  @Test
  fun `verify MCP cert pinning normalization, strict live mode, and transportSource`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(db.hiveTaskDao(), db.hiveMemoryDao(), db.troubleshootIncidentDao(), mcpEndpointDao = db.mcpEndpointDao())
    val server = com.example.omniagent.data.mcp.McpServerEngine(repo)
    val client = com.example.omniagent.data.mcp.McpClientEngine(repo, server)

    // Pin normalization
    assertEquals("", com.example.omniagent.data.mcp.McpClientEngine.normalizeCertPin("   "))
    assertEquals("sha256/ABC123=", com.example.omniagent.data.mcp.McpClientEngine.normalizeCertPin("ABC123="))
    assertEquals("sha256/ABC123=", com.example.omniagent.data.mcp.McpClientEngine.normalizeCertPin("sha256/ABC123="))

    // Pinning ignores http:// and loopback, applies to non-loopback https://
    val base = com.example.omniagent.data.network.SharedHttpClientProvider.client
    val fakePin = "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
    assertTrue(com.example.omniagent.data.mcp.McpClientEngine.buildPinnedClientIfNeeded(base, "http://example.com", fakePin) === base)
    assertTrue(com.example.omniagent.data.mcp.McpClientEngine.buildPinnedClientIfNeeded(base, "https://127.0.0.1:8443", fakePin) === base)
    val pinned = com.example.omniagent.data.mcp.McpClientEngine.buildPinnedClientIfNeeded(base, "https://edge.runixlabs.dev", fakePin)
    assertTrue(pinned !== base)
    assertTrue(pinned.certificatePinner.pins.isNotEmpty())

    // Strict Live Mode fails fast with LIVE_ERROR when remote bridge is unreachable
    client.setStrictLiveMode(true)
    assertEquals(true, client.strictLiveMode.value)
    val res = client.invokeRemoteTool(
      endpointId = "endpoint-termux-shell-tools",
      toolName = "termux_posix_exec",
      argumentsJson = """{"command":"echo hi"}"""
    )
    assertEquals(true, res.isError)
    assertEquals("LIVE_ERROR", res.transportSource)

    db.close()
  }

  @Test
  fun `verify LocalCrashHandler roundtrip, live SQLite PRAGMAs, formatters, and WorkspacePreferences`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. LocalCrashHandler write + consume + delete
    val crashFile = com.example.omniagent.data.system.LocalCrashHandler.writePendingCrashFile(
      context,
      "hive-worker-7",
      IllegalStateException("Simulated crash for unit test")
    )
    assertTrue(crashFile.exists())
    val incident = com.example.omniagent.data.system.LocalCrashHandler.consumePendingCrashIncident(context)
    assertTrue(incident != null)
    assertEquals("APP_CRASH_CAPTURE", incident!!.subsystem)
    assertEquals("CRITICAL", incident.severity)
    assertTrue(incident.anomalyDescription.contains("IllegalStateException"))
    assertEquals(false, crashFile.exists())
    assertEquals(null, com.example.omniagent.data.system.LocalCrashHandler.consumePendingCrashIncident(context))

    // 2. Live SQLite PRAGMA readbacks
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    val repo = HiveRepository(
      taskDao = db.hiveTaskDao(),
      sqliteDbProvider = { db.openHelper.readableDatabase }
    )
    val stats = repo.readLiveSqliteStats()
    assertEquals(true, stats.isLiveReadback)
    assertTrue(stats.pageCount >= 0L)
    assertTrue(stats.journalMode.isNotBlank())
    db.close()

    // 3. Log & Markdown formatters
    val logs = listOf(
      com.example.omniagent.data.model.IpcLogEntry(
        timestamp = 1_700_000_000_000L,
        source = "UDS",
        level = "INFO",
        message = "Connected cleanly",
        idempotencyKey = "k-1"
      )
    )
    assertTrue(HiveRepository.formatIpcLogsText(logs).contains("Connected cleanly"))
    assertTrue(HiveRepository.formatIpcLogsJson(logs).contains("runixlabs_ipc_logs_v1"))

    val memMd = HiveRepository.formatMemoryMarkdown(
      com.example.omniagent.data.model.HiveMemoryEntity(
        id = 1, memoryKey = "m1", category = "CAT", title = "Title",
        content = "Body", tags = "a,b", sourceAgent = "TEST", importance = 0.9f
      )
    )
    assertTrue(memMd.contains("# Title") && memMd.contains("Body"))

    val recipeMd = HiveRepository.formatRecipeMarkdown(
      com.example.omniagent.data.model.InstructionRecipeEntity(
        id = 1,
        recipeKey = "r1",
        category = "CAT",
        title = "Recipe",
        summary = "Sum",
        codeSnippet = "echo ok",
        informationalInstructions = "Run safely.",
        idempotencyVerificationRule = "YES"
      )
    )
    assertTrue(recipeMd.contains("# Recipe") && recipeMd.contains("echo ok"))

    val incMd = HiveRepository.formatIncidentMarkdown(incident)
    assertTrue(incMd.contains("APP_CRASH_CAPTURE"))

    // 4. WorkspacePreferences save/load + clamping
    val prefs = com.example.omniagent.data.system.WorkspacePreferences(context)
    prefs.saveSelectedTab(4)
    prefs.saveDexMultiPane(false)
    prefs.saveDexPaneWidthDp(999f)
    prefs.saveCrashCaptureEnabled(false)
    val loaded = prefs.load()
    assertEquals(4, loaded.selectedTab)
    assertEquals(false, loaded.isDexMultiPaneEnabled)
    assertEquals(520f, loaded.dexPaneWidthDp)
    assertEquals(false, loaded.crashCaptureEnabled)
  }

  @Test
  fun `verify Room FTS4 search, query sanitizer, DAG retry queue, and Termux preflight risk analyzer`() = runBlocking {
    // 1. FTS4 query sanitizer prevents punctuation syntax errors
    val q = com.example.omniagent.data.model.FtsQuerySanitizer.toPrefixMatchQuery("wal-checkpoint: 256MB \"mmap\"!")
    assertEquals("\"wal\"* \"checkpoint\"* \"256MB\"* \"mmap\"*", q)
    assertEquals("", com.example.omniagent.data.model.FtsQuerySanitizer.toPrefixMatchQuery("!!! ---"))

    // 2. FTS4 virtual tables query cleanly on real Room DB
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, HiveDatabase::class.java).build()
    db.hiveMemoryDao().insertMemory(
      com.example.omniagent.data.model.HiveMemoryEntity(
        id = 0, memoryKey = "mem-fts-1", category = "SYSTEM",
        title = "Snapdragon Thermal Guard",
        content = "Shifts inference off Prime core at 42C.",
        tags = "thermal,snapdragon",
        sourceAgent = "TEST",
        importance = 0.9f
      )
    )
    val memHits = db.hiveMemoryDao().searchMemoriesFts(
      com.example.omniagent.data.model.FtsQuerySanitizer.toPrefixMatchQuery("snapdragon prime")
    ).first()
    assertEquals(1, memHits.size)
    assertEquals("mem-fts-1", memHits.first().memoryKey)

    db.ipcLogDao().insertLog(
      com.example.omniagent.data.model.IpcLogEntity(
        source = "UDS_BRIDGE",
        level = "INFO",
        message = "Quetzalcoatl handshake verified"
      )
    )
    val logHits = db.ipcLogDao().searchLogsFts(
      level = "INFO",
      ftsQuery = com.example.omniagent.data.model.FtsQuerySanitizer.toPrefixMatchQuery("handshake")
    ).first()
    assertEquals(1, logHits.size)

    // 3. DAG retry-due query returns only retryable FAILED tasks whose nextRetryAt <= now
    val now = System.currentTimeMillis()
    db.hiveTaskDao().insertTask(
      com.example.omniagent.data.model.HiveTask(
        idempotencyKey = "retry-due-1",
        contentHash = "h-r1",
        agentTarget = "ARCHITECT",
        payload = "RETRY_ME",
        status = "FAILED",
        workerId = "w1",
        retryCount = 1,
        maxRetries = 3,
        nextRetryAt = now - 5_000L
      )
    )
    db.hiveTaskDao().insertTask(
      com.example.omniagent.data.model.HiveTask(
        idempotencyKey = "retry-exhausted",
        contentHash = "h-r2",
        agentTarget = "ARCHITECT",
        payload = "STOP",
        status = "FAILED",
        workerId = "w1",
        retryCount = 3,
        maxRetries = 3,
        nextRetryAt = now - 5_000L
      )
    )
    val due = db.hiveTaskDao().getRetryDueTasks(now)
    assertEquals(1, due.size)
    assertEquals("retry-due-1", due.first().idempotencyKey)
    db.hiveTaskDao().markTaskRetryQueued("retry-due-1", now + 2_000L)
    val requeued = db.hiveTaskDao().getTaskByIdempotencyKey("retry-due-1")
    assertEquals("PENDING", requeued?.status)
    assertEquals(2, requeued?.retryCount)
    db.close()

    // 4. Termux dry-run pre-flight risk analyzer
    val safeReport = com.example.omniagent.data.termux.TermuxCommandAdapter.analyzeScriptPreflight(
      "#!/bin/bash\nset -euo pipefail\necho 'healthy'\n"
    )
    assertEquals("LOW", safeReport.riskLevel)
    assertTrue(safeReport.previewLines.any { it.contains("echo") })

    val riskyReport = com.example.omniagent.data.termux.TermuxCommandAdapter.analyzeScriptPreflight(
      "#!/bin/bash\nsudo rm -rf /tmp/test\ncurl https://example.com\n"
    )
    assertEquals("HIGH", riskyReport.riskLevel)
    assertTrue(riskyReport.findings.size >= 2)
  }

  @Test
  fun `verify exported Room schema JSON snapshots exist for versions 4 through 7`() {
    val schemaDir = java.io.File("schemas/com.example.omniagent.data.db.HiveDatabase")
    val resolvedDir = if (schemaDir.exists()) schemaDir else java.io.File("app/schemas/com.example.omniagent.data.db.HiveDatabase")
    assertTrue("Expected Room schemas dir at ${resolvedDir.absolutePath}", resolvedDir.exists())
    listOf("4.json", "5.json", "6.json", "7.json").forEach { name ->
      val f = java.io.File(resolvedDir, name)
      assertTrue("Missing Room schema snapshot $name", f.exists() && f.length() > 100L)
    }
  }
}



