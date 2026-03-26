package com.tioow.ailink.data.api

// OpenAI Chat Completions format
data class OpenAIChatRequest(
    val model: String,
    val messages: List<OpenAIChatMessage>,
    val stream: Boolean = true,
    val max_tokens: Int? = null
)

data class OpenAIChatMessage(
    val role: String,
    val content: String
)

data class OpenAIChatResponse(
    val id: String = "",
    val `object`: String = "",
    val choices: List<OpenAIChoice> = emptyList()
)

data class OpenAIChoice(
    val index: Int = 0,
    val message: OpenAIChatMessage? = null,
    val delta: OpenAIDelta? = null,
    val finish_reason: String? = null
)

data class OpenAIDelta(
    val role: String? = null,
    val content: String? = null
)

// OpenAI Responses API format
data class OpenAIResponsesRequest(
    val model: String,
    val input: List<OpenAIResponsesInput>,
    val stream: Boolean = true
)

data class OpenAIResponsesInput(
    val role: String,
    val content: String
)

// Anthropic Messages format
data class AnthropicMessagesRequest(
    val model: String,
    val messages: List<AnthropicMessage>,
    val max_tokens: Int = 4096,
    val stream: Boolean = true
)

data class AnthropicMessage(
    val role: String,
    val content: String
)

data class AnthropicMessagesResponse(
    val id: String = "",
    val type: String = "",
    val role: String = "",
    val content: List<AnthropicContentBlock> = emptyList(),
    val stop_reason: String? = null
)

data class AnthropicContentBlock(
    val type: String = "",
    val text: String = ""
)
