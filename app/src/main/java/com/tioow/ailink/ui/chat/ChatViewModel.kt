package com.tioow.ailink.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tioow.ailink.data.api.ApiClient
import com.tioow.ailink.data.db.CachedModelEntity
import com.tioow.ailink.data.db.EndpointEntity
import com.tioow.ailink.data.db.MessageEntity
import com.tioow.ailink.data.repository.ChatRepository
import com.tioow.ailink.data.repository.EndpointRepository
import com.tioow.ailink.data.secure.SecureCredentialStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ChatUiState(
    val chatId: String? = null,
    val messages: List<MessageEntity> = emptyList(),
    val models: List<CachedModelEntity> = emptyList(),
    val selectedModelId: String = "",
    val activeEndpoint: EndpointEntity? = null,
    val isGenerating: Boolean = false,
    val streamingContent: String = "",
    val error: String? = null
)

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val endpointRepository: EndpointRepository,
    private val credentialStore: SecureCredentialStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState

    private var messagesJob: Job? = null
    private var streamingJob: Job? = null

    init {
        viewModelScope.launch {
            endpointRepository.activeEndpoint.collect { endpoint ->
                _uiState.update { it.copy(activeEndpoint = endpoint) }
                if (endpoint != null) {
                    loadModelsForEndpoint(endpoint.id)
                } else {
                    _uiState.update { it.copy(models = emptyList()) }
                }
            }
        }
    }

    private fun loadModelsForEndpoint(endpointId: Long) {
        viewModelScope.launch {
            endpointRepository.getModelsForEndpoint(endpointId).collect { models ->
                _uiState.update { state ->
                    val selectedModel = if (state.selectedModelId.isEmpty() && models.isNotEmpty()) {
                        models.first().modelId
                    } else {
                        state.selectedModelId
                    }
                    state.copy(models = models, selectedModelId = selectedModel)
                }
            }
        }
    }

    fun selectModel(modelId: String) {
        _uiState.update { it.copy(selectedModelId = modelId) }
        // Update chat entity with new model if we have an active chat
        val chatId = _uiState.value.chatId
        if (chatId != null) {
            viewModelScope.launch {
                val chat = chatRepository.getChatById(chatId)
                if (chat != null) {
                    chatRepository.updateChat(chat.copy(modelId = modelId))
                }
            }
        }
    }

    fun loadChat(chatId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            val chat = chatRepository.getChatById(chatId)
            if (chat != null) {
                _uiState.update {
                    it.copy(
                        chatId = chatId,
                        selectedModelId = chat.modelId.ifEmpty { it.selectedModelId }
                    )
                }
                // Load endpoint for this chat if different
                if (chat.endpointId != null) {
                    val endpoint = endpointRepository.getEndpointById(chat.endpointId)
                    if (endpoint != null && endpoint.id != _uiState.value.activeEndpoint?.id) {
                        endpointRepository.setActive(endpoint.id)
                    }
                }
            }
            chatRepository.getMessages(chatId).collect { messages ->
                _uiState.update { it.copy(messages = messages) }
            }
        }
    }

    fun startNewChat() {
        messagesJob?.cancel()
        _uiState.update {
            it.copy(chatId = null, messages = emptyList(), streamingContent = "", error = null)
        }
    }

    fun sendMessage(content: String) {
        val state = _uiState.value
        val endpoint = state.activeEndpoint ?: run {
            _uiState.update { it.copy(error = "No active endpoint. Please configure one in Endpoints.") }
            return
        }
        val modelId = state.selectedModelId.ifEmpty {
            _uiState.update { it.copy(error = "No model selected.") }
            return
        }

        viewModelScope.launch {
            // Create chat if needed
            val chatId = state.chatId ?: run {
                val chat = chatRepository.createChat(endpoint.id, modelId)
                _uiState.update { it.copy(chatId = chat.id) }
                // Start observing messages
                loadChat(chat.id)
                chat.id
            }

            // Add user message
            chatRepository.addMessage(chatId, "user", content, modelId)

            // Prepare messages for API
            val allMessages = chatRepository.getMessagesOnce(chatId)
            val messagePairs = allMessages.map { it.role to it.content }

            // Find model info for API format detection
            val model = state.models.find { it.modelId == modelId }
            val apiFormat = if (model != null) {
                chatRepository.getApiFormat(model.supportedEndpoints)
            } else {
                com.tioow.ailink.data.api.ApiFormat.OPENAI_CHAT_COMPLETIONS
            }

            val timeout = credentialStore.getTimeout()
            val apiClient = chatRepository.createApiClient(endpoint, timeout) ?: run {
                _uiState.update { it.copy(error = "Cannot create API client. Check credentials.") }
                return@launch
            }

            _uiState.update { it.copy(isGenerating = true, streamingContent = "", error = null) }

            // Create placeholder assistant message
            val assistantMsg = chatRepository.addMessage(chatId, "assistant", "", modelId)
            var fullContent = ""

            streamingJob = launch {
                try {
                    apiClient.sendMessageStreaming(messagePairs, modelId, apiFormat).collect { chunk ->
                        fullContent += chunk
                        _uiState.update { it.copy(streamingContent = fullContent) }
                    }
                    // Finalize message
                    chatRepository.updateMessage(assistantMsg.copy(content = fullContent))
                    _uiState.update { it.copy(isGenerating = false, streamingContent = "") }
                } catch (e: Exception) {
                    // If streaming failed, try non-streaming
                    if (fullContent.isEmpty()) {
                        try {
                            val result = apiClient.sendMessageNonStreaming(messagePairs, modelId, apiFormat)
                            result.onSuccess { text ->
                                chatRepository.updateMessage(assistantMsg.copy(content = text))
                            }.onFailure { err ->
                                chatRepository.updateMessage(assistantMsg.copy(content = "Error: ${err.message}"))
                                _uiState.update { it.copy(error = err.message) }
                            }
                        } catch (e2: Exception) {
                            chatRepository.updateMessage(assistantMsg.copy(content = "Error: ${e2.message}"))
                            _uiState.update { it.copy(error = e2.message) }
                        }
                    } else {
                        // Partial content received before error - save what we have
                        chatRepository.updateMessage(assistantMsg.copy(content = fullContent))
                    }
                    _uiState.update { it.copy(isGenerating = false, streamingContent = "") }
                }
            }
        }
    }

    fun stopGenerating() {
        streamingJob?.cancel()
        _uiState.update { it.copy(isGenerating = false, streamingContent = "") }
    }

    fun clearError() { _uiState.update { it.copy(error = null) } }

    class Factory(
        private val chatRepository: ChatRepository,
        private val endpointRepository: EndpointRepository,
        private val credentialStore: SecureCredentialStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(chatRepository, endpointRepository, credentialStore) as T
        }
    }
}
