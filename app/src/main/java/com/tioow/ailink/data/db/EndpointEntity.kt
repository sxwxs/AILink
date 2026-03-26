package com.tioow.ailink.data.db

data class EndpointEntity(
    val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val username: String,
    val isActive: Boolean = false,
    val lastSyncTime: Long = 0L
)
