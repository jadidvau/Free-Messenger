package com.example.nearby

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Connection states for Nearby Connections lifecycle.
 */
enum class ConnectionStatus {
    OFFLINE,
    ADVERTISING,
    DISCOVERING,
    CONNECTED
}

/**
 * Model representing a discovered nearby device.
 */
data class DiscoveredEndpoint(
    val id: String,
    val name: String
)

/**
 * NearbyManager controls Google Nearby Connections.
 * Handles background advertisement, background discovery, connection handshakes, and binary transmission.
 */
class NearbyManager(private val context: Context) {
    
    // Core Play Services client for network operations
    private val connectionsClient = Nearby.getConnectionsClient(context)
    
    // Service ID uniquely identifies this application in the nearby cluster
    private val SERVICE_ID = "com.example.wifimessenger"

    // Connection flow representing the current P2P state machine
    private val _connectionStatus = MutableStateFlow(ConnectionStatus.OFFLINE)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    // Discovered nearby peers available for connection
    private val _discoveredEndpoints = MutableStateFlow<List<DiscoveredEndpoint>>(emptyList())
    val discoveredEndpoints: StateFlow<List<DiscoveredEndpoint>> = _discoveredEndpoints.asStateFlow()

    // The remote peer's endpoint ID
    private val _connectedEndpointId = MutableStateFlow<String?>(null)
    val connectedEndpointId: StateFlow<String?> = _connectedEndpointId.asStateFlow()

    // The remote peer's user name
    private val _connectedEndpointName = MutableStateFlow<String?>(null)
    val connectedEndpointName: StateFlow<String?> = _connectedEndpointName.asStateFlow()

    // Human-readable status messages / logs shown in the UI
    private val _statusLogs = MutableStateFlow<String>("Offline. Name your profile and start!")
    val statusLogs: StateFlow<String> = _statusLogs.asStateFlow()

    // Callback used by the ViewModel to insert incoming messages to DB
    var onMessageReceived: ((text: String, senderName: String) -> Unit)? = null

    /**
     * Payload Callback receives incoming data streams (bytes, files or streams)
     */
    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            // Check if the received payload is a Byte array (which represents our text messages)
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes() ?: return
                val text = String(bytes, Charsets.UTF_8)
                val sender = _connectedEndpointName.value ?: "Nearby Peer"
                
                Log.d("WiFiMessenger", "Payload received: '$text' from $sender ($endpointId)")
                onMessageReceived?.invoke(text, sender)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Bytes are transferred almost instantly, status updates can be monitored here for large streams
        }
    }

    /**
     * Callback on the Advertiser's side or connection-recipient's side
     */
    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            addLog("Connection request from ${info.endpointName}. Auto-accepting...")
            
            // Auto-accepting connections for seamless testing
            connectionsClient.acceptConnection(endpointId, payloadCallback)
                .addOnSuccessListener {
                    addLog("Auto-accepted connection with ${info.endpointName}")
                }
                .addOnFailureListener { e ->
                    addLog("Could not accept handshake: ${e.localizedMessage}")
                }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                _connectedEndpointId.value = endpointId
                _connectionStatus.value = ConnectionStatus.CONNECTED
                addLog("Connected with ${_connectedEndpointName.value}!")
                
                // Stop secondary scanning and broadcasting once connection is fully established
                connectionsClient.stopAdvertising()
                connectionsClient.stopDiscovery()
            } else {
                addLog("Handshake failed: ${result.status.statusMessage ?: result.status.statusCode}")
                resetToOffline()
            }
        }

        override fun onDisconnected(endpointId: String) {
            addLog("Peer disconnected.")
            resetToOffline()
        }
    }

    /**
     * Start Broadcasting (Advertiser Mode)
     * Other devices nearby can find and initiate connection requests.
     */
    fun startAdvertising(localUserName: String) {
        resetToOffline()
        addLog("Broadcasting peer network as \"$localUserName\"...")
        
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER) // Optimal decentralized networking standard
            .build()

        connectionsClient.startAdvertising(
            localUserName,
            SERVICE_ID,
            object : ConnectionLifecycleCallback() {
                override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
                    addLog("Incoming connection initiated from ${info.endpointName}. Accepting...")
                    _connectedEndpointName.value = info.endpointName
                    connectionsClient.acceptConnection(endpointId, payloadCallback)
                }

                override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
                    if (result.status.isSuccess) {
                        _connectedEndpointId.value = endpointId
                        _connectionStatus.value = ConnectionStatus.CONNECTED
                        addLog("Connected with Peer!")
                        connectionsClient.stopAdvertising()
                        connectionsClient.stopDiscovery()
                    } else {
                        addLog("Broadcaster connection failed.")
                        resetToOffline()
                    }
                }

                override fun onDisconnected(endpointId: String) {
                    addLog("Broadcaster disconnected from peer.")
                    resetToOffline()
                }
            },
            options
        ).addOnSuccessListener {
            _connectionStatus.value = ConnectionStatus.ADVERTISING
            addLog("Advertising online. Waiting for receivers to join...")
        }.addOnFailureListener { e ->
            addLog("Advertising failed: ${e.localizedMessage}. Check Bluetooth/location settings.")
            _connectionStatus.value = ConnectionStatus.OFFLINE
        }
    }

    /**
     * Start Scanner (Discoverer Mode)
     * Scanning for broadcasting networks nearby.
     */
    fun startDiscovery() {
        resetToOffline()
        addLog("Initializing scanning for nearby hosts...")
        _discoveredEndpoints.value = emptyList()

        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        connectionsClient.startDiscovery(
            SERVICE_ID,
            object : EndpointDiscoveryCallback() {
                override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                    addLog("Discovered peer: ${info.endpointName}")
                    val list = _discoveredEndpoints.value.toMutableList()
                    if (list.none { it.id == endpointId }) {
                        list.add(DiscoveredEndpoint(endpointId, info.endpointName))
                        _discoveredEndpoints.value = list
                    }
                }

                override fun onEndpointLost(endpointId: String) {
                    addLog("Lost peer: $endpointId")
                    val list = _discoveredEndpoints.value.toMutableList()
                    list.removeAll { it.id == endpointId }
                    _discoveredEndpoints.value = list
                }
            },
            options
        ).addOnSuccessListener {
            _connectionStatus.value = ConnectionStatus.DISCOVERING
            addLog("Scanning active. Choose a peer below to initiate link.")
        }.addOnFailureListener { e ->
            addLog("Scanning failed: ${e.localizedMessage}. Verify Nearby Wi-Fi & Bluetooth.")
            _connectionStatus.value = ConnectionStatus.OFFLINE
        }
    }

    /**
     * Initiate Outgoing Connection to a specific peer endpoint
     */
    fun connectTo(endpoint: DiscoveredEndpoint, localUserName: String) {
        addLog("Connecting to ${endpoint.name}...")
        _connectedEndpointName.value = endpoint.name

        connectionsClient.requestConnection(
            localUserName,
            endpoint.id,
            object : ConnectionLifecycleCallback() {
                override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
                    addLog("Outgoing connection initiated with ${info.endpointName}. Accepting...")
                    connectionsClient.acceptConnection(endpointId, payloadCallback)
                }

                override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
                    if (result.status.isSuccess) {
                        _connectedEndpointId.value = endpointId
                        _connectionStatus.value = ConnectionStatus.CONNECTED
                        addLog("Connected with ${endpoint.name}!")
                        connectionsClient.stopAdvertising()
                        connectionsClient.stopDiscovery()
                    } else {
                        addLog("Connection rejected: ${result.status.statusCode}")
                        resetToOffline()
                    }
                }

                override fun onDisconnected(endpointId: String) {
                    addLog("P2P session closed by peer.")
                    resetToOffline()
                }
            }
        ).addOnSuccessListener {
            addLog("Requesting handshake...")
        }.addOnFailureListener { e ->
            addLog("Connection failed: ${e.localizedMessage}")
        }
    }

    /**
     * Sends String payload over bytes
     */
    fun sendMessage(text: String): Boolean {
        val targetId = _connectedEndpointId.value
        if (targetId == null) {
            addLog("Message dropped: not connected to any device.")
            return false
        }

        val payload = Payload.fromBytes(text.toByteArray(Charsets.UTF_8))
        connectionsClient.sendPayload(targetId, payload)
            .addOnSuccessListener {
                Log.d("WiFiMessenger", "Payload byte transmitted successfully.")
            }
            .addOnFailureListener { e ->
                addLog("Transmission failure: ${e.localizedMessage}")
            }
        return true
    }

    /**
     * Closes the active peer session and returns to offline mode
     */
    fun disconnect() {
        _connectedEndpointId.value?.let {
            connectionsClient.disconnectFromEndpoint(it)
        }
        resetToOffline()
    }

    /**
     * Helper to shut down scanning/broadcasting and clear discovery lists
     */
    fun resetToOffline() {
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
        } catch (e: Exception) {
            Log.e("WiFiMessenger", "Error stopping client operations: ${e.localizedMessage}")
        }
        _connectedEndpointId.value = null
        _connectedEndpointName.value = null
        _discoveredEndpoints.value = emptyList()
        _connectionStatus.value = ConnectionStatus.OFFLINE
    }

    private fun addLog(message: String) {
        Log.d("WiFiMessenger", "LOG: $message")
        _statusLogs.value = message
    }
}
