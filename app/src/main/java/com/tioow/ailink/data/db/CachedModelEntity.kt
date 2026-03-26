package com.tioow.ailink.data.db

data class CachedModelEntity(
    val id: Long = 0,
    val endpointId: Long,
    val modelId: String,
    val name: String,
    val vendor: String = "",
    val contextWindow: Int = 0,
    val maxOutputTokens: Int = 0,
    val supportsVision: Boolean = false,
    val supportsStreaming: Boolean = false,
    val supportsToolCalls: Boolean = false,
    val supportedEndpoints: String = "",
    val family: String = "",
    val type: String = "chat",
    val rawJson: String = ""
)
