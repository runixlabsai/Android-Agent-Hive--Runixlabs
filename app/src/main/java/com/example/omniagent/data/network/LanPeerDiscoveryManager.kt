package com.example.omniagent.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.example.omniagent.data.model.LanPeerNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Discovers sibling Android-Agent-Hive--Runixlabs MCP nodes on the local Wi-Fi / DeX LAN
 * using Android's zero-permission [NsdManager] mDNS browser (`_runixlabs-mcp._tcp.`).
 */
class LanPeerDiscoveryManager(private val context: Context) {

    private val nsdManager: NsdManager? = try {
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    } catch (_: Throwable) {
        null
    }

    private val _discoveredPeers = MutableStateFlow<List<LanPeerNode>>(emptyList())
    val discoveredPeers: StateFlow<List<LanPeerNode>> = _discoveredPeers.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _isAdvertising = MutableStateFlow(false)
    val isAdvertising: StateFlow<Boolean> = _isAdvertising.asStateFlow()

    private val _statusMessage = MutableStateFlow("Idle")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun startDiscovery() {
        val manager = nsdManager ?: run {
            _statusMessage.value = "NsdManager unavailable on this device"
            return
        }
        if (_isDiscovering.value) return
        _discoveredPeers.value = emptyList()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
                _statusMessage.value = "Scanning LAN for $SERVICE_TYPE peers..."
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_runixlabs-mcp", ignoreCase = true)) return
                resolveService(manager, service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredPeers.value = _discoveredPeers.value.filterNot { it.serviceName == service.serviceName }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
                _statusMessage.value = "Discovery stopped (${_discoveredPeers.value.size} found)"
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
                _statusMessage.value = "Discovery start failed (code=$errorCode)"
                runCatching { manager.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }
        }

        discoveryListener = listener
        try {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Throwable) {
            discoveryListener = null
            _isDiscovering.value = false
            _statusMessage.value = "LAN scan unavailable: ${e.message}"
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(manager: NsdManager, service: NsdServiceInfo) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                val host = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    serviceInfo.hostAddresses.firstOrNull()?.hostAddress
                } else {
                    serviceInfo.host?.hostAddress
                } ?: return
                val port = serviceInfo.port.takeIf { it > 0 } ?: 8765
                val uri = "http://$host:$port"
                val peer = LanPeerNode(
                    serviceName = serviceInfo.serviceName,
                    host = host,
                    port = port,
                    transportUri = uri
                )
                val updated = _discoveredPeers.value.filterNot { it.serviceName == peer.serviceName } + peer
                _discoveredPeers.value = updated
                _statusMessage.value = "Found ${updated.size} LAN peer(s)"
            }
        }
        try {
            manager.resolveService(service, resolveListener)
        } catch (_: Throwable) {
            // Ignore concurrent resolve contention
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        val listener = discoveryListener ?: return
        discoveryListener = null
        runCatching { manager.stopServiceDiscovery(listener) }
        _isDiscovering.value = false
    }

    fun startAdvertising(
        port: Int = DEFAULT_PORT,
        serviceName: String = "Runixlabs-Hive-${Build.MODEL.replace(Regex("[^A-Za-z0-9-]"), "-").take(18)}"
    ) {
        val manager = nsdManager ?: run {
            _statusMessage.value = "NsdManager unavailable on this device"
            return
        }
        if (_isAdvertising.value) return

        val info = NsdServiceInfo().apply {
            this.serviceName = serviceName
            this.serviceType = SERVICE_TYPE
            this.port = port.coerceIn(1024, 65535)
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                _isAdvertising.value = true
                _statusMessage.value = "Advertising '${nsdServiceInfo.serviceName}' on port ${info.port}"
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                _isAdvertising.value = false
                _statusMessage.value = "Advertise failed (code=$errorCode)"
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                _isAdvertising.value = false
                _statusMessage.value = "LAN advertisement stopped"
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                _isAdvertising.value = false
            }
        }

        registrationListener = listener
        try {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Throwable) {
            registrationListener = null
            _isAdvertising.value = false
            _statusMessage.value = "Advertise unavailable: ${e.message}"
        }
    }

    fun stopAdvertising() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { manager.unregisterService(listener) }
        _isAdvertising.value = false
    }

    companion object {
        const val SERVICE_TYPE = "_runixlabs-mcp._tcp."
        const val DEFAULT_PORT = 8765
    }
}
