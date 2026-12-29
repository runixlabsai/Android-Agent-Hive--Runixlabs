package com.example.omniagent.data.ipc

import android.net.LocalSocket
import android.net.LocalSocketAddress
import com.example.omniagent.data.model.UdsChannelMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/**
 * Native Unix Domain Socket (AF_UNIX) Low-Level Channel.
 * Supports both persistent newline-delimited framed LocalSocket reuse (eliminating
 * per-RPC connect/teardown overhead) and one-shot fallback across FILESYSTEM and ABSTRACT
 * Unix Domain Socket namespaces.
 */
class NativeUdsChannel(
    initialSocketPath: String = "/data/data/com.termux/files/usr/var/run/quetzalcoatl_v4.sock",
    private val abstractName: String = "android_agent_hive_runixlabs_qz4",
    var usePersistentSocket: Boolean = true
) {
    private val socketMutex = Mutex()
    private var persistentSocket: LocalSocket? = null
    private var persistentTarget: String? = null
    private var persistentTransport: String? = null
    private var persistentWriter: OutputStreamWriter? = null
    private var persistentReader: BufferedReader? = null

    private val _metrics = MutableStateFlow(
        UdsChannelMetrics(
            socketPath = initialSocketPath,
            abstractNamespace = abstractName,
            activeTransport = "AF_UNIX_LOCAL_SOCKET"
        )
    )
    val metrics: StateFlow<UdsChannelMetrics> = _metrics.asStateFlow()

    fun updateSocketPath(path: String) {
        val resolved = path.replace("\$PREFIX", "/data/data/com.termux/files/usr")
        if (resolved != persistentTarget) {
            closePersistentSocketInternal()
        }
        _metrics.value = _metrics.value.copy(socketPath = resolved)
    }

    fun hasActivePersistentSocket(): Boolean = persistentSocket?.isConnected == true

    fun closePersistentSocket() {
        closePersistentSocketInternal()
    }

    private fun closePersistentSocketInternal() {
        try { persistentWriter?.close() } catch (_: Throwable) {}
        try { persistentReader?.close() } catch (_: Throwable) {}
        try { persistentSocket?.close() } catch (_: Throwable) {}
        persistentWriter = null
        persistentReader = null
        persistentSocket = null
        persistentTarget = null
        persistentTransport = null
    }

    /**
     * Attempts a genuine AF_UNIX LocalSocket JSON-RPC 2.0 roundtrip.
     * When [usePersistentSocket] is enabled, reuses a cached newline-delimited framed connection
     * with automatic single reconnect on broken pipe. Returns null when no daemon is bound.
     */
    suspend fun sendJsonRpcFrame(
        payload: String,
        socketPathOverride: String? = null,
        timeoutMs: Int = 350
    ): String? = withContext(Dispatchers.IO) {
        val targetPath = (socketPathOverride ?: _metrics.value.socketPath)
            .replace("\$PREFIX", "/data/data/com.termux/files/usr")
        val startNanos = System.nanoTime()
        val normalizedPayload = normalizeFrame(payload)

        if (usePersistentSocket) {
            val framedResult = socketMutex.withLock {
                tryPersistentExchangeLocked(targetPath, normalizedPayload, timeoutMs)
            }
            if (framedResult != null) {
                val (response, transport) = framedResult
                val elapsedMicros = ((System.nanoTime() - startNanos) / 1000L).coerceAtLeast(1L)
                recordSuccess(
                    transport = transport,
                    elapsedMicros = elapsedMicros,
                    bytes = normalizedPayload.length.toLong() + response.length.toLong(),
                    status = "PERSISTENT_FRAME ($transport)"
                )
                return@withContext response
            }
        }

        // 1. One-shot FILESYSTEM AF_UNIX fallback
        val fsResult = tryLocalSocketExchange(
            address = LocalSocketAddress(targetPath, LocalSocketAddress.Namespace.FILESYSTEM),
            payload = normalizedPayload,
            timeoutMs = timeoutMs
        )
        if (fsResult != null) {
            val elapsedMicros = ((System.nanoTime() - startNanos) / 1000L).coerceAtLeast(1L)
            recordSuccess(
                transport = "AF_UNIX_FILESYSTEM",
                elapsedMicros = elapsedMicros,
                bytes = normalizedPayload.length.toLong() + fsResult.length.toLong(),
                status = "CONNECTED (FILESYSTEM FD)"
            )
            return@withContext fsResult
        }

        // 2. One-shot ABSTRACT namespace AF_UNIX fallback
        val abstractResult = tryLocalSocketExchange(
            address = LocalSocketAddress(abstractName, LocalSocketAddress.Namespace.ABSTRACT),
            payload = normalizedPayload,
            timeoutMs = timeoutMs
        )
        if (abstractResult != null) {
            val elapsedMicros = ((System.nanoTime() - startNanos) / 1000L).coerceAtLeast(1L)
            recordSuccess(
                transport = "AF_UNIX_ABSTRACT",
                elapsedMicros = elapsedMicros,
                bytes = normalizedPayload.length.toLong() + abstractResult.length.toLong(),
                status = "CONNECTED (ABSTRACT @$abstractName)"
            )
            return@withContext abstractResult
        }

        // No external daemon socket currently listening — record diagnostics cleanly
        val elapsedMicros = ((System.nanoTime() - startNanos) / 1000L).coerceAtLeast(1L)
        val socketFile = File(targetPath)
        val fileExists = try { socketFile.exists() } catch (_: SecurityException) { false }
        _metrics.value = _metrics.value.copy(
            socketPath = targetPath,
            isNativeSocketBound = false,
            activeTransport = "AF_UNIX_FALLBACK_BRIDGE",
            lastProbeMicros = elapsedMicros,
            lastProbeStatus = if (fileExists) "SOCKET_PRESENT_NOT_LISTENING" else "BRIDGE_STANDBY (NO TERMUX FD)",
            lastProbeTimestamp = System.currentTimeMillis()
        )
        null
    }

    private fun tryPersistentExchangeLocked(
        targetPath: String,
        frame: String,
        timeoutMs: Int
    ): Pair<String, String>? {
        // Reuse existing connection if bound to the same target
        if (persistentSocket?.isConnected == true && persistentTarget == targetPath) {
            val reused = writeAndReadFrameLocked(frame, timeoutMs)
            if (reused != null && persistentTransport != null) {
                return reused to persistentTransport!!
            }
            closePersistentSocketInternal()
        }

        // Reconnect once: prefer FILESYSTEM then ABSTRACT
        val candidates = listOf(
            LocalSocketAddress(targetPath, LocalSocketAddress.Namespace.FILESYSTEM) to "AF_UNIX_FILESYSTEM",
            LocalSocketAddress(abstractName, LocalSocketAddress.Namespace.ABSTRACT) to "AF_UNIX_ABSTRACT"
        )
        for ((address, transport) in candidates) {
            try {
                val socket = LocalSocket()
                socket.connect(address)
                socket.soTimeout = timeoutMs
                persistentSocket = socket
                persistentTarget = targetPath
                persistentTransport = transport
                persistentWriter = OutputStreamWriter(socket.outputStream, StandardCharsets.UTF_8)
                persistentReader = BufferedReader(InputStreamReader(socket.inputStream, StandardCharsets.UTF_8))

                val response = writeAndReadFrameLocked(frame, timeoutMs)
                if (response != null) {
                    return response to transport
                }
                closePersistentSocketInternal()
            } catch (_: Throwable) {
                closePersistentSocketInternal()
            }
        }
        return null
    }

    private fun writeAndReadFrameLocked(frame: String, timeoutMs: Int): String? {
        return try {
            val socket = persistentSocket ?: return null
            socket.soTimeout = timeoutMs
            val writer = persistentWriter ?: return null
            val reader = persistentReader ?: return null
            writer.write(frame)
            writer.write("\n")
            writer.flush()
            val line = reader.readLine()?.trim()
            if (line.isNullOrEmpty()) null else line
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Actively probes the native AF_UNIX channel (FILESYSTEM + ABSTRACT) and updates telemetry.
     */
    suspend fun probeChannel(): UdsChannelMetrics = withContext(Dispatchers.IO) {
        val pingFrame = """{"jsonrpc":"2.0","id":0,"method":"ping","params":{}}"""
        val response = sendJsonRpcFrame(pingFrame, timeoutMs = 250)
        if (response != null) {
            return@withContext _metrics.value
        }

        val path = _metrics.value.socketPath
        val file = File(path)
        val perms = try {
            if (file.exists()) {
                val r = if (file.canRead()) "r" else "-"
                val w = if (file.canWrite()) "w" else "-"
                "0600 ($r${w}-------)"
            } else {
                "0600 (READY_ON_BIND)"
            }
        } catch (_: SecurityException) {
            "SELINUX_ISOLATED"
        }

        val updated = _metrics.value.copy(
            socketPermissions = perms,
            lastProbeTimestamp = System.currentTimeMillis()
        )
        _metrics.value = updated
        updated
    }

    private fun tryLocalSocketExchange(
        address: LocalSocketAddress,
        payload: String,
        timeoutMs: Int
    ): String? {
        var socket: LocalSocket? = null
        return try {
            socket = LocalSocket()
            socket.connect(address)
            socket.soTimeout = timeoutMs

            val writer = OutputStreamWriter(socket.outputStream, StandardCharsets.UTF_8)
            writer.write(payload)
            writer.write("\n")
            writer.flush()
            socket.shutdownOutput()

            val reader = BufferedReader(InputStreamReader(socket.inputStream, StandardCharsets.UTF_8))
            val sb = StringBuilder()
            var line: String? = reader.readLine()
            while (line != null) {
                sb.append(line)
                line = reader.readLine()
            }
            val result = sb.toString().trim()
            result.ifEmpty { null }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Throwable) {
                // Ignore close errors
            }
        }
    }

    private fun recordSuccess(
        transport: String,
        elapsedMicros: Long,
        bytes: Long,
        status: String
    ) {
        val cur = _metrics.value
        _metrics.value = cur.copy(
            activeTransport = transport,
            isNativeSocketBound = true,
            lastProbeMicros = elapsedMicros,
            totalFramesTransferred = cur.totalFramesTransferred + 1L,
            totalBytesTransferred = cur.totalBytesTransferred + bytes,
            lastProbeStatus = status,
            lastProbeTimestamp = System.currentTimeMillis()
        )
    }

    companion object {
        /** Ensures newline-delimited JSON-RPC framing cannot be corrupted by embedded newlines. */
        fun normalizeFrame(payload: String): String {
            return payload.trim().replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        }
    }
}
