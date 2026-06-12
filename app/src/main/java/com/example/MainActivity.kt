package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MessageEntity
import com.example.nearby.ConnectionStatus
import com.example.nearby.DiscoveredEndpoint
import com.example.ui.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.launch

// Helper to safely parse raw serialized P2P identities
fun parseIdentityName(raw: String): Triple<String, Int, String> {
    val parts = raw.split("|")
    return if (parts.size >= 3) {
        val name = parts[0]
        val avatarIndex = parts[1].toIntOrNull() ?: 0
        val status = parts[2]
        Triple(name, avatarIndex, status)
    } else if (parts.size == 2) {
        val name = parts[0]
        val avatarIndex = parts[1].toIntOrNull() ?: 0
        Triple(name, avatarIndex, "Active nearby peer ⚡")
    } else {
        Triple(raw, 0, "Active nearby peer ⚡")
    }
}

/**
 * Main entrance of the WiFi Messenger application.
 * Employs Edge-to-Edge displays and sets up the root Compose container.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    WifiMessengerApp(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

/**
 * Main application layout.
 * Controls reactive permission workflows and directs viewport rendering (Setup screen vs Chat screen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiMessengerApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val viewModel: MainViewModel = viewModel()

    // Observe state from ViewModel
    val currentUserName by viewModel.username.collectAsState()
    val currentStatusMessage by viewModel.statusMessage.collectAsState()
    val currentAvatarIndex by viewModel.avatarIndex.collectAsState()
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val discoveredEndpoints by viewModel.discoveredEndpoints.collectAsState()
    val connectedEndpointName by viewModel.connectedEndpointName.collectAsState()
    val statusLogs by viewModel.statusLogs.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val isPartnerTyping by viewModel.isPartnerTyping.collectAsState()

    var showSettings by remember { mutableStateOf(false) }

    // Manage permission states
    var permissionsGranted by remember { mutableStateOf(hasRequiredPermissions(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        permissionsGranted = allGranted
        if (allGranted) {
            Toast.makeText(context, "Permissions granted successfully!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "All permissions are required for offline P2P communication.", Toast.LENGTH_LONG).show()
        }
    }

    // Trigger permission requests if not already fully granted
    LaunchedEffect(Unit) {
        if (!hasRequiredPermissions(context)) {
            permissionLauncher.launch(getRequiredPermissionsList())
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Slate900)
    ) {
        if (showSettings) {
            SettingsScreen(
                currentUserName = currentUserName,
                currentStatusMessage = currentStatusMessage,
                currentAvatarIndex = currentAvatarIndex,
                onBack = { showSettings = false },
                onSaveProfile = { newName, newStatus, newAvatar ->
                    viewModel.setUsername(newName)
                    viewModel.setStatusMessage(newStatus)
                    viewModel.setAvatarIndex(newAvatar)
                },
                onClearChat = { viewModel.clearChat() },
                onDisconnect = { viewModel.disconnectP2P() },
                isConnected = connectionStatus == ConnectionStatus.CONNECTED
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                
                // Sophisticated Dark Header Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900)
                        .padding(top = 16.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "WiFi Messenger",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = (-0.5).sp
                            )
                        }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Sophisticated Dark Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0x1A3B82F6)) // bg-blue-500/10
                                    .border(1.dp, Color(0x4D3B82F6), RoundedCornerShape(100.dp)) // border-blue-500/30
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "No Internet Needed",
                                    color = BrandSecondary, // text-blue-400
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            // Dynamic Settings Icon
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Open Settings Screen",
                                    tint = Slate100,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val pulseAlpha by rememberInfiniteTransition(label = "").animateFloat(
                                initialValue = 0.4f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1200, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = ""
                            )
                            
                            val statusDotColor = when (connectionStatus) {
                                ConnectionStatus.OFFLINE -> Color(0xFF64748B)  // Slate-500
                                ConnectionStatus.ADVERTISING -> Color(0xFF10B981) // Emerald pulse
                                ConnectionStatus.DISCOVERING -> BrandPrimary      // Scanning blue
                                ConnectionStatus.CONNECTED -> Color(0xFF10B981)    // Solid Emerald
                            }
                            
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor.copy(alpha = if (connectionStatus == ConnectionStatus.OFFLINE) 1f else pulseAlpha))
                            )
                            
                            val statusSubtitleText = when (connectionStatus) {
                                ConnectionStatus.OFFLINE -> "Nearby P2P Offline"
                                ConnectionStatus.ADVERTISING -> "Broadcasting mesh service..."
                                ConnectionStatus.DISCOVERING -> "Scanning for nearby peers..."
                                ConnectionStatus.CONNECTED -> "Connected to "
                            }
                            
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = statusSubtitleText,
                                    color = Color(0xFF94A3B8), // text-slate-400
                                    fontSize = 13.sp
                                )
                                if (connectionStatus == ConnectionStatus.CONNECTED) {
                                    val parsedName = parseIdentityName(connectedEndpointName ?: "Nearby Peer").first
                                    Text(
                                        text = parsedName,
                                        color = BrandSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                        
                        // Unified Tray Actions
                        if (connectionStatus == ConnectionStatus.CONNECTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { viewModel.clearChat() },
                                    modifier = Modifier.size(36.dp).testTag("clear_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Clear Chat History",
                                        tint = Slate500,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.disconnectP2P() },
                                    modifier = Modifier.size(36.dp).testTag("disconnect_peer_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Disconnect Peer connection",
                                        tint = Color(0xFFEF4444), // red-500
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dynamic view based on device connection states
                AnimatedContent(
                    targetState = connectionStatus == ConnectionStatus.CONNECTED,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                    },
                    label = "viewport_switch"
                ) { isConnected ->
                    if (isConnected) {
                        // Chat Screen Stage
                        ChatScreen(
                            currentUserName = currentUserName,
                            partnerName = connectedEndpointName ?: "Nearby Peer",
                            messages = messages,
                            isPartnerTyping = isPartnerTyping,
                            onTypingSignal = { typing -> viewModel.sendTypingSignal(typing) },
                            onSendMessage = { text -> viewModel.sendMessageText(text) }
                        )
                    } else {
                        // Portal Setup Stage
                        SetupScreen(
                            permissionsGranted = permissionsGranted,
                            currentUserName = currentUserName,
                            currentStatusMessage = currentStatusMessage,
                            currentAvatarIndex = currentAvatarIndex,
                            connectionStatus = connectionStatus,
                            discoveredEndpoints = discoveredEndpoints,
                            statusLogs = statusLogs,
                            onGrantClicked = { permissionLauncher.launch(getRequiredPermissionsList()) },
                            onSaveName = { name -> viewModel.setUsername(name) },
                            onStartSharing = { viewModel.startSharing() },
                            onStartDiscovery = { viewModel.findNearbyDevices() },
                            onConnectToPeer = { device -> viewModel.connectToDevice(device) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Setup screen allowing the user to configure nickname, initiate connections, and discover online devices.
 */
@Composable
fun SetupScreen(
    permissionsGranted: Boolean,
    currentUserName: String,
    currentStatusMessage: String,
    currentAvatarIndex: Int,
    connectionStatus: ConnectionStatus,
    discoveredEndpoints: List<DiscoveredEndpoint>,
    statusLogs: String,
    onGrantClicked: () -> Unit,
    onSaveName: (String) -> Unit,
    onStartSharing: () -> Unit,
    onStartDiscovery: () -> Unit,
    onConnectToPeer: (DiscoveredEndpoint) -> Unit
) {
    val scrollState = rememberLazyListState()
    var nameInput by remember { mutableStateOf(currentUserName) }
    var isEditingName by remember { mutableStateOf(false) }
    var showDeveloperInfo by remember { mutableStateOf(false) }

    // Sync input with state transitions
    LaunchedEffect(currentUserName) {
        nameInput = currentUserName
    }

    LazyColumn(
        state = scrollState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        
        // 1. Offline Info Tip Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x0C3B82F6)) // blue-500/5 matching
                    .border(1.dp, Color(0x333B82F6), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0x1A3B82F6)),
                        contentAlignment = Alignment.Center
                    ) {
                        WifiIcon(
                            tint = BrandSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Decentralized P2P Active",
                            color = Slate100,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Connects directly via secure local Wi-Fi & Bluetooth mesh networks. No cell signal or internet required.",
                            color = Color(0xFF94A3B8), // slate-400
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // 2. Grant Permissions Panel (Show if missing)
        if (!permissionsGranted) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Security Alert",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "System Permissions Required",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Bluetooth scanning, local Wi-Fi pairing and position coordinates are necessary to perform zero-network discovery.",
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onGrantClicked,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("grant_permissions_button")
                        ) {
                            Text("Grant Access Permissions", color = Color.White)
                        }
                    }
                }
            }
        }

        // 3. User Identity Setup Profile Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Your Offline Identity",
                        color = Slate505,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (!isEditingName) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val currentPreset = AvatarPresets.getOrElse(currentAvatarIndex) { AvatarPresets[0] }
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(currentPreset.backgroundColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentPreset.emoji,
                                        fontSize = 24.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = currentUserName,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate100
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = currentStatusMessage,
                                        fontSize = 12.sp,
                                        color = Slate505
                                    )
                                }
                            }
                            IconButton(
                                onClick = { isEditingName = true },
                                modifier = Modifier.testTag("edit_nickname_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Rename profile",
                                    tint = BrandSecondary
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            placeholder = { Text("E.g. Jadid Mollik") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Slate100,
                                unfocusedTextColor = Slate100,
                                focusedBorderColor = BrandSecondary,
                                unfocusedBorderColor = Slate700
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (nameInput.isNotBlank()) {
                                    onSaveName(nameInput)
                                }
                                isEditingName = false
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("username_input"),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (nameInput.isNotBlank()) {
                                            onSaveName(nameInput)
                                        }
                                        isEditingName = false
                                    },
                                    modifier = Modifier.testTag("save_username_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Confirm",
                                        tint = BrandSecondary
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 4. Command Launcher Hub
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Mesh Network Controls",
                        color = Slate505,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartSharing,
                            enabled = permissionsGranted,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandPrimary,
                                disabledContainerColor = Slate700
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("start_sharing_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Active broadcast",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Start Sharing",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onStartDiscovery,
                            enabled = permissionsGranted,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Slate700,
                                disabledContainerColor = Slate700
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("find_devices_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Scan peer nodes",
                                modifier = Modifier.size(18.dp),
                                tint = BrandSecondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Scan Peers",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate100,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Status Indicator Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Slate900)
                            .padding(10.dp)
                    ) {
                        val pulseAlpha by rememberInfiniteTransition(label = "").animateFloat(
                            initialValue = 0.4f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1200, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = ""
                        )

                        val indicatorColor = when (connectionStatus) {
                            ConnectionStatus.OFFLINE -> Slate500
                            ConnectionStatus.ADVERTISING -> BrandSecondary
                            ConnectionStatus.DISCOVERING -> BrandPrimary
                            ConnectionStatus.CONNECTED -> Color.Green
                        }

                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(indicatorColor.copy(alpha = if (connectionStatus == ConnectionStatus.OFFLINE) 1f else pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Status: ${connectionStatus.name}",
                            fontSize = 12.sp,
                            color = Slate100,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Technical message logger
                    Text(
                        text = statusLogs,
                        fontSize = 12.sp,
                        color = Slate505,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
        }

        // 5. Scan Output / Devices Section
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Discovered Nodes",
                            color = Slate505,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        )
                        if (connectionStatus == ConnectionStatus.DISCOVERING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = BrandSecondary,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (discoveredEndpoints.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Slate900.copy(alpha = 0.5f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (connectionStatus == ConnectionStatus.DISCOVERING) {
                                    "No peers found yet. Listening..."
                                } else {
                                    "Press 'Scan Peers' to discover nearby devices"
                                },
                                color = Slate505,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            discoveredEndpoints.forEach { endpoint ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Slate900)
                                        .clickable { onConnectToPeer(endpoint) }
                                        .padding(12.dp)
                                        .testTag("peer_device_row_${endpoint.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val (parsedName, parsedAvatar, parsedStatus) = parseIdentityName(endpoint.name)
                                        val peerPreset = AvatarPresets.getOrElse(parsedAvatar) { AvatarPresets[0] }
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(peerPreset.backgroundColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = peerPreset.emoji,
                                                fontSize = 18.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = parsedName,
                                                color = Slate100,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = parsedStatus,
                                                color = Slate505,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(BrandPrimary.copy(alpha = 0.15f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Tap to Connect",
                                            color = BrandSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Developer Credit Settings Accordion
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDeveloperInfo = !showDeveloperInfo },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Settings credits",
                                tint = BrandSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Settings & Credits",
                                color = Slate100,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Icon(
                            imageVector = if (showDeveloperInfo) Icons.Default.Refresh else Icons.Default.PlayArrow,
                            contentDescription = "Expand info",
                            tint = Slate505,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showDeveloperInfo) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Divider(color = Slate700, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Application Name", fontSize = 12.sp, color = Slate505)
                                Text("WiFi Messenger", fontSize = 12.sp, color = Slate100, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Package Platform", fontSize = 12.sp, color = Slate505)
                                Text("Native Android P2P", fontSize = 12.sp, color = Slate100)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("API Standard", fontSize = 12.sp, color = Slate505)
                                Text("Nearby Connections", fontSize = 12.sp, color = Slate100)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Crucial Developer Credits Section
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandPrimary.copy(alpha = 0.1f))
                                    .padding(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "DEVELOPER PROFILE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BrandSecondary,
                                        letterSpacing = 0.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Developed by Jadid Mollik",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate100
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Engineered with modern Jetpack Compose, Room DB and decentralized Google P2P frameworks.",
                                        fontSize = 11.sp,
                                        color = Slate505
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        
        // 7. Developer Attribution Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DEVELOPED BY ",
                        color = Color(0xFF475569), // slate-600
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "JADID MOLLIK",
                        color = Color(0x993B82F6), // blue-500/70
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Bottom Mock Home Indicator
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF334155)) // slate-700
                )
            }
        }
    }
}

/**
 * Chat Screen Stage showcasing local messaging history and message input.
 */
@Composable
fun ChatScreen(
    currentUserName: String,
    partnerName: String,
    messages: List<MessageEntity>,
    isPartnerTyping: Boolean,
    onTypingSignal: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit
) {
    val (parsedName, parsedAvatar, parsedStatus) = parseIdentityName(partnerName)
    var chatInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val lastSentTypingState = remember { mutableStateOf<Boolean?>(null) }

    // Send typing status signals with debounce
    LaunchedEffect(chatInput) {
        val isCurrentInputNotEmpty = chatInput.isNotEmpty()
        if (isCurrentInputNotEmpty) {
            if (lastSentTypingState.value != true) {
                lastSentTypingState.value = true
                onTypingSignal(true)
            }
            kotlinx.coroutines.delay(2000)
            if (lastSentTypingState.value != false) {
                lastSentTypingState.value = false
                onTypingSignal(false)
            }
        } else {
            if (lastSentTypingState.value != false) {
                lastSentTypingState.value = false
                onTypingSignal(false)
            }
        }
    }

    // Slide down to newest message automatically on items list size updates or partner typing status updates
    LaunchedEffect(messages.size, isPartnerTyping) {
        if (messages.isNotEmpty() || isPartnerTyping) {
            val targetIndex = if (isPartnerTyping) messages.size else messages.size - 1
            if (targetIndex >= 0) {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate900)
    ) {
        
        // Active Partner Info Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900)
                .border(width = 1.dp, color = Slate700.copy(alpha = 0.5f), shape = RoundedCornerShape(0.dp))
                .padding(vertical = 10.dp, horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val partnerPreset = AvatarPresets.getOrElse(parsedAvatar) { AvatarPresets[0] }
                    
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(partnerPreset.backgroundColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = partnerPreset.emoji,
                            fontSize = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = parsedName,
                            color = Slate100,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        if (isPartnerTyping) {
                            Text(
                                text = "typing...",
                                color = Color(0xFF10B981),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = parsedStatus,
                                color = BrandSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(BrandPrimary.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "SECURE",
                        color = BrandSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Scrollable Chat Conversations List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (messages.isEmpty() && !isPartnerTyping) {
                item {
                    Box(
                        modifier = Modifier
                            .fillParentMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            WifiIcon(
                                tint = Slate505,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Zero-Network Chat Established!",
                                color = Slate100,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Enter offline messages below to talk with $partnerName",
                                color = Slate505,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                if (messages.isNotEmpty()) {
                    item {
                        // Date Marker
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Slate800.copy(alpha = 0.5f))
                                    .border(1.dp, Slate700.copy(alpha = 0.5f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "TODAY • NEARBY LINK",
                                    color = Slate505,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            }
                        }
                    }
                    items(messages) { message ->
                        MessageBubble(message = message)
                    }
                }

                if (isPartnerTyping) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .testTag("typing_indicator")
                        ) {
                            val partnerPreset = AvatarPresets.getOrElse(parsedAvatar) { AvatarPresets[0] }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(partnerPreset.backgroundColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = partnerPreset.emoji,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            // Pulsing dots typing bubble
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Slate800)
                                    .border(width = 1.dp, color = Slate700.copy(alpha = 0.3f), shape = RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val infiniteTransition = rememberInfiniteTransition(label = "dots")
                                    val dotCount = 3
                                    for (i in 0 until dotCount) {
                                        val scale by infiniteTransition.animateFloat(
                                            initialValue = 0.4f,
                                            targetValue = 1.1f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(600, delayMillis = i * 200),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "dot-$i"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .scale(scale)
                                                .clip(CircleShape)
                                                .background(BrandSecondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sophisticated Dark Footer / Input Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900.copy(alpha = 0.8f))
                .border(width = 1.dp, color = Slate800, shape = RoundedCornerShape(0.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .navigationBarsPadding() // Protect Gesture overlay safe areas
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = { Text("Write message...", color = Slate505) },
                    maxLines = 4,
                    textStyle = TextStyle(color = Slate100, fontSize = 14.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Slate100,
                        unfocusedTextColor = Slate100,
                        focusedContainerColor = Slate800,
                        unfocusedContainerColor = Slate800,
                        focusedBorderColor = Slate700,
                        unfocusedBorderColor = Slate700
                    ),
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (chatInput.isNotBlank()) {
                            onSendMessage(chatInput.trim())
                            chatInput = ""
                        }
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                IconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) {
                            onSendMessage(chatInput.trim())
                            chatInput = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2563EB)) // Blue-600 custom accent of Sophisticated Dark
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send offline byte payload",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Message element styled nicely.
 * Sent messages appear on the right side in blue, and Received messages on the left in dark grey slate.
 */
@Composable
fun MessageBubble(message: MessageEntity) {
    val alignment = if (message.isSent) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleColor = if (message.isSent) SentBubbleColor else ReceivedBubbleColor
    val bubbleShape = if (message.isSent) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 0.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    } else {
        RoundedCornerShape(topStart = 0.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    }

    val animOffset = remember { Animatable(if (message.isSent) 40f else -40f) }
    val animAlpha = remember { Animatable(0f) }

    LaunchedEffect(key1 = message.id) {
        launch {
            animOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing)
            )
        }
        launch {
            animAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = animOffset.value
                alpha = animAlpha.value
            }
            .testTag(if (message.isSent) "sent_message_bubble" else "received_message_bubble"),
        contentAlignment = alignment
    ) {
        val bubbleModifier = if (message.isSent) {
            Modifier
                .widthIn(max = 285.dp)
                .background(Color(0xFF2563EB), bubbleShape)
                .border(width = 1.dp, color = Color(0x33FFFFFF), shape = bubbleShape)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        } else {
            Modifier
                .widthIn(max = 285.dp)
                .background(Slate800, bubbleShape)
                .border(width = 1.dp, color = Slate700.copy(alpha = 0.3f), shape = bubbleShape)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        }
        
        Box(modifier = bubbleModifier) {
            Column {
                if (!message.isSent) {
                    Text(
                        text = message.senderName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Text(
                    text = message.text,
                    color = Slate100,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatTime(message.timestamp),
                        fontSize = 9.sp,
                        color = Slate100.copy(alpha = 0.6f)
                    )
                    if (message.isSent) {
                        MessageStatusTicks(status = message.status)
                    }
                }
            }
        }
    }
}

@Composable
fun MessageStatusTicks(status: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-4).dp)
    ) {
        when (status) {
            "SENT" -> {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Sent",
                    tint = Slate100.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
            }
            "DELIVERED" -> {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Delivered",
                    tint = Slate100.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Delivered",
                    tint = Slate100.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
            }
            "READ" -> {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Read",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(13.dp)
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Read",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

// ---------------- PRIVATE HELPER DECLARATIONS ----------------

/**
 * Custom text typography color reference
 */
val Slate505 = Color(0xFF94A3B8)

private fun formatTime(timeMillis: Long): String {
    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
}

private fun getRequiredPermissionsList(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.NEARBY_WIFI_DEVICES,
            android.Manifest.permission.BLUETOOTH_SCAN,
            android.Manifest.permission.BLUETOOTH_ADVERTISE,
            android.Manifest.permission.BLUETOOTH_CONNECT
        )
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.BLUETOOTH_SCAN,
            android.Manifest.permission.BLUETOOTH_ADVERTISE,
            android.Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.BLUETOOTH,
            android.Manifest.permission.BLUETOOTH_ADMIN
        )
    }
}

private fun hasRequiredPermissions(context: Context): Boolean {
    return getRequiredPermissionsList().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

/**
 * Custom Canvas-drawn WiFi Icon to bypass missing Material Icons extended package.
 */
@Composable
fun WifiIcon(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        
        // Wifi Transmitter Dot
        drawCircle(
            color = tint,
            radius = (w * 0.08f),
            center = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.8f)
        )
        
        // Inner Wave
        drawArc(
            color = tint,
            startAngle = 220f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.45f),
            size = androidx.compose.ui.geometry.Size(w * 0.4f, h * 0.4f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (w * 0.06f), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
        
        // Outer Wave
        drawArc(
            color = tint,
            startAngle = 220f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.15f),
            size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.8f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (w * 0.06f), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}
