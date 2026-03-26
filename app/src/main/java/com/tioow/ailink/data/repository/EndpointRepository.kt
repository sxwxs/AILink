package com.tioow.ailink.data.repository

import com.tioow.ailink.data.api.ApiClient
import com.tioow.ailink.data.api.ModelData
import com.tioow.ailink.data.db.*
import com.tioow.ailink.data.secure.SecureCredentialStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow

class EndpointRepository(
    private val endpointDao: EndpointDao,
    private val cachedModelDao: CachedModelDao,
    private val credentialStore: SecureCredentialStore
) {
    private val gson = Gson()

    val allEndpoints: Flow<List<EndpointEntity>> = endpointDao.getAllEndpoints()
    val activeEndpoint: Flow<EndpointEntity?> = endpointDao.getActiveEndpoint()

    suspend fun addEndpoint(name: String, baseUrl: String, username: String, password: String): Long {
        val entity = EndpointEntity(name = name, baseUrl = baseUrl, username = username)
        val id = endpointDao.insert(entity)
        credentialStore.savePassword(id, password)
        return id
    }

    suspend fun updateEndpoint(endpoint: EndpointEntity, password: String?) {
        endpointDao.update(endpoint)
        if (password != null) {
            credentialStore.savePassword(endpoint.id, password)
        }
    }

    suspend fun deleteEndpoint(endpoint: EndpointEntity) {
        endpointDao.delete(endpoint)
        credentialStore.deletePassword(endpoint.id)
    }

    suspend fun setActive(id: Long) {
        endpointDao.setActive(id)
    }

    suspend fun getEndpointById(id: Long): EndpointEntity? = endpointDao.getEndpointById(id)

    fun getPassword(endpointId: Long): String? = credentialStore.getPassword(endpointId)

    fun getModelsForEndpoint(endpointId: Long): Flow<List<CachedModelEntity>> =
        cachedModelDao.getModelsForEndpoint(endpointId)

    suspend fun getModelsForEndpointOnce(endpointId: Long): List<CachedModelEntity> =
        cachedModelDao.getModelsForEndpointOnce(endpointId)

    suspend fun refreshModels(endpoint: EndpointEntity): Result<Int> {
        val password = credentialStore.getPassword(endpoint.id) ?: return Result.failure(Exception("No password found"))
        val client = ApiClient(endpoint.baseUrl, endpoint.username, password)
        val result = client.fetchModels()
        return result.map { response ->
            val entities = response.data.map { it.toEntity(endpoint.id) }
            cachedModelDao.replaceModelsForEndpoint(endpoint.id, entities)
            endpointDao.updateSyncTime(endpoint.id, System.currentTimeMillis())
            entities.size
        }
    }

    suspend fun clearAllModelCache() {
        cachedModelDao.deleteAll()
    }

    private fun ModelData.toEntity(endpointId: Long): CachedModelEntity {
        return CachedModelEntity(
            endpointId = endpointId,
            modelId = id,
            name = (name ?: id).ifEmpty { id },
            vendor = vendor ?: "",
            contextWindow = capabilities?.limits?.max_context_window_tokens ?: 0,
            maxOutputTokens = capabilities?.limits?.max_output_tokens ?: 0,
            supportsVision = capabilities?.supports?.vision ?: false,
            supportsStreaming = capabilities?.supports?.streaming ?: false,
            supportsToolCalls = capabilities?.supports?.tool_calls ?: false,
            supportedEndpoints = (supported_endpoints ?: emptyList()).joinToString(","),
            family = capabilities?.family ?: "",
            type = capabilities?.type ?: "chat",
            rawJson = gson.toJson(this)
        )
    }
}
