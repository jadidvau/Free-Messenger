package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val timestamp: Long,
    val isSent: Boolean,
    val senderName: String,
    val deviceName: String,
    val uuid: String = "",
    val status: String = "SENT"
)
