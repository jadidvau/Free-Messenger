package com.example.data

import kotlinx.coroutines.flow.Flow

class MessageRepository(private val messageDao: MessageDao) {
    val allMessages: Flow<List<MessageEntity>> = messageDao.getAllMessages()

    suspend fun insert(message: MessageEntity) {
        messageDao.insertMessage(message)
    }

    suspend fun updateStatus(uuid: String, status: String) {
        messageDao.updateMessageStatus(uuid, status)
    }

    suspend fun clear() {
        messageDao.clearAllMessages()
    }
}
