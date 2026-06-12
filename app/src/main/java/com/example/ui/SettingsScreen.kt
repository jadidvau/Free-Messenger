package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

data class AvatarPreset(
    val emoji: String,
    val backgroundColor: Color,
    val title: String
)

val AvatarPresets = listOf(
    AvatarPreset("💻", Color(0xFF3B82F6), "Developer"), // Blue
    AvatarPreset("🦊", Color(0xFFF97316), "Fox"),       // Orange
    AvatarPreset("🦁", Color(0xFFEAB308), "Lion"),      // Yellow
    AvatarPreset("🐼", Color(0xFF64748B), "Panda"),     // Slate
    AvatarPreset("🦄", Color(0xFFD946EF), "Unicorn"),   // Magenta
    AvatarPreset("🚀", Color(0xFF06B6D4), "Rocket"),    // Cyan
    AvatarPreset("🪐", Color(0xFF8B5CF6), "Saturn"),    // Violet
    AvatarPreset("🕶️", Color(0xFF475569), "Secret Agent"), // Dark Grey
    AvatarPreset("⚡", Color(0xFFF59E0B), "Electro"),   // Yellowish Orange
    AvatarPreset("🍉", Color(0xFF10B981), "Melon")     // Emerald Green
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentUserName: String,
    currentStatusMessage: String,
    currentAvatarIndex: Int,
    onBack: () -> Unit,
    onSaveProfile: (username: String, statusMessage: String, avatarIndex: Int) -> Unit,
    onClearChat: () -> Unit,
    onDisconnect: () -> Unit,
    isConnected: Boolean
) {
    var usernameInput by remember { mutableStateOf(currentUserName) }
    var statusInput by remember { mutableStateOf(currentStatusMessage) }
    var selectedAvatarIndex by remember { mutableStateOf(currentAvatarIndex) }
    
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate900)
    ) {
        // Sophisticated Dark Settings Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900)
                .padding(top = 16.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp).testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Slate100
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Settings",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Quick Save button
                Button(
                    onClick = {
                        if (usernameInput.isNotBlank()) {
                            onSaveProfile(usernameInput, statusInput, selectedAvatarIndex)
                            onBack()
                            Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Username cannot be empty!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    shape = RoundedCornerShape(100.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("settings_save_button")
                ) {
                    Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Settings Content Scrollable View
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Section 1: User Profile Customizer CARD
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
                            text = "USER PROFILE CUSTOMIZATION",
                            color = BrandSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Selected Avatar Indicator & Status Preview
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Slate900)
                                .padding(12.dp)
                        ) {
                            val preset = AvatarPresets.getOrElse(selectedAvatarIndex) { AvatarPresets[0] }
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(preset.backgroundColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.emoji,
                                    fontSize = 32.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = usernameInput.ifBlank { "Choose Name" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = Slate100
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = statusInput.ifBlank { "No status message set" },
                                    fontSize = 13.sp,
                                    color = Slate500
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Avatar Picker Horizon Row
                        Text(
                            text = "Choose Profile Avatar",
                            fontSize = 13.sp,
                            color = Slate100,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(AvatarPresets) { index, preset ->
                                val isSelected = index == selectedAvatarIndex
                                val borderModifier = if (isSelected) {
                                    Modifier.border(2.dp, BrandSecondary, CircleShape)
                                } else Modifier

                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(preset.backgroundColor)
                                        .then(borderModifier)
                                        .clickable { selectedAvatarIndex = index }
                                        .testTag("avatar_option_$index"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(preset.emoji, fontSize = 22.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Nickname Input Box
                        Text(
                            text = "Display Name",
                            fontSize = 13.sp,
                            color = Slate100,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            placeholder = { Text("Enter username...", color = Slate500) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Slate100,
                                unfocusedTextColor = Slate100,
                                focusedBorderColor = BrandSecondary,
                                unfocusedBorderColor = Slate700,
                                focusedContainerColor = Slate900,
                                unfocusedContainerColor = Slate900
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("username_input_settings")
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Status message Input Box
                        Text(
                            text = "Status Message",
                            fontSize = 13.sp,
                            color = Slate100,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = statusInput,
                            onValueChange = { statusInput = it },
                            placeholder = { Text("E.g., Camping without internet! ⛺", color = Slate500) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Slate100,
                                unfocusedTextColor = Slate100,
                                focusedBorderColor = BrandSecondary,
                                unfocusedBorderColor = Slate700,
                                focusedContainerColor = Slate900,
                                unfocusedContainerColor = Slate900
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("status_input_settings")
                        )
                    }
                }
            }

            // Section 2: Manage Local Storage & Connections CARD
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
                            text = "DATA & CONNECTION MANAGEMENT",
                            color = BrandSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Clear Chat History Option Button
                        Button(
                            onClick = {
                                onClearChat()
                                Toast.makeText(context, "Local chat database cleared!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Slate700),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("clear_history_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Icon",
                                tint = Color(0xFFEF4444)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Chat Database History", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Reset / Terminate Connection Info Button
                        Button(
                            onClick = {
                                onDisconnect()
                                Toast.makeText(context, "Network Link Reset successful!", Toast.LENGTH_SHORT).show()
                            },
                            enabled = isConnected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0x33EF4444),
                                disabledContainerColor = Slate900.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("disconnect_link_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Disconnect Node",
                                tint = if (isConnected) Color(0xFFEF4444) else Slate500
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Disconnect Active P2P Session", 
                                color = if (isConnected) Color(0xFFEF4444) else Slate500,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Section 3: About Application Screen CARD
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
                            text = "ABOUT SYSTEM",
                            color = BrandSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Application Name", fontSize = 13.sp, color = Slate500)
                                Text("WiFi Messenger", fontSize = 13.sp, color = Slate100, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Version", fontSize = 13.sp, color = Slate500)
                                Text("v1.2.0-mesh", fontSize = 13.sp, color = Slate100)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Architecture", fontSize = 13.sp, color = Slate500)
                                Text("Reactive M3 Engine", fontSize = 13.sp, color = Slate100)
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = Slate700, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(10.dp))

                            // Crucial Developer Credits Section
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandPrimary.copy(alpha = 0.1f))
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "DEVELOPER PROFILE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BrandSecondary,
                                        letterSpacing = 0.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Developed by Jadid Mollik",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "WiFi Messenger is fully decentralized, running native Wi-Fi/Bluetooth peer networks over Nearby Connections API. Engineered with precision by Jadid Mollik.",
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom brand label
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
                            color = Color(0xFF475569),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "JADID MOLLIK",
                            color = Color(0x993B82F6),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF334155))
                    )
                }
            }
        }
    }
}
