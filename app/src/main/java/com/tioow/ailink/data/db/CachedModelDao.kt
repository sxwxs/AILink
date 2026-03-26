package com.tioow.ailink.data.db

import android.content.ContentValues
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class CachedModelDao(private val dbHelper: AppDatabaseHelper) {

    fun getModelsForEndpoint(endpointId: Long): Flow<List<CachedModelEntity>> {
        return DbChangeNotifier.modelsChanged
            .onStart { emit(endpointId) }
            .map { queryModelsForEndpoint(endpointId) }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getModelsForEndpointOnce(endpointId: Long): List<CachedModelEntity> =
        withContext(Dispatchers.IO) { queryModelsForEndpoint(endpointId) }

    suspend fun getModel(endpointId: Long, modelId: String): CachedModelEntity? = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "cached_models", null,
            "endpointId = ? AND modelId = ?",
            arrayOf(endpointId.toString(), modelId),
            null, null, null, "1"
        )
        cursor.use { if (it.moveToFirst()) it.toModelEntity() else null }
    }

    suspend fun insertAll(models: List<CachedModelEntity>) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            for (model in models) {
                val values = model.toContentValues()
                db.insert("cached_models", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun deleteModelsForEndpoint(endpointId: Long) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete("cached_models", "endpointId = ?", arrayOf(endpointId.toString()))
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete("cached_models", null, null)
        DbChangeNotifier.notifyModelsChanged(-1)
    }

    suspend fun replaceModelsForEndpoint(endpointId: Long, models: List<CachedModelEntity>) =
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                db.delete("cached_models", "endpointId = ?", arrayOf(endpointId.toString()))
                for (model in models) {
                    db.insert("cached_models", null, model.toContentValues())
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            DbChangeNotifier.notifyModelsChanged(endpointId)
        }

    private fun queryModelsForEndpoint(endpointId: Long): List<CachedModelEntity> {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "cached_models", null,
            "endpointId = ?", arrayOf(endpointId.toString()),
            null, null, "name ASC"
        )
        return cursor.use { it.toModelList() }
    }

    private fun CachedModelEntity.toContentValues(): ContentValues {
        return ContentValues().apply {
            put("endpointId", endpointId)
            put("modelId", modelId)
            put("name", name)
            put("vendor", vendor)
            put("contextWindow", contextWindow)
            put("maxOutputTokens", maxOutputTokens)
            put("supportsVision", if (supportsVision) 1 else 0)
            put("supportsStreaming", if (supportsStreaming) 1 else 0)
            put("supportsToolCalls", if (supportsToolCalls) 1 else 0)
            put("supportedEndpoints", supportedEndpoints)
            put("family", family)
            put("type", type)
            put("rawJson", rawJson)
        }
    }

    private fun Cursor.toModelEntity(): CachedModelEntity {
        return CachedModelEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            endpointId = getLong(getColumnIndexOrThrow("endpointId")),
            modelId = getString(getColumnIndexOrThrow("modelId")),
            name = getString(getColumnIndexOrThrow("name")),
            vendor = getString(getColumnIndexOrThrow("vendor")),
            contextWindow = getInt(getColumnIndexOrThrow("contextWindow")),
            maxOutputTokens = getInt(getColumnIndexOrThrow("maxOutputTokens")),
            supportsVision = getInt(getColumnIndexOrThrow("supportsVision")) == 1,
            supportsStreaming = getInt(getColumnIndexOrThrow("supportsStreaming")) == 1,
            supportsToolCalls = getInt(getColumnIndexOrThrow("supportsToolCalls")) == 1,
            supportedEndpoints = getString(getColumnIndexOrThrow("supportedEndpoints")),
            family = getString(getColumnIndexOrThrow("family")),
            type = getString(getColumnIndexOrThrow("type")),
            rawJson = getString(getColumnIndexOrThrow("rawJson"))
        )
    }

    private fun Cursor.toModelList(): List<CachedModelEntity> {
        val list = mutableListOf<CachedModelEntity>()
        while (moveToNext()) {
            list.add(toModelEntity())
        }
        return list
    }
}
