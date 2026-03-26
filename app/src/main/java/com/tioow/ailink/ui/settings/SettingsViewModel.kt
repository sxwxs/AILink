package com.tioow.ailink.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tioow.ailink.data.repository.EndpointRepository
import com.tioow.ailink.data.secure.SecureCredentialStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val endpointRepository: EndpointRepository,
    private val credentialStore: SecureCredentialStore
) : ViewModel() {

    private val _timeout = MutableStateFlow(credentialStore.getTimeout())
    val timeout: StateFlow<Int> = _timeout

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun setTimeout(seconds: Int) {
        credentialStore.saveTimeout(seconds)
        _timeout.value = seconds
    }

    fun clearModelCache() {
        viewModelScope.launch {
            endpointRepository.clearAllModelCache()
            _message.value = "Model cache cleared"
        }
    }

    fun clearMessage() { _message.value = null }

    class Factory(
        private val endpointRepository: EndpointRepository,
        private val credentialStore: SecureCredentialStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(endpointRepository, credentialStore) as T
        }
    }
}
