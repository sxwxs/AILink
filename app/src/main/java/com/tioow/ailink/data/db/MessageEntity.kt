package com.tioow.ailink.data.db

import java.util.UUID

data class MessageEntity(
    val id: String = UUID.randomUUID().toString(),
    val chatId: String,
    val role: String,
    val content: String,
    val modelId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
