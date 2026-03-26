package com.tioow.ailink.ui.endpoint

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tioow.ailink.data.db.CachedModelEntity
import com.tioow.ailink.data.db.EndpointEntity
import com.tioow.ailink.data.repository.EndpointRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ModelSortOption { NAME, CONTEXT_WINDOW, FAMILY }

class EndpointViewModel(private val repository: EndpointRepository) : ViewModel() {

    val endpoints: StateFlow<List<EndpointEntity>> = repository.allEndpoints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeEndpoint: StateFlow<EndpointEntity?> = repository.activeEndpoint
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _models = MutableStateFlow<List<CachedModelEntity>>(emptyList())
    val models: StateFlow<List<CachedModelEntity>> = _models

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _modelSearchQuery = MutableStateFlow("")
    val modelSearchQuery: StateFlow<String> = _modelSearchQuery

    private val _modelSortOption = MutableStateFlow(ModelSortOption.NAME)
    val modelSortOption: StateFlow<ModelSortOption> = _modelSortOption

    val filteredModels: StateFlow<List<CachedModelEntity>> = combine(
        _models, _modelSearchQuery, _modelSortOption
    ) { models, query, sort ->
        var filtered = if (query.isBlank()) models
        else models.filter {
            it.name.contains(query, ignoreCase = true) ||
                    it.modelId.contains(query, ignoreCase = true) ||
                    it.vendor.contains(query, ignoreCase = true)
        }
        filtered = when (sort) {
            ModelSortOption.NAME -> filtered.sortedBy { it.name.lowercase() }
            ModelSortOption.CONTEXT_WINDOW -> filtered.sortedByDescending { it.contextWindow }
            ModelSortOption.FAMILY -> filtered.sortedBy { it.family.lowercase() }
        }
        filtered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setModelSearchQuery(query: String) { _modelSearchQuery.value = query }
    fun setModelSortOption(option: ModelSortOption) { _modelSortOption.value = option }

    fun loadModelsForEndpoint(endpointId: Long) {
        viewModelScope.launch {
            repository.getModelsForEndpoint(endpointId).collect { _models.value = it }
        }
    }

    fun addEndpoint(name: String, baseUrl: String, username: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val id = repository.addEndpoint(name, baseUrl, username, password)
                val endpoint = repository.getEndpointById(id)
                if (endpoint != null) {
                    val result = repository.refreshModels(endpoint)
                    result.onFailure { _error.value = "Added endpoint but failed to fetch models: ${it.message}" }
                }
            } catch (e: Exception) {
                _error.value = e.message
            }
            _isLoading.value = false
        }
    }

    fun updateEndpoint(endpoint: EndpointEntity, password: String?) {
        viewModelScope.launch {
            try {
                repository.updateEndpoint(endpoint, password)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun deleteEndpoint(endpoint: EndpointEntity) {
        viewModelScope.launch {
            try {
                repository.deleteEndpoint(endpoint)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun setActive(id: Long) {
        viewModelScope.launch {
            repository.setActive(id)
        }
    }

    fun refreshModels(endpoint: EndpointEntity) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val result = repository.refreshModels(endpoint)
            result.onFailure { _error.value = "Failed to refresh models: ${it.message}" }
            _isLoading.value = false
        }
    }

    fun getPassword(endpointId: Long): String? = repository.getPassword(endpointId)

    fun clearError() { _error.value = null }

    class Factory(private val repository: EndpointRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EndpointViewModel(repository) as T
        }
    }
}
