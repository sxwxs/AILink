package com.tioow.ailink.data.api

import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

enum class ApiFormat {
    OPENAI_CHAT_COMPLETIONS,
    OPENAI_RESPONSES,
    ANTHROPIC_MESSAGES
}

class ApiClient(
    private val baseUrl: String,
    private val username: String,
    private val password: String,
    private val timeoutSeconds: Int = 60
) {
    private val gson = Gson()
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
        .readTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
        .writeTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
        .build()

    private val authHeader: String
        get() {
            val credentials = "$username:$password"
            val encoded = Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
            return "Basic $encoded"
        }

    private val normalizedBaseUrl: String
        get() = baseUrl.trimEnd('/')

    suspend fun fetchModels(): Result<ModelsResponse> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$normalizedBaseUrl/v1/models/full/")
                .addHeader("Authorization", authHeader)
                .get()
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${response.code}: ${response.message}"))
            }
            val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
            val parsed = gson.fromJson(body, ModelsResponse::class.java)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sendMessageStreaming(
        messages: List<Pair<String, String>>,
        modelId: String,
        apiFormat: ApiFormat,
        maxTokens: Int = 4096
    ): Flow<String> = callbackFlow {
        try {
            val (url, jsonBody) = when (apiFormat) {
                ApiFormat.OPENAI_CHAT_COMPLETIONS -> {
                    val req = OpenAIChatRequest(
                        model = modelId,
                        messages = messages.map { OpenAIChatMessage(it.first, it.second) },
                        stream = true,
                        max_tokens = maxTokens
                    )
                    "$normalizedBaseUrl/v1/chat/completions" to gson.toJson(req)
                }
                ApiFormat.OPENAI_RESPONSES -> {
                    val req = OpenAIResponsesRequest(
                        model = modelId,
                        input = messages.map { OpenAIResponsesInput(it.first, it.second) },
                        stream = true
                    )
                    "$normalizedBaseUrl/v1/responses" to gson.toJson(req)
                }
                ApiFormat.ANTHROPIC_MESSAGES -> {
                    val req = AnthropicMessagesRequest(
                        model = modelId,
                        messages = messages.map { AnthropicMessage(it.first, it.second) },
                        max_tokens = maxTokens,
                        stream = true
                    )
                    "$normalizedBaseUrl/v1/messages" to gson.toJson(req)
                }
            }

            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", authHeader)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "text/event-stream")
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
                .build()

            val response = withContext(Dispatchers.IO) { client.newCall(request).execute() }

            if (!response.isSuccessful) {
                val errorBody = withContext(Dispatchers.IO) { response.body?.string() ?: "" }
                throw Exception("HTTP ${response.code}: ${response.message}\n$errorBody")
            }

            val inputStream = response.body?.byteStream()
                ?: throw Exception("Empty response body")

            val reader = BufferedReader(InputStreamReader(inputStream))

            withContext(Dispatchers.IO) {
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val data = line ?: continue
                    if (!data.startsWith("data: ")) continue
                    val payload = data.removePrefix("data: ").trim()
                    if (payload == "[DONE]") break

                    val text = extractStreamText(payload, apiFormat)
                    if (text != null && text.isNotEmpty()) {
                        trySend(text)
                    }
                }
            }

            channel.close()
        } catch (e: Exception) {
            close(e)
        }

        awaitClose { }
    }

    suspend fun sendMessageNonStreaming(
        messages: List<Pair<String, String>>,
        modelId: String,
        apiFormat: ApiFormat,
        maxTokens: Int = 4096
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val (url, jsonBody) = when (apiFormat) {
                ApiFormat.OPENAI_CHAT_COMPLETIONS -> {
                    val req = OpenAIChatRequest(
                        model = modelId,
                        messages = messages.map { OpenAIChatMessage(it.first, it.second) },
                        stream = false,
                        max_tokens = maxTokens
                    )
                    "$normalizedBaseUrl/v1/chat/completions" to gson.toJson(req)
                }
                ApiFormat.OPENAI_RESPONSES -> {
                    val req = OpenAIResponsesRequest(
                        model = modelId,
                        input = messages.map { OpenAIResponsesInput(it.first, it.second) },
                        stream = false
                    )
                    "$normalizedBaseUrl/v1/responses" to gson.toJson(req)
                }
                ApiFormat.ANTHROPIC_MESSAGES -> {
                    val req = AnthropicMessagesRequest(
                        model = modelId,
                        messages = messages.map { AnthropicMessage(it.first, it.second) },
                        max_tokens = maxTokens,
                        stream = false
                    )
                    "$normalizedBaseUrl/v1/messages" to gson.toJson(req)
                }
            }

            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", authHeader)
                .addHeader("Content-Type", "application/json")
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: ""
                return@withContext Result.failure(Exception("HTTP ${response.code}: ${response.message}\n$errorBody"))
            }

            val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
            val text = extractNonStreamText(body, apiFormat)
            Result.success(text ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractStreamText(payload: String, apiFormat: ApiFormat): String? {
        return try {
            val json = JsonParser.parseString(payload).asJsonObject
            when (apiFormat) {
                ApiFormat.OPENAI_CHAT_COMPLETIONS -> {
                    json.getAsJsonArray("choices")
                        ?.get(0)?.asJsonObject
                        ?.getAsJsonObject("delta")
                        ?.get("content")?.asString
                }
                ApiFormat.OPENAI_RESPONSES -> {
                    // Responses API streams differently - handle output_text.delta
                    val type = json.get("type")?.asString
                    when (type) {
                        "response.output_text.delta" -> json.get("delta")?.asString
                        else -> null
                    }
                }
                ApiFormat.ANTHROPIC_MESSAGES -> {
                    val type = json.get("type")?.asString
                    when (type) {
                        "content_block_delta" -> {
                            json.getAsJsonObject("delta")?.get("text")?.asString
                        }
                        else -> null
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun extractNonStreamText(body: String, apiFormat: ApiFormat): String? {
        return try {
            val json = JsonParser.parseString(body).asJsonObject
            when (apiFormat) {
                ApiFormat.OPENAI_CHAT_COMPLETIONS -> {
                    json.getAsJsonArray("choices")
                        ?.get(0)?.asJsonObject
                        ?.getAsJsonObject("message")
                        ?.get("content")?.asString
                }
                ApiFormat.OPENAI_RESPONSES -> {
                    val output = json.getAsJsonArray("output")
                    output?.firstOrNull()?.asJsonObject
                        ?.getAsJsonArray("content")
                        ?.firstOrNull()?.asJsonObject
                        ?.get("text")?.asString
                }
                ApiFormat.ANTHROPIC_MESSAGES -> {
                    json.getAsJsonArray("content")
                        ?.firstOrNull()?.asJsonObject
                        ?.get("text")?.asString
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        fun detectApiFormat(supportedEndpoints: List<String>): ApiFormat {
            return when {
                supportedEndpoints.any { it.contains("/v1/messages") } -> ApiFormat.ANTHROPIC_MESSAGES
                supportedEndpoints.any { it.contains("/v1/responses") } -> ApiFormat.OPENAI_RESPONSES
                else -> ApiFormat.OPENAI_CHAT_COMPLETIONS
            }
        }

        fun detectApiFormatFromString(endpoints: String): ApiFormat {
            return detectApiFormat(endpoints.split(",").map { it.trim() })
        }
    }
}
