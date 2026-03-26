package com.tioow.ailink.data.api

import com.google.gson.JsonObject

data class ModelsResponse(
    val data: List<ModelData>
)

data class ModelData(
    val id: String,
    val name: String? = "",
    val vendor: String? = "",
    val version: String? = "",
    val `object`: String? = "model",
    val preview: Boolean = false,
    val supported_endpoints: List<String>? = emptyList(),
    val model_picker_enabled: Boolean = true,
    val model_picker_category: String? = "",
    val capabilities: ModelCapabilities? = null,
    val policy: JsonObject? = null
)

data class ModelCapabilities(
    val family: String = "",
    val type: String = "chat",
    val tokenizer: String = "",
    val `object`: String = "",
    val limits: ModelLimits? = null,
    val supports: ModelSupports? = null
)

data class ModelLimits(
    val max_context_window_tokens: Int = 0,
    val max_output_tokens: Int = 0,
    val max_non_streaming_output_tokens: Int = 0,
    val max_prompt_tokens: Int = 0
)

data class ModelSupports(
    val streaming: Boolean = false,
    val vision: Boolean = false,
    val tool_calls: Boolean = false,
    val structured_outputs: Boolean = false,
    val parallel_tool_calls: Boolean = false,
    val adaptive_thinking: Boolean = false,
    val reasoning_effort: List<String> = emptyList()
)
