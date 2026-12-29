# Android-Agent-Hive--Runixlabs

> Autonomous ARM64 Android edge orchestrator, bare-metal daemon supervisor, MCP JSON-RPC 2.0 hub, DAG-aware idempotent task hive, and Gemini self-healing control plane built natively in Kotlin & Jetpack Compose for Termux and Samsung DeX.

---

## GitHub "About" (One-Line Summary)

`Autonomous ARM64 Android agent hive with DAG idempotent SQLite WAL queueing, MCP JSON-RPC 2.0 / SSE / mDNS hub, native AF_UNIX IPC, Keystore AES-256-GCM backups, Gemini SSE governance, thermal affinity control, and Samsung DeX multi-pane telemetry.`

---

## GitHub Repository Long Explanation

**Android-Agent-Hive--Runixlabs** turns high-compute ARM64 Android hardware—targeted at **Samsung Galaxy Tab S9 / Snapdragon 8 Gen 2 / Samsung DeX**—into a resilient, self-healing edge control plane for bare-metal **Termux** daemons (`runit`), local inference engines (`llama.cpp` GGUF / NEON + `dotprod`), and **Model Context Protocol (MCP v2024-11-05)** tool networks.

Instead of wrapping fragile shell scripts inside heavy containers or opaque cloud relays, the application enforces strict systems-engineering invariants natively in Kotlin, Jetpack Compose, and Room/SQLite:

1. **Deterministic Idempotency & DAG Task Orchestration (`hive_tasks`)** — Every task is protected by a `UNIQUE(idempotency_key)` constraint and SHA-256 content hash (`f(f(x)) = f(x)`). Tasks now support priorities (`P0 NORMAL`, `P1 HIGH`, `P2 CRITICAL`), `dependsOnKey` dependency gating (`WAITING_DEPENDENCY` until upstream completes), bounded retry budgets (`maxRetries`), and exponential backoff scheduling (`computeRetryBackoffMs`).
2. **Zero-Copy Local IPC & Rotating Persisted Console (`ipc_logs`)** — A Mutex-guarded `android.net.LocalSocket` channel (`NativeUdsChannel`) reuses persistent newline-framed `AF_UNIX` connections across both filesystem (`$PREFIX/var/run/quetzalcoatl_v4.sock`) and abstract (`@android_agent_hive_runixlabs_qz4`) namespaces with auto-reconnect and loopback HTTP fallback. Live IPC logs persist to a rotating 500-row Room table with instant search, level filter chips (`ALL` / `INFO` / `SUCCESS` / `WARN` / `ERROR`), clear controls, and SAF `.log` / `.json` export.
3. **Production MCP Hub (Server + Client + SSE + mDNS + Cert Pinning)** — Exposes an in-process MCP server (`android-agent-hive-runixlabs-mcp`) and a multi-endpoint client orchestrator (`Android-Agent-Hive--Runixlabs-Client`) supporting **Strict Live Mode** (fails fast with `LIVE_ERROR` instead of deterministic `BRIDGE_STANDBY` fallback), explicit `transportSource` badges (`LIVE_AF_UNIX`, `LIVE_HTTP`, `IN_PROCESS`, `BRIDGE_STANDBY`, `LIVE_ERROR`), live OkHttp `text/event-stream` SSE connections with jittered exponential backoff (`500ms → 15s` cap), Room-persisted custom endpoint CRUD with **Keystore AES-256-GCM** encrypted bearer tokens, optional **SHA-256 TLS certificate pinning** for non-loopback `https://` nodes, and zero-permission **NSD/mDNS LAN discovery** (`_runixlabs-mcp._tcp.`).
4. **Embedded SQLite WAL + Live `PRAGMA` Diagnostics (`v1 → v7`)** — Room schema exports full migration specs (`exportSchema = true`) with explicit lossless `MIGRATION_1_2` through `MIGRATION_6_7` paths, secondary query indexes, **FTS4 full-text search** virtual tables (`hive_memories_fts`, `ipc_logs_fts`) with sync triggers, and `.fallbackToDestructiveMigration(false)`. The IPC Console and Auto-Troubleshoot engine read **live SQLite `PRAGMA` telemetry** (`journal_mode`, `synchronous`, `mmap_size`, `cache_size`, `page_count`, `freelist_count`) alongside real `.db` / `-wal` / `-shm` file sizes and real `PASSIVE` / `TRUNCATE` checkpoints.
5. **Gemini Intelligence Governor, SSE Streaming & Vector Memory** — Synthesizes `set -euo pipefail` idempotent POSIX Bash scripts from natural-language ops prompts via the global `Ctrl+K` Command Palette with live **SSE streaming preview** (`streamGenerateContent?alt=sse`), unified state-transition diffs, offline Heuristic Core fallback, and Markdown export (`ACTION_SEND`) for recipes, incidents, and operational memories. `MemoryVectorIndex` performs local deterministic 256-dimension hashed TF-IDF cosine reranking.
6. **Defense-in-Depth Security & Atomic Disaster Recovery** — Pure POSIX USTAR `.tar.gz` bundles with `.sha256` sidecars can be sealed inside Android Keystore **AES-256-GCM** (`AAHRENC1`) `.tar.gz.enc` envelopes and exported/restored over zero-permission SAF. An opt-in `BiometricPrompt` gate protects sensitive actions (`Termux:RUN_COMMAND` dispatch with mandatory SHA-256 script hash confirmation, DR restore, and unencrypted exports). Android Auto Backup excludes Keystore-bound `backups/` and live SQLite WAL files. Release builds enable R8 minification/shrinking with keep rules, and OkHttp traffic is pooled via `SharedHttpClientProvider` with debug-only redacted logging.
7. **Hardware Governance, Watchdog Retention, Crash Capture & Android Surfaces** — Monitors real `PowerManager` thermal status/headroom, battery temp/charging, RAM availability, Doze exemptions, Battery Saver, and network transport; dynamically shifts affinity guidance from Cortex-X3 Prime (`Core 7`) to Cortex-A510 efficiency cores at `>= 42°C`. Configurable WorkManager Watchdog (`15m` / `30m` / `60m`) runs with `setRequiresStorageNotLow(true)`, compacts WAL, prunes stale `PENDING` (>2h), `COMPLETED` (>14d), and resolved incidents (>30d), trims `ipc_logs` to 500 rows, and runs `PRAGMA optimize;`. Includes an opt-in `LocalCrashHandler` (`filesDir/last_crash.json` safely ingested into Room on next launch), `HiveQuickSettingsTileService`, `HiveStatusWidgetProvider`, static launcher shortcuts, opt-in `POST_NOTIFICATIONS` thermal/recovery alerts, and persistent Samsung DeX workspace state (selected tab, multi-pane toggle, draggable pane width).

---

## Architecture

```
┌────────────────────────────────────────────────────────────────────────────┐
│                   Android-Agent-Hive--Runixlabs (UI Layer)                 │
│  Jetpack Compose + Material 3  |  Edge-to-Edge  |  Predictive Back         │
│  ┌────────────┐ ┌───────────┐ ┌────────────┐ ┌────────────┐ ┌───────────┐ │
│  │ Hive       │ │ Queue     │ │ Deploy     │ │ IPC        │ │ AI / MCP  │ │
│  │ Dashboard  │ │ (DAG/Id.) │ │ Blueprints │ │ Console    │ │ Hub       │ │
│  └────────────┘ └───────────┘ └────────────┘ └────────────┘ └───────────┘ │
│  + Ctrl+K Gemini SSE REPL  + Resizable DeX Telemetry Pane  + QS/Widget    │
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ collectAsStateWithLifecycle()
┌───────────────────────────────────▼────────────────────────────────────────┐
│              HiveViewModel (MVVM) + WorkspacePreferences                   │
└──┬──────────────┬─────────────────┬──────────────────┬─────────────────────┘
   │              │                 │                  │
┌──▼───────────┐ ┌▼──────────────┐ ┌▼────────────────┐ ┌▼───────────────────┐
│ HiveRepo     │ │ Hardware      │ │ GeminiGovernor  │ │ McpServer / Client │
│ (Supervisor  │ │ Governor      │ │ (OkHttp SSE +   │ │ (JSON-RPC 2.0,     │
│ Job, DAG,    │ │ (Thermal, RAM,│ │ REST + Offline  │ │ AF_UNIX, SSE, LAN  │
│ Live PRAGMAs)│ │ Biometric, QS)│ │ Heuristic Core) │ │ NSD, Cert Pinning) │
└──┬───────────┘ └───────────────┘ └─────────────────┘ └────────────────────┘
   │
┌──▼─────────────────────────────────────────────────────────────────────────┐
│    Room / SQLite WAL v6 (android_agent_hive_runixlabs.db, 256MB MMAP)      │
│  hive_tasks  |  hive_memories  |  troubleshoot_incidents  |  ipc_logs      │
│  instruction_recipes  |  mcp_endpoints  |  telemetry_samples               │
│  + WorkManager AutonomousWatchdogWorker (15/30/60m, WAL + Retention)       │
│  + DisasterRecoveryManager (.tar.gz / AES-256-GCM .tar.gz.enc + SHA-256)   │
│  + LocalCrashHandler (filesDir/last_crash.json -> next-launch ingestion)   │
└────────────────────────────────────────────────────────────────────────────┘
```

---

## Complete Feature & Subsystem Inventory

### 1. DAG & Idempotent Task Queue (`hive_tasks`)
- Deterministic deduplication via `UNIQUE(idempotency_key)` and SHA-256 payload digest.
- Built-in **3X Replay Proof** verifies `f(f(f(x))) = f(x)` directly from the dashboard.
- Task priorities (`P0` Normal, `P1 HIGH`, `P2 CRITICAL`) with card badges.
- Optional `dependsOnKey` DAG gating holds dependent tasks in `WAITING_DEPENDENCY` until the parent finishes (`COMPLETED`), then automatically unlocks them.
- Configurable `maxRetries` (0–10) and `nextRetryAt` with monotonic exponential backoff (`computeRetryBackoffMs`, capped at 60s).
- Filterable status chips (`All`, `Active`, `Done`, `Hits`) with horizontal scroll on compact screens.

### 2. Model Context Protocol Hub (v2024-11-05) & LAN Discovery
- **MCP Server Engine (`android-agent-hive-runixlabs-mcp`)**: Exposes tools (`hive_dispatch_idempotent_task`, `hive_query_task_status`, `hive_get_hardware_telemetry`, `hive_manage_daemon`, `hive_verify_run_many_invariant`, `hive_sqlite_wal_checkpoint`, `quetzalcoatl_v4_execute_hook`, `quetzalcoatl_v4_ping`) and `runixlabs-hive://` resources.
- **MCP Client Orchestrator (`Android-Agent-Hive--Runixlabs-Client`)**:
  - **Strict Live Mode** toggle fails fast (`isError = true`, `transportSource = "LIVE_ERROR"`) when live bridges are unreachable instead of falling back to `BRIDGE_STANDBY`.
  - **Explicit Transport Badges**: Every invocation records `LIVE_AF_UNIX`, `LIVE_HTTP`, `IN_PROCESS`, `BRIDGE_STANDBY`, or `LIVE_ERROR`.
  - **Live SSE Streaming**: OkHttp `text/event-stream` client parsing `event:` / `data:` frames with jittered exponential backoff (`500ms → 1s → 2s → 4s → 8s → 15s` cap).
  - **Custom Endpoint CRUD + TLS Pinning**: Room-persisted endpoints (`mcp_endpoints`) with Keystore AES-256-GCM encrypted auth headers and optional **SHA-256 certificate pinning** (`CertificatePinner`) applied to non-loopback `https://` targets.
  - **Zero-Permission LAN Discovery**: `LanPeerDiscoveryManager` uses Android `NsdManager` to browse `_runixlabs-mcp._tcp.` peers on the local network for one-tap registration.
  - Supports HTTP JSON-RPC over loopback (`127.0.0.1`/`localhost`), `https://`, and RFC1918 LAN prefixes (`192.168.`, `10.`, `172.`).
  - One-tap export of MCP client JSON configuration for Claude Desktop, Cursor, or `Quetzalcoatl_v4` hosts.

### 3. Live IPC Console, SQLite `PRAGMA` Matrix & SAF Exports (`ipc_logs`)
- Displays **live SQLite `PRAGMA` readbacks** (`journal_mode`, `synchronous`, `mmap_size`, `cache_size`, `page_count`, `freelist_count`) and real `.db` / `-wal` / `-shm` byte sizes with manual refresh and real `PASSIVE` / `TRUNCATE` checkpoints.
- Persists rotating **500-row IPC logs** in Room (`ipc_logs`, indexed on `timestamp` and `level`).
- Includes live search, severity filter chips (`ALL`, `INFO`, `SUCCESS`, `WARN`, `ERROR`), clear button, and SAF `.log` / `.json` export.
- Dedicated `MemoryVectorIndex` (256-dim hashed TF-IDF cosine reranking) powers semantic search over `hive_memories`.

### 4. Gemini Intelligence Governor & Streaming `Ctrl+K` Command Palette
- Connects via pooled OkHttp (`SharedHttpClientProvider`) to `streamGenerateContent?alt=sse` for real-time **streaming response previews** inside the Command Palette, falling back gracefully to REST and then the deterministic offline Heuristic Core.
- Generates `set -euo pipefail` idempotent Bash remediation scripts, unified state-transition diffs, and single-stroke **Execute & Verify** workflows.
- Persists synthesized recipes (`instruction_recipes`) and operational learnings (`hive_memories`).
- Includes **Markdown Share** (`ACTION_SEND`, `text/markdown`) for individual memories, recipes, and diagnostic incidents.

### 5. Hardware Governor, Thermal Alerts & DeX Multi-Pane Workspace
- Tracks real `PowerManager` thermal status (API 29+) and thermal headroom (API 30+), battery temperature/charging, `isPowerSaveMode`, Doze optimization exemptions, live RAM (`ActivityManager.MemoryInfo`), and active network transport (`WIFI` / `ETHERNET` / `CELLULAR`).
- Shifts recommended affinity from **Core 7 (Cortex-X3 Prime @ 3.36 GHz)** to **Efficiency Cores (Cortex-A510 @ 2.02 GHz)** at `MODERATE+` thermal status or `>= 42°C`.
- Pure Jetpack Compose `Canvas` telemetry chart (with 42°C threshold line) backed by 24-hour pruned `telemetry_samples` Room persistence and SAF CSV/JSON export.
- Three Wake-Lock dosing policies (`AUTOMATIC`, `PERFORMANCE_LOCK`, `IDLE_PARTIAL`) with a 15-minute safety cap.
- Adaptive layout: `NavigationBar` (phones), `NavigationRail` (tablets), and 3-pane **Samsung DeX** workspace with a **draggable & persisted telemetry pane width** (`260dp–520dp`), persisted active tab, and hardware shortcuts (`Ctrl+K`, `Ctrl+1..5`, `Ctrl+R`, `Ctrl+Shift+S`).
- Opt-in `POST_NOTIFICATIONS` alert channel (`ThermalAlertNotifier`) for thermal throttle and autonomous recovery events.

### 6. Autonomous Diagnostics, Watchdog Retention & Crash Capture
- **6-Point Auto-Troubleshoot Engine**: Performs live `AF_UNIX` probes (`LIVE_BOUND` / `STANDBY` / `RECOVERED`), live SQLite `PRAGMA` divergence checks, daemon supervision checks, thermal/Wake-Lock/memory validation, and incident recording.
- **Configurable WorkManager Watchdog** (`15m` / `30m` / `60m`, `setRequiresStorageNotLow(true)`): Executes `PRAGMA wal_checkpoint(TRUNCATE)`, `PRAGMA optimize;`, trims `ipc_logs` to 500 rows, and prunes stale `PENDING` (>2h), `COMPLETED` (>14d), and `RESOLVED` incidents (>30d).
- **Opt-In Local Crash Capture (`LocalCrashHandler`)**: Captures uncaught exception metadata and stack trace synchronously to `filesDir/last_crash.json` (never touching SQLite on a crashing thread), then safely ingests and deletes it on next launch as a `CRITICAL` `APP_CRASH_CAPTURE` incident. Toggleable directly in Auto-Troubleshoot settings.

### 7. Security, Backup, Termux Bridge & Android System Surfaces
- **Keystore AES-256-GCM Encrypted Disaster Recovery**: Pure POSIX USTAR `.tar.gz` snapshots (optionally sealed into `AAHRENC1` `.tar.gz.enc` envelopes with 12-byte random IV & 128-bit GCM tag) plus `.sha256` sidecars via zero-permission SAF.
- **Backup Exclusions & R8**: Excludes Keystore-bound `backups/` and live SQLite WAL files from Auto Backup (`backup_rules.xml`, `data_extraction_rules.xml`); enables release R8 minification/shrinking with keep rules.
- **Opt-In `BiometricGate`**: Zero-dependency platform `BiometricPrompt` guarding Termux dispatch, DR restore, and unencrypted exports.
- **Opt-In `Termux:RUN_COMMAND` Adapter**: Targeted `<queries>` lookup for `com.termux`, deterministic SHA-256 verification dialog, and clipboard/share fallback when Termux is not installed.
- **Quick Settings Tile (`HiveQuickSettingsTileService`, API 24+)**: One-tap Wake-Lock dosing toggle + WAL checkpoint trigger.
- **Home Screen Widget (`HiveStatusWidgetProvider`)**: Dark-themed status widget with one-tap WAL sweep.
- **Static Launcher Shortcuts (`shortcuts.xml`)**: Direct jumps into core hive views.

### 8. Testing & CI/CD
- **Robolectric Local JVM Suite (`ExampleRobolectricTest.kt`)**: Covers `f(f(x)) = f(x)` idempotency, MCP JSON-RPC 2.0 + Client pipelines, Persistent Memories DAO, Auto-Troubleshoot live diagnostics, Gemini Governor & Command Palette, Thermal Governor, Disaster Recovery `.tar.gz` + SHA-256, `KeystoreCipherManager` AES-256-GCM tamper rejection, `MemoryVectorIndex`, `TermuxCommandAdapter`, full **Room `v1 → v6` migration chain**, custom MCP CRUD with encrypted tokens, 24h telemetry pruning & CSV/JSON formatting, `SharedHttpClientProvider`, `WatchdogScheduler`, persistent `AF_UNIX` framing, `IpcLogDao` rotation/search, DAG gating & retry backoff, retention pruning, MCP cert pinning & Strict Live Mode, `LocalCrashHandler` round-trip, live SQLite `PRAGMA` readbacks, Markdown/log formatters, and `WorkspacePreferences`.
- **GitHub Actions CI (`.github/workflows/android-ci.yml`)**: Automatically runs `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:lintDebug` on push/PR.

---

## Configuration & Build

### Optional Gemini API Key
1. Open the **Secrets** panel in Google AI Studio (or configure `.env` locally — never commit real keys).
2. Set `GEMINI_API_KEY` (declared in `.env.example`).
3. When absent or offline, the app runs seamlessly on its deterministic local Heuristic Core.

### Build & Verify Locally
```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Run unit and Robolectric test suite
./gradlew :app:testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug
```

### Key Technical Identifiers
- **App / Project Name**: `Android-Agent-Hive--Runixlabs` (`app/src/main/res/values/strings.xml`, `settings.gradle.kts`, `metadata.json`)
- **Database**: `android_agent_hive_runixlabs.db` (Room schema **v7**, `exportSchema = true`, FTS4 `hive_memories_fts` & `ipc_logs_fts`)
- **UDS Abstract Namespace**: `@android_agent_hive_runixlabs_qz4`
- **LAN mDNS Service Type**: `_runixlabs-mcp._tcp.` (bidirectional browse + advertise)
- **DR Bundle Format**: `android-agent-hive-runixlabs-dr-bundle` (`runixlabs_hive_state_<ts>.tar.gz` / `.tar.gz.enc`)
- **Workspace Prefs**: `runixlabs_workspace_prefs`
- **CI Workflow**: `.github/workflows/android-ci.yml`
- **Theme**: `AndroidAgentHiveTheme` / `Theme.AndroidAgentHive`
- **Pre-Publishing Compliance**: Zero prohibited permissions (only install-time `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `USE_BIOMETRIC`, and opt-in `POST_NOTIFICATIONS`), 29-char Play-compliant title, release R8 minification & resource shrinking, `last_crash.json` / `backups/` / live WAL backup exclusions, clean `.env.example` placeholder secrets, and zero dynamic code loading.

---

## v7 Final Optimizations & Pre-Publishing Hardening

- **Room FTS4 Full-Text Search (`MIGRATION_6_7`)** — Virtual tables (`hive_memories_fts`, `ipc_logs_fts`) with automatic `INSERT`/`UPDATE`/`DELETE` sync triggers, initial rebuild, and `FtsQuerySanitizer` prefix-match escaping.
- **Durable WorkManager DAG Retry Worker (`DagRetryWorker`)** — Persists retry eligibility (`retry_count < max_retries` and `next_retry_at <= now`) across process death, re-queues failed tasks with exponential backoff, and unlocks completed downstream `WAITING_DEPENDENCY` tasks.
- **Bidirectional mDNS / NSD Pairing (`LanPeerDiscoveryManager`)** — Added `startAdvertising` / `stopAdvertising` (`_runixlabs-mcp._tcp.`) alongside peer scanning with an **Advertise Node** button in the MCP Orchestrator.
- **Termux Dry-Run Pre-Flight Risk & Diff Preview** — Inspects scripts for destructive operations (`rm -rf`, `dd`, `mkfs`), privilege escalation (`sudo`/`su`), network calls, permission changes, and `set -euo pipefail`, displaying a color-coded risk badge and diff preview beside the SHA-256 hash before dispatch.
- **DAG Dependency Chain Strip (`TaskQueueScreen`)** — Visualizes active `parent → child` dependency links, blocked/unlocked status, retry counters, and a one-tap **Retry Sweep** trigger.
- **Backup & R8 Polish** — Excluded `last_crash.json` from cloud backups/device transfers and added an explicit ProGuard keep rule for `LocalCrashHandler`.
