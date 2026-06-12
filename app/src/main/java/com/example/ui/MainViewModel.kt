package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.MessageEntity
import com.example.data.MessageRepository
import com.example.nearby.ConnectionStatus
import com.example.nearby.DiscoveredEndpoint
import com.example.nearby.NearbyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel adhering to Clean Architecture principles.
 * Manages reactive app state, persists messages via Room Database, and coordinates P2P communication.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = MessageRepository(database.messageDao())
    val nearbyManager = NearbyManager(application)

    private val sharedPrefs = application.getSharedPreferences("wifi_messenger_prefs", Context.MODE_PRIVATE)

    // User profile name cached locally in SharedPreferences
    private val _username = MutableStateFlow(sharedPrefs.getString("username", "Jadid User") ?: "Jadid User")
    val username: StateFlow<String> = _username.asStateFlow()

    // Status message cached locally in SharedPreferences
    private val _statusMessage = MutableStateFlow(sharedPrefs.getString("status_message", "No internet needed! 🌐") ?: "No internet needed! 🌐")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    // Avatar icon index cached locally in SharedPreferences
    private val _avatarIndex = MutableStateFlow(sharedPrefs.getInt("avatar_index", 0))
    val avatarIndex: StateFlow<Int> = _avatarIndex.asStateFlow()

    // Observe reactive state flows from NearbyManager
    val connectionStatus: StateFlow<ConnectionStatus> = nearbyManager.connectionStatus
    val discoveredEndpoints: StateFlow<List<DiscoveredEndpoint>> = nearbyManager.discoveredEndpoints
    val connectedEndpointName: StateFlow<String?> = nearbyManager.connectedEndpointName
    val statusLogs: StateFlow<String> = nearbyManager.statusLogs

    // Observe reactive room database messages flow
    val messages: StateFlow<List<MessageEntity>> = repository.allMessages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Observe typing indicator of the connected partner
    private val _isPartnerTyping = MutableStateFlow(false)
    val isPartnerTyping: StateFlow<Boolean> = _isPartnerTyping.asStateFlow()

    init {
        // Clear typing indicator if we disconnect
        viewModelScope.launch {
            nearbyManager.connectionStatus.collect { status ->
                if (status != ConnectionStatus.CONNECTED) {
                    _isPartnerTyping.value = false
                }
            }
        }

        // Register an incoming message callback from the NearbyManager
        nearbyManager.onMessageReceived = { text, senderName ->
            viewModelScope.launch {
                if (text == "SYSTEM_TYPING|ON") {
                    _isPartnerTyping.value = true
                } else if (text == "SYSTEM_TYPING|OFF") {
                    _isPartnerTyping.value = false
                } else if (text.startsWith("MSG|")) {
                    val parts = text.split("|", limit = 3)
                    if (parts.size >= 3) {
                        val uuid = parts[1]
                        val content = parts[2]
                        
                        val incomingMsg = MessageEntity(
                            text = content,
                            timestamp = System.currentTimeMillis(),
                            isSent = false,
                            senderName = senderName,
                            deviceName = nearbyManager.connectedEndpointName.value ?: "Nearby Peer",
                            uuid = uuid,
                            status = "SENT"
                        )
                        repository.insert(incomingMsg)
                        
                        // Send delivery receipt immediately
                        nearbyManager.sendMessage("ACK_DELIV|$uuid")
                        // Send read receipt as well
                        nearbyManager.sendMessage("ACK_READ|$uuid")
                    } else {
                        savePlainIncomingMessage(text, senderName)
                    }
                } else if (text.startsWith("ACK_DELIV|")) {
                    val parts = text.split("|", limit = 2)
                    if (parts.size >= 2) {
                        val uuid = parts[1]
                        repository.updateStatus(uuid, "DELIVERED")
                    }
                } else if (text.startsWith("ACK_READ|")) {
                    val parts = text.split("|", limit = 2)
                    if (parts.size >= 2) {
                        val uuid = parts[1]
                        repository.updateStatus(uuid, "READ")
                    }
                } else {
                    savePlainIncomingMessage(text, senderName)
                }
            }
        }
    }

    private suspend fun savePlainIncomingMessage(text: String, senderName: String) {
        val incomingMsg = MessageEntity(
            text = text,
            timestamp = System.currentTimeMillis(),
            isSent = false,
            senderName = senderName,
            deviceName = nearbyManager.connectedEndpointName.value ?: "Nearby Peer",
            uuid = "",
            status = "SENT"
        )
        repository.insert(incomingMsg)
    }

    /**
     * Updates the username locally and caches it in SharedPreferences.
     */
    fun setUsername(name: String) {
        val trimmedName = name.trim()
        if (trimmedName.isNotEmpty()) {
            _username.value = trimmedName
            sharedPrefs.edit().putString("username", trimmedName).apply()
        }
    }

    /**
     * Updates the status message locally and caches it.
     */
    fun setStatusMessage(status: String) {
        val trimmed = status.trim()
        _statusMessage.value = trimmed
        sharedPrefs.edit().putString("status_message", trimmed).apply()
    }

    /**
     * Updates the avatar index locally and caches it.
     */
    fun setAvatarIndex(index: Int) {
        _avatarIndex.value = index
        sharedPrefs.edit().putInt("avatar_index", index).apply()
    }

    /**
     * Set device as an Advertiser (sharing state)
     */
    fun startSharing() {
        val identity = "${_username.value}|${_avatarIndex.value}|${_statusMessage.value}"
        nearbyManager.startAdvertising(identity)
    }

    /**
     * Set device as a Discoverer (scanning state)
     */
    fun findNearbyDevices() {
        nearbyManager.startDiscovery()
    }

    /**
     * Connect to a specific discovered endpoint
     */
    fun connectToDevice(endpoint: DiscoveredEndpoint) {
        val identity = "${_username.value}|${_avatarIndex.value}|${_statusMessage.value}"
        nearbyManager.connectTo(endpoint, identity)
    }

    /**
     * Transmits a text message to the connected device and saves it to local sqlite.
     */
    fun sendMessageText(text: String) {
        if (text.isBlank()) return
        val currentPeerName = nearbyManager.connectedEndpointName.value ?: "Nearby Peer"
        val uuid = java.util.UUID.randomUUID().toString()
        val formattedPayload = "MSG|$uuid|$text"
        
        val isSentOk = nearbyManager.sendMessage(formattedPayload)
        if (isSentOk) {
            viewModelScope.launch {
                val sentMsg = MessageEntity(
                    text = text,
                    timestamp = System.currentTimeMillis(),
                    isSent = true,
                    senderName = _username.value,
                    deviceName = currentPeerName,
                    uuid = uuid,
                    status = "SENT"
                )
                repository.insert(sentMsg)
            }
        }
    }

    /**
     * Sends typing state signals to the connected peer over Nearby Connections.
     */
    fun sendTypingSignal(isTyping: Boolean) {
        val payload = if (isTyping) "SYSTEM_TYPING|ON" else "SYSTEM_TYPING|OFF"
        nearbyManager.sendMessage(payload)
    }

    /**
     * Clear historic messages from Room database.
     */
    fun clearChat() {
        viewModelScope.launch {
            repository.clear()
        }
    }

    /**
     * Closes the connection and resets NearbyManager.
     */
    fun disconnectP2P() {
        nearbyManager.disconnect()
    }

    override fun onCleared() {
        super.onCleared()
        nearbyManager.resetToOffline()
    }
}
