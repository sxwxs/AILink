package com.tioow.ailink.data.db

import android.content.ContentValues
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class ChatDao(private val dbHelper: AppDatabaseHelper) {

    fun getAllChats(): Flow<List<ChatEntity>> {
        return DbChangeNotifier.chatsChanged
            .onStart { emit(Unit) }
            .map { queryAllChats() }
            .flowOn(Dispatchers.IO)
    }

    fun searchChats(query: String): Flow<List<ChatEntity>> {
        return DbChangeNotifier.chatsChanged
            .onStart { emit(Unit) }
            .map { querySearchChats(query) }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getChatById(id: String): ChatEntity? = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cursor = db.query("chats", null, "id = ?", arrayOf(id), null, null, null)
        cursor.use { if (it.moveToFirst()) it.toChatEntity() else null }
    }

    suspend fun insert(chat: ChatEntity) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.insertWithOnConflict("chats", null, chat.toContentValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        DbChangeNotifier.notifyChatsChanged()
    }

    suspend fun update(chat: ChatEntity) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.update("chats", chat.toContentValues(), "id = ?", arrayOf(chat.id))
        DbChangeNotifier.notifyChatsChanged()
    }

    suspend fun deleteById(chatId: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete("chats", "id = ?", arrayOf(chatId))
        DbChangeNotifier.notifyChatsChanged()
    }

    private fun queryAllChats(): List<ChatEntity> {
        val db = dbHelper.readableDatabase
        val cursor = db.query("chats", null, null, null, null, null, "updatedAt DESC")
        return cursor.use { it.toChatList() }
    }

    private fun querySearchChats(query: String): List<ChatEntity> {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "chats", null,
            "title LIKE ?", arrayOf("%$query%"),
            null, null, "updatedAt DESC"
        )
        return cursor.use { it.toChatList() }
    }

    private fun ChatEntity.toContentValues(): ContentValues {
        return ContentValues().apply {
            put("id", id)
            put("title", title)
            put("endpointId", endpointId)
            put("modelId", modelId)
            put("createdAt", createdAt)
            put("updatedAt", updatedAt)
            put("forkedFromChatId", forkedFromChatId)
        }
    }

    private fun Cursor.toChatEntity(): ChatEntity {
        val endpointIdIdx = getColumnIndexOrThrow("endpointId")
        return ChatEntity(
            id = getString(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            endpointId = if (isNull(endpointIdIdx)) null else getLong(endpointIdIdx),
            modelId = getString(getColumnIndexOrThrow("modelId")),
            createdAt = getLong(getColumnIndexOrThrow("createdAt")),
            updatedAt = getLong(getColumnIndexOrThrow("updatedAt")),
            forkedFromChatId = getString(getColumnIndexOrThrow("forkedFromChatId"))
        )
    }

    private fun Cursor.toChatList(): List<ChatEntity> {
        val list = mutableListOf<ChatEntity>()
        while (moveToNext()) {
            list.add(toChatEntity())
        }
        return list
    }
}

class MessageDao(private val dbHelper: AppDatabaseHelper) {

    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>> {
        return DbChangeNotifier.messagesChanged
            .onStart { emit(chatId) }
            .map { queryMessagesForChat(chatId) }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getMessagesForChatOnce(chatId: String): List<MessageEntity> =
        withContext(Dispatchers.IO) { queryMessagesForChat(chatId) }

    suspend fun searchMessages(query: String): List<MessageEntity> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "messages", null,
            "content LIKE ?", arrayOf("%$query%"),
            null, null, "timestamp ASC"
        )
        cursor.use { it.toMessageList() }
    }

    suspend fun insert(message: MessageEntity) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.insertWithOnConflict("messages", null, message.toContentValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        DbChangeNotifier.notifyMessagesChanged(message.chatId)
    }

    suspend fun insertAll(messages: List<MessageEntity>) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            for (msg in messages) {
                db.insertWithOnConflict("messages", null, msg.toContentValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (messages.isNotEmpty()) {
            DbChangeNotifier.notifyMessagesChanged(messages.first().chatId)
        }
    }

    suspend fun deleteMessagesForChat(chatId: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete("messages", "chatId = ?", arrayOf(chatId))
        DbChangeNotifier.notifyMessagesChanged(chatId)
    }

    private fun queryMessagesForChat(chatId: String): List<MessageEntity> {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "messages", null,
            "chatId = ?", arrayOf(chatId),
            null, null, "timestamp ASC"
        )
        return cursor.use { it.toMessageList() }
    }

    private fun MessageEntity.toContentValues(): ContentValues {
        return ContentValues().apply {
            put("id", id)
            put("chatId", chatId)
            put("role", role)
            put("content", content)
            put("modelId", modelId)
            put("timestamp", timestamp)
        }
    }

    private fun Cursor.toMessageEntity(): MessageEntity {
        return MessageEntity(
            id = getString(getColumnIndexOrThrow("id")),
            chatId = getString(getColumnIndexOrThrow("chatId")),
            role = getString(getColumnIndexOrThrow("role")),
            content = getString(getColumnIndexOrThrow("content")),
            modelId = getString(getColumnIndexOrThrow("modelId")),
            timestamp = getLong(getColumnIndexOrThrow("timestamp"))
        )
    }

    private fun Cursor.toMessageList(): List<MessageEntity> {
        val list = mutableListOf<MessageEntity>()
        while (moveToNext()) {
            list.add(toMessageEntity())
        }
        return list
    }
}
