package com.tioow.ailink.data.repository

import com.tioow.ailink.data.api.ApiClient
import com.tioow.ailink.data.api.ApiFormat
import com.tioow.ailink.data.db.*
import com.tioow.ailink.data.secure.SecureCredentialStore
import kotlinx.coroutines.flow.Flow

class ChatRepository(
    private val chatDao: ChatDao,
    private val messageDao: MessageDao,
    private val endpointDao: EndpointDao,
    private val credentialStore: SecureCredentialStore
) {
    val allChats: Flow<List<ChatEntity>> = chatDao.getAllChats()

    fun searchChats(query: String): Flow<List<ChatEntity>> = chatDao.searchChats(query)

    suspend fun searchMessages(query: String): List<MessageEntity> = messageDao.searchMessages(query)

    suspend fun createChat(endpointId: Long?, modelId: String): ChatEntity {
        val chat = ChatEntity(endpointId = endpointId, modelId = modelId)
        chatDao.insert(chat)
        return chat
    }

    suspend fun getChatById(id: String): ChatEntity? = chatDao.getChatById(id)

    suspend fun updateChat(chat: ChatEntity) = chatDao.update(chat)

    suspend fun deleteChat(chatId: String) = chatDao.deleteById(chatId)

    fun getMessages(chatId: String): Flow<List<MessageEntity>> = messageDao.getMessagesForChat(chatId)

    suspend fun getMessagesOnce(chatId: String): List<MessageEntity> = messageDao.getMessagesForChatOnce(chatId)

    suspend fun addMessage(chatId: String, role: String, content: String, modelId: String = ""): MessageEntity {
        val message = MessageEntity(chatId = chatId, role = role, content = content, modelId = modelId)
        messageDao.insert(message)
        // Update chat title from first user message
        if (role == "user") {
            val chat = chatDao.getChatById(chatId)
            if (chat != null && chat.title == "New Chat") {
                val title = content.take(50).let { if (content.length > 50) "$it..." else it }
                chatDao.update(chat.copy(title = title, updatedAt = System.currentTimeMillis()))
            } else if (chat != null) {
                chatDao.update(chat.copy(updatedAt = System.currentTimeMillis()))
            }
        }
        return message
    }

    suspend fun updateMessage(message: MessageEntity) {
        messageDao.insert(message) // REPLACE strategy
    }

    suspend fun forkChat(chatId: String): ChatEntity? {
        val originalChat = chatDao.getChatById(chatId) ?: return null
        val originalMessages = messageDao.getMessagesForChatOnce(chatId)

        val newChat = ChatEntity(
            title = "${originalChat.title} (fork)",
            endpointId = originalChat.endpointId,
            modelId = originalChat.modelId,
            forkedFromChatId = chatId
        )
        chatDao.insert(newChat)

        val newMessages = originalMessages.map { msg ->
            msg.copy(
                id = java.util.UUID.randomUUID().toString(),
                chatId = newChat.id
            )
        }
        messageDao.insertAll(newMessages)
        return newChat
    }

    fun createApiClient(endpoint: EndpointEntity, timeoutSeconds: Int = 60): ApiClient? {
        val password = credentialStore.getPassword(endpoint.id) ?: return null
        return ApiClient(endpoint.baseUrl, endpoint.username, password, timeoutSeconds)
    }

    fun getApiFormat(supportedEndpoints: String): ApiFormat {
        return ApiClient.detectApiFormatFromString(supportedEndpoints)
    }
}
