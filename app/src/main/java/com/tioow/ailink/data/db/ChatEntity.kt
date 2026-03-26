package com.tioow.ailink.data.db

import java.util.UUID

data class ChatEntity(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Chat",
    val endpointId: Long? = null,
    val modelId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val forkedFromChatId: String? = null
)
