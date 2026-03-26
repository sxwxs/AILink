package com.tioow.ailink.data.db

import android.content.ContentValues
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class EndpointDao(private val dbHelper: AppDatabaseHelper) {

    fun getAllEndpoints(): Flow<List<EndpointEntity>> {
        return DbChangeNotifier.endpointsChanged
            .onStart { emit(Unit) }
            .map { queryAllEndpoints() }
            .flowOn(Dispatchers.IO)
    }

    fun getActiveEndpoint(): Flow<EndpointEntity?> {
        return DbChangeNotifier.endpointsChanged
            .onStart { emit(Unit) }
            .map { queryActiveEndpoint() }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getActiveEndpointOnce(): EndpointEntity? = withContext(Dispatchers.IO) {
        queryActiveEndpoint()
    }

    suspend fun getEndpointById(id: Long): EndpointEntity? = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cursor = db.query("endpoints", null, "id = ?", arrayOf(id.toString()), null, null, null)
        cursor.use {
            if (it.moveToFirst()) it.toEndpointEntity() else null
        }
    }

    suspend fun insert(endpoint: EndpointEntity): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("name", endpoint.name)
            put("baseUrl", endpoint.baseUrl)
            put("username", endpoint.username)
            put("isActive", if (endpoint.isActive) 1 else 0)
            put("lastSyncTime", endpoint.lastSyncTime)
        }
        val id = db.insert("endpoints", null, values)
        DbChangeNotifier.notifyEndpointsChanged()
        id
    }

    suspend fun update(endpoint: EndpointEntity) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("name", endpoint.name)
            put("baseUrl", endpoint.baseUrl)
            put("username", endpoint.username)
            put("isActive", if (endpoint.isActive) 1 else 0)
            put("lastSyncTime", endpoint.lastSyncTime)
        }
        db.update("endpoints", values, "id = ?", arrayOf(endpoint.id.toString()))
        DbChangeNotifier.notifyEndpointsChanged()
    }

    suspend fun delete(endpoint: EndpointEntity) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete("endpoints", "id = ?", arrayOf(endpoint.id.toString()))
        DbChangeNotifier.notifyEndpointsChanged()
    }

    suspend fun setActive(id: Long) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("UPDATE endpoints SET isActive = 0")
            db.execSQL("UPDATE endpoints SET isActive = 1 WHERE id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        DbChangeNotifier.notifyEndpointsChanged()
    }

    suspend fun updateSyncTime(id: Long, time: Long) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.execSQL("UPDATE endpoints SET lastSyncTime = ? WHERE id = ?", arrayOf(time, id))
        DbChangeNotifier.notifyEndpointsChanged()
    }

    private fun queryAllEndpoints(): List<EndpointEntity> {
        val db = dbHelper.readableDatabase
        val cursor = db.query("endpoints", null, null, null, null, null, "name ASC")
        return cursor.use { it.toEndpointList() }
    }

    private fun queryActiveEndpoint(): EndpointEntity? {
        val db = dbHelper.readableDatabase
        val cursor = db.query("endpoints", null, "isActive = 1", null, null, null, null, "1")
        return cursor.use { if (it.moveToFirst()) it.toEndpointEntity() else null }
    }

    private fun Cursor.toEndpointEntity(): EndpointEntity {
        return EndpointEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            name = getString(getColumnIndexOrThrow("name")),
            baseUrl = getString(getColumnIndexOrThrow("baseUrl")),
            username = getString(getColumnIndexOrThrow("username")),
            isActive = getInt(getColumnIndexOrThrow("isActive")) == 1,
            lastSyncTime = getLong(getColumnIndexOrThrow("lastSyncTime"))
        )
    }

    private fun Cursor.toEndpointList(): List<EndpointEntity> {
        val list = mutableListOf<EndpointEntity>()
        while (moveToNext()) {
            list.add(toEndpointEntity())
        }
        return list
    }
}
