package com.tioow.ailink

import android.app.Application
import com.tioow.ailink.data.db.*
import com.tioow.ailink.data.repository.ChatRepository
import com.tioow.ailink.data.repository.EndpointRepository
import com.tioow.ailink.data.secure.SecureCredentialStore

class AILinkApplication : Application() {
    val dbHelper: AppDatabaseHelper by lazy { AppDatabaseHelper.getInstance(this) }
    val credentialStore: SecureCredentialStore by lazy { SecureCredentialStore(this) }

    val endpointDao: EndpointDao by lazy { EndpointDao(dbHelper) }
    val cachedModelDao: CachedModelDao by lazy { CachedModelDao(dbHelper) }
    val chatDao: ChatDao by lazy { ChatDao(dbHelper) }
    val messageDao: MessageDao by lazy { MessageDao(dbHelper) }

    val endpointRepository: EndpointRepository by lazy {
        EndpointRepository(endpointDao, cachedModelDao, credentialStore)
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepository(chatDao, messageDao, endpointDao, credentialStore)
    }
}
