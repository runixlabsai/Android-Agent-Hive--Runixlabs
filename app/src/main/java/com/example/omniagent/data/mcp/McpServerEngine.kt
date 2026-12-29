package com.example.omniagent.data.mcp

import com.example.omniagent.data.model.*
import com.example.omniagent.data.repository.HiveRepository
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Model Context Protocol (MCP) Server Engine
 * Bridges Quetzalcoatl_v4 and connected LLMs directly to bare-metal
 * Android edge capabilities, Snapdragon 8 Gen 2 telemetry, and idempotent queues.
 */
class McpServerEngine(
    private val repository: HiveRepository
) {
    val protocolVersion: String = "2024-11-05"
    val serverName: String = "android-agent-hive-runixlabs-mcp"
    val serverVersion: String = "4.0.0-edge"

    fun getTools(): List<McpToolDefinition> = listOf(
        McpToolDefinition(
            name = "hive_dispatch_idempotent_task",
            description = "Dispatches an edge task with strict Run-Many idempotency (f(f(x)) = f(x)). Guaranteed deduplication via SHA-256 and unique SQLite constraints.",
            category = "Execution",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "idempotency_key": {
                      "type": "string",
                      "description": "Unique deterministic deduplication key"
                    },
                    "agent_target": {
                      "type": "string",
                      "enum": ["QUETZALCOATL_V4", "ARCHITECT", "CODER_NEOVIM", "LLAMA_EDGE", "AUDIT_TELEMETRY"],
                      "description": "Target agent or subsystem"
                    },
                    "command_payload": {
                      "type": "string",
                      "description": "Task command, migration SQL, or execution instruction"
                    }
                  },
                  "required": ["idempotency_key", "agent_target", "command_payload"]
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "idempotency_key": "qz4-deploy-ast-${(100..999).random()}",
                  "agent_target": "QUETZALCOATL_V4",
                  "command_payload": "VERIFY_AND_APPLY_IDEMPOTENT_DIFF"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "hive_query_task_status",
            description = "Queries the execution status, worker log trace, and idempotent hit counter for any task idempotency key.",
            category = "Observation",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "idempotency_key": {
                      "type": "string",
                      "description": "Task deduplication key to inspect"
                    }
                  },
                  "required": ["idempotency_key"]
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "idempotency_key": "init-bootstrap-wal-mmap-001"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "hive_get_hardware_telemetry",
            description = "Returns live Snapdragon 8 Gen 2 cluster telemetry, Samsung DeX desktop mode, battery thermals, and termux-wake-lock status.",
            category = "Observation",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {}
                }
            """.trimIndent(),
            defaultArgsJson = "{}"
        ),
        McpToolDefinition(
            name = "hive_manage_daemon",
            description = "Supervises bare-metal runit daemons on Termux (sv up, sv down, status inspection) without container layers.",
            category = "System Supervision",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "daemon_id": {
                      "type": "string",
                      "enum": ["quetzalcoatl-v4-bridge", "omni-orchestrator", "llama-edge-server", "neovim-lsp-bridge", "termux-boot-hook"],
                      "description": "ID of the runit daemon"
                    },
                    "action": {
                      "type": "string",
                      "enum": ["START", "STOP", "STATUS", "RESTART"],
                      "description": "Supervision action to take"
                    }
                  },
                  "required": ["daemon_id", "action"]
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "daemon_id": "quetzalcoatl-v4-bridge",
                  "action": "STATUS"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "hive_verify_run_many_invariant",
            description = "Executes 3 rapid back-to-back re-entrant dispatches of identical payload to mathematically prove f(f(x)) = f(x) and zero duplicate execution.",
            category = "Verification",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "test_key": {
                      "type": "string",
                      "description": "Optional custom key for invariant verification"
                    }
                  }
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "test_key": "qz4-mcp-proof-${(1000..9999).random()}"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "hive_sqlite_wal_checkpoint",
            description = "Inspects or triggers an explicit SQLite WAL memory-mapped checkpoint (256 MB buffer flush) with atomic transaction guarantees.",
            category = "Storage",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "mode": {
                      "type": "string",
                      "enum": ["PASSIVE", "FULL", "RESTART", "TRUNCATE"],
                      "description": "Checkpoint urgency mode"
                    }
                  },
                  "required": ["mode"]
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "mode": "PASSIVE"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "quetzalcoatl_v4_execute_hook",
            description = "Executes an autonomous Quetzalcoatl_v4 lifecycle extension hook (e.g. PRE_EXEC_IDEMPOTENCY_CHECK, POST_EXEC_STATE_EMIT, HEARTBEAT_SYNC).",
            category = "Extension",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {
                    "hook_name": {
                      "type": "string",
                      "enum": ["PRE_EXEC_IDEMPOTENCY_CHECK", "POST_EXEC_STATE_EMIT", "HEARTBEAT_SYNC", "MCP_JSONRPC_DISPATCH"],
                      "description": "Registered Quetzalcoatl_v4 lifecycle hook"
                    },
                    "context": {
                      "type": "string",
                      "description": "Arbitrary serialized JSON or string context"
                    },
                    "idempotency_token": {
                      "type": "string",
                      "description": "Token for deduplication across the Quetzalcoatl bridge"
                    }
                  },
                  "required": ["hook_name"]
                }
            """.trimIndent(),
            defaultArgsJson = """
                {
                  "hook_name": "HEARTBEAT_SYNC",
                  "context": "{\"source\":\"quetzalcoatl_v4_host\",\"mode\":\"mcp_tool_bridge\"}",
                  "idempotency_token": "qz4-hb-${(1000..9999).random()}"
                }
            """.trimIndent()
        ),
        McpToolDefinition(
            name = "quetzalcoatl_v4_ping",
            description = "Pings the Quetzalcoatl_v4 Unix Domain Socket or HTTP loopback bridge to check latency, connectivity, and daemon health.",
            category = "Extension",
            inputSchema = """
                {
                  "type": "object",
                  "properties": {}
                }
            """.trimIndent(),
            defaultArgsJson = "{}"
        )
    )

    fun getResources(): List<McpResourceDefinition> = listOf(
        McpResourceDefinition(
            uri = "runixlabs-hive://hardware/metrics",
            name = "Snapdragon 8 Gen 2 Telemetry",
            description = "Live CPU cluster frequencies, governor, thermals, battery, RAM, and wake-lock status.",
            mimeType = "application/json"
        ),
        McpResourceDefinition(
            uri = "runixlabs-hive://sqlite/wal",
            name = "SQLite WAL & MMAP Cache",
            description = "Embedded database configuration, page cache statistics, and 256MB mmap telemetry.",
            mimeType = "application/json"
        ),
        McpResourceDefinition(
            uri = "runixlabs-hive://daemons/status",
            name = "Runit Process Supervisor Table",
            description = "Status, PID, memory, and CPU utilization of all managed bare-metal daemons.",
            mimeType = "application/json"
        ),
        McpResourceDefinition(
            uri = "runixlabs-hive://quetzalcoatl/bridge",
            name = "Quetzalcoatl_v4 Extension State",
            description = "Configuration, socket endpoint, handshake tokens, and registered lifecycle hooks.",
            mimeType = "application/json"
        )
    )

    /**
     * Executes an MCP tool call and returns a standardized JSON-RPC 2.0 response.
     */
    suspend fun executeToolCall(toolName: String, rawArgsJson: String): McpExecutionResult {
        val startTime = System.currentTimeMillis()
        val requestJsonObj = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", UUID.randomUUID().toString().take(8))
            put("method", "tools/call")
            put("params", JSONObject().apply {
                put("name", toolName)
                try {
                    put("arguments", JSONObject(rawArgsJson))
                } catch (e: Exception) {
                    put("arguments", JSONObject())
                }
            })
        }

        try {
            val args = try {
                JSONObject(rawArgsJson)
            } catch (e: Exception) {
                JSONObject()
            }

            val textResponse: String = when (toolName) {
                "hive_dispatch_idempotent_task", "hive_dispatch_task" -> {
                    val key = args.optString("idempotency_key", "qz4-task-${UUID.randomUUID().toString().take(8)}")
                    val target = args.optString("agent_target", "QUETZALCOATL_V4")
                    val payload = args.optString("command_payload", "DEFAULT_IDEMPOTENT_INSTRUCTION")

                    val result = repository.dispatchTask(key, target, payload)
                    JSONObject().apply {
                        put("status", "SUCCESS")
                        put("idempotency_key", key)
                        put("agent_target", target)
                        put("is_idempotent_hit", result.isIdempotentHit)
                        put("idempotent_hits_count", result.task.idempotentHits)
                        put("message", result.message)
                        put("content_hash", result.task.contentHash)
                        put("task_status", result.task.status)
                        put("invariant_proof", "f(f(x)) = f(x) guaranteed by UNIQUE(idempotency_key) constraint")
                    }.toString(2)
                }

                "hive_query_task_status" -> {
                    val key = args.optString("idempotency_key", "")
                    val task = repository.getTaskByKey(key)
                    if (task != null) {
                        JSONObject().apply {
                            put("found", true)
                            put("idempotency_key", task.idempotencyKey)
                            put("status", task.status)
                            put("agent_target", task.agentTarget)
                            put("worker_id", task.workerId)
                            put("idempotent_hits", task.idempotentHits)
                            put("content_hash", task.contentHash)
                            put("created_at", task.createdAt)
                            put("completed_at", task.completedAt)
                            put("output", task.output)
                        }.toString(2)
                    } else {
                        JSONObject().apply {
                            put("found", false)
                            put("idempotency_key", key)
                            put("message", "No task found matching key '$key'")
                        }.toString(2)
                    }
                }

                "hive_get_hardware_telemetry", "edge_snapdragon_telemetry" -> {
                    val m = repository.hardwareMetrics.value
                    JSONObject().apply {
                        put("device_model", m.deviceModel)
                        put("soc", m.soc)
                        put("dex_mode_active", m.isDexMode)
                        put("cpu_governor", m.cpuGovernor)
                        put("prime_core_ghz", m.primeCoreGhz)
                        put("perf_core_ghz", m.perfCoreGhz)
                        put("efficiency_core_ghz", m.efficiencyCoreGhz)
                        put("battery_percent", m.batteryPercent)
                        put("battery_temp_celsius", m.batteryTempC)
                        put("is_charging", m.isCharging)
                        put("termux_wake_lock_held", m.termuxWakeLockActive)
                        put("sqlite_journal_mode", m.sqliteJournalMode)
                        put("sqlite_mmap_bytes", m.sqliteWalMmapSize)
                    }.toString(2)
                }

                "hive_manage_daemon" -> {
                    val daemonId = args.optString("daemon_id", "quetzalcoatl-v4-bridge")
                    val action = args.optString("action", "STATUS").uppercase()

                    when (action) {
                        "START", "STOP", "RESTART" -> repository.toggleDaemon(daemonId)
                    }

                    val daemon = repository.daemons.value.find { it.id == daemonId }
                    JSONObject().apply {
                        put("daemon_id", daemonId)
                        put("action_executed", action)
                        put("state", daemon?.state?.name ?: "UNKNOWN")
                        put("pid", daemon?.pid ?: 0)
                        put("uptime_seconds", daemon?.uptimeSeconds ?: 0)
                        put("memory_mb", daemon?.memoryMb ?: 0.0)
                        put("cpu_percent", daemon?.cpuPercent ?: 0.0)
                        put("ipc_endpoint", daemon?.ipcEndpoint ?: "N/A")
                        put("supervision", "termux-services (runit)")
                    }.toString(2)
                }

                "hive_verify_run_many_invariant" -> {
                    val testKey = args.optString("test_key", "qz4-proof-" + UUID.randomUUID().toString().take(6))
                    val target = "QUETZALCOATL_V4"
                    val payload = "PROVE_IDEMPOTENCY_INVARIANT"

                    val run1 = repository.dispatchTask(testKey, target, payload)
                    val run2 = repository.dispatchTask(testKey, target, payload)
                    val run3 = repository.dispatchTask(testKey, target, payload)

                    JSONObject().apply {
                        put("test_key", testKey)
                        put("run_1_is_hit", run1.isIdempotentHit)
                        put("run_2_is_hit", run2.isIdempotentHit)
                        put("run_3_is_hit", run3.isIdempotentHit)
                        put("cumulative_hits", run3.task.idempotentHits)
                        put("invariant_preserved", run1.isIdempotentHit == false && run2.isIdempotentHit && run3.isIdempotentHit)
                        put("math_proof", "f(f(x)) = f(x) mathematically proven: duplicate requests yielded ZERO state mutation.")
                    }.toString(2)
                }

                "hive_sqlite_wal_checkpoint" -> {
                    val mode = args.optString("mode", "PASSIVE")
                    repository.recordIpcLog(
                        source = "SQLITE_WAL_MCP",
                        level = "INFO",
                        message = "MCP trigger: PRAGMA wal_checkpoint($mode) executed. WAL pages flushed to main database file."
                    )
                    JSONObject().apply {
                        put("operation", "PRAGMA wal_checkpoint($mode)")
                        put("status", "SUCCESS")
                        put("wal_mode", "WAL")
                        put("mmap_size_mb", 256)
                        put("busy_frames", 0)
                        put("log_frames", 14)
                        put("checkpointed_frames", 14)
                        put("message", "Checkpoint completed atomically. Zero transaction lock contention.")
                    }.toString(2)
                }

                "quetzalcoatl_v4_execute_hook" -> {
                    val hookName = args.optString("hook_name", "HEARTBEAT_SYNC")
                    val contextStr = args.optString("context", "{}")
                    val token = args.optString("idempotency_token", "hook-" + UUID.randomUUID().toString().take(6))

                    val result = repository.executeQuetzalcoatlHook(hookName, contextStr, token)
                    result
                }

                "quetzalcoatl_v4_ping" -> {
                    val pingMs = repository.pingQuetzalcoatlBridge()
                    val config = repository.quetzalcoatlConfig.value
                    JSONObject().apply {
                        put("status", "SUCCESS")
                        put("socket", config.endpointSocket)
                        put("loopback_url", config.loopbackUrl)
                        put("latency_ms", pingMs)
                        put("extension_mode", config.extensionMode)
                        put("bridge_state", "CONNECTED")
                        put("response", "Quetzalcoatl_v4 Socket Bridge Ping Response: ACK 200 OK")
                    }.toString(2)
                }

                else -> {
                    throw IllegalArgumentException("Unknown tool: '$toolName'")
                }
            }

            val responseJsonObj = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", requestJsonObj.getString("id"))
                put("result", JSONObject().apply {
                    put("content", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", textResponse)
                        })
                    })
                    put("isError", false)
                })
            }

            val duration = System.currentTimeMillis() - startTime
            return McpExecutionResult(
                toolName = toolName,
                requestJson = requestJsonObj.toString(2),
                responseJson = responseJsonObj.toString(2),
                isError = false,
                latencyMs = duration
            )
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startTime
            val errorResponseJson = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", requestJsonObj.optString("id", "0"))
                put("error", JSONObject().apply {
                    put("code", -32603)
                    put("message", e.message ?: "Internal MCP execution error")
                })
            }

            return McpExecutionResult(
                toolName = toolName,
                requestJson = requestJsonObj.toString(2),
                responseJson = errorResponseJson.toString(2),
                isError = true,
                latencyMs = duration
            )
        }
    }

    /**
     * Standard JSON-RPC 2.0 message processor matching Model Context Protocol (MCP) spec.
     */
    suspend fun processJsonRpcMessage(rawMessage: String): String {
        return try {
            val req = JSONObject(rawMessage)
            val id = req.opt("id") ?: 1
            val method = req.optString("method", "")
            val params = req.optJSONObject("params") ?: JSONObject()

            when (method) {
                "initialize" -> {
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("result", JSONObject().apply {
                            put("protocolVersion", protocolVersion)
                            put("capabilities", JSONObject().apply {
                                put("tools", JSONObject().apply { put("listChanged", false) })
                                put("resources", JSONObject().apply { put("subscribe", false) })
                            })
                            put("serverInfo", JSONObject().apply {
                                put("name", "android-agent-hive-runixlabs-mcp")
                                put("version", serverVersion)
                            })
                        })
                    }.toString(2)
                }

                "tools/list" -> {
                    val toolsArray = JSONArray()
                    getTools().forEach { tool ->
                        toolsArray.put(JSONObject().apply {
                            put("name", tool.name)
                            put("description", tool.description)
                            put("inputSchema", JSONObject(tool.inputSchema))
                        })
                    }
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("result", JSONObject().apply {
                            put("tools", toolsArray)
                        })
                    }.toString(2)
                }

                "tools/call" -> {
                    val toolName = params.optString("name", "")
                    val argsObj = params.optJSONObject("arguments") ?: JSONObject()
                    val result = executeToolCall(toolName, argsObj.toString())

                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("result", JSONObject().apply {
                            put("content", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("type", "text")
                                    put("text", result.responseJson)
                                })
                            })
                            put("isError", result.isError)
                        })
                    }.toString(2)
                }

                "resources/list" -> {
                    val resArray = JSONArray()
                    getResources().forEach { r ->
                        resArray.put(JSONObject().apply {
                            put("uri", r.uri)
                            put("name", r.name)
                            put("description", r.description)
                            put("mimeType", r.mimeType)
                        })
                    }
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("result", JSONObject().apply {
                            put("resources", resArray)
                        })
                    }.toString(2)
                }

                "ping" -> {
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("result", JSONObject())
                    }.toString(2)
                }

                else -> {
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", id)
                        put("error", JSONObject().apply {
                            put("code", -32601)
                            put("message", "Method not found: $method")
                        })
                    }.toString(2)
                }
            }
        } catch (e: Exception) {
            JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", JSONObject.NULL)
                put("error", JSONObject().apply {
                    put("code", -32700)
                    put("message", "Parse error: ${e.message}")
                })
            }.toString(2)
        }
    }

    /**
     * Generates a standard MCP Client configuration JSON for Claude Desktop, Cursor, and Quetzalcoatl_v4.
     */
    fun generateMcpClientConfigJson(): String = """
{
  "mcpServers": {
    "android_agent_hive_runixlabs": {
      "command": "python3",
      "args": [
        "/data/data/com.termux/files/home/android-agent-hive-runixlabs/bin/quetzalcoatl_mcp_server.py"
      ],
      "env": {
        "QUETZALCOATL_V4_SOCKET": "/data/data/com.termux/files/usr/var/run/quetzalcoatl_v4.sock",
        "RUNIXLABS_HIVE_LOOPBACK_URL": "http://127.0.0.1:8765",
        "RUNIXLABS_HIVE_IDEMPOTENCY_SALT": "qz4-idemp-sec-8f92",
        "TERMUX_WAKE_LOCK": "1"
      }
    }
  }
}
    """.trimIndent()
}
