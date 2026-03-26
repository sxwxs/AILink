package com.tioow.ailink.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AppDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE endpoints (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                baseUrl TEXT NOT NULL,
                username TEXT NOT NULL,
                isActive INTEGER NOT NULL DEFAULT 0,
                lastSyncTime INTEGER NOT NULL DEFAULT 0
            )
        """)
        db.execSQL("""
            CREATE TABLE cached_models (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                endpointId INTEGER NOT NULL,
                modelId TEXT NOT NULL,
                name TEXT NOT NULL,
                vendor TEXT NOT NULL DEFAULT '',
                contextWindow INTEGER NOT NULL DEFAULT 0,
                maxOutputTokens INTEGER NOT NULL DEFAULT 0,
                supportsVision INTEGER NOT NULL DEFAULT 0,
                supportsStreaming INTEGER NOT NULL DEFAULT 0,
                supportsToolCalls INTEGER NOT NULL DEFAULT 0,
                supportedEndpoints TEXT NOT NULL DEFAULT '',
                family TEXT NOT NULL DEFAULT '',
                type TEXT NOT NULL DEFAULT 'chat',
                rawJson TEXT NOT NULL DEFAULT '',
                FOREIGN KEY (endpointId) REFERENCES endpoints(id) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE INDEX idx_cached_models_endpoint ON cached_models(endpointId)")
        db.execSQL("""
            CREATE TABLE chats (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL DEFAULT 'New Chat',
                endpointId INTEGER,
                modelId TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                forkedFromChatId TEXT
            )
        """)
        db.execSQL("CREATE INDEX idx_chats_endpoint ON chats(endpointId)")
        db.execSQL("""
            CREATE TABLE messages (
                id TEXT PRIMARY KEY,
                chatId TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                modelId TEXT NOT NULL DEFAULT '',
                timestamp INTEGER NOT NULL,
                FOREIGN KEY (chatId) REFERENCES chats(id) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE INDEX idx_messages_chat ON messages(chatId)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS messages")
        db.execSQL("DROP TABLE IF EXISTS chats")
        db.execSQL("DROP TABLE IF EXISTS cached_models")
        db.execSQL("DROP TABLE IF EXISTS endpoints")
        onCreate(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        db.execSQL("PRAGMA foreign_keys = ON")
    }

    companion object {
        const val DATABASE_NAME = "ailink_database"
        const val DATABASE_VERSION = 1

        @Volatile
        private var INSTANCE: AppDatabaseHelper? = null

        fun getInstance(context: Context): AppDatabaseHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabaseHelper(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
