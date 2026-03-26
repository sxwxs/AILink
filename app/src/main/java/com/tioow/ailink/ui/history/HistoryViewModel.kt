package com.tioow.ailink.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tioow.ailink.data.db.ChatEntity
import com.tioow.ailink.data.db.MessageEntity
import com.tioow.ailink.data.repository.ChatRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class HistoryViewModel(private val repository: ChatRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _searchInMessages = MutableStateFlow(false)
    val searchInMessages: StateFlow<Boolean> = _searchInMessages

    private val _messageSearchResults = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messageSearchResults: StateFlow<List<MessageEntity>> = _messageSearchResults

    val chats: StateFlow<List<ChatEntity>> = _searchQuery.flatMapLatest { query ->
        if (query.isBlank()) repository.allChats
        else repository.searchChats(query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotBlank() && _searchInMessages.value) {
            searchInMessagesContent(query)
        }
    }

    fun toggleSearchInMessages(enabled: Boolean) {
        _searchInMessages.value = enabled
        if (enabled && _searchQuery.value.isNotBlank()) {
            searchInMessagesContent(_searchQuery.value)
        }
    }

    private fun searchInMessagesContent(query: String) {
        viewModelScope.launch {
            _messageSearchResults.value = repository.searchMessages(query)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
        }
    }

    fun forkChat(chatId: String, onForked: (String) -> Unit) {
        viewModelScope.launch {
            val newChat = repository.forkChat(chatId)
            if (newChat != null) {
                onForked(newChat.id)
            }
        }
    }

    class Factory(private val repository: ChatRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository) as T
        }
    }
}
