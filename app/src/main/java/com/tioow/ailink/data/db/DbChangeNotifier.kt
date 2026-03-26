package com.tioow.ailink.data.db

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object DbChangeNotifier {
    private val _endpointsChanged = MutableSharedFlow<Unit>(replay = 1)
    val endpointsChanged = _endpointsChanged.asSharedFlow()

    private val _modelsChanged = MutableSharedFlow<Long>(replay = 1) // endpointId
    val modelsChanged = _modelsChanged.asSharedFlow()

    private val _chatsChanged = MutableSharedFlow<Unit>(replay = 1)
    val chatsChanged = _chatsChanged.asSharedFlow()

    private val _messagesChanged = MutableSharedFlow<String>(replay = 1) // chatId
    val messagesChanged = _messagesChanged.asSharedFlow()

    fun notifyEndpointsChanged() { _endpointsChanged.tryEmit(Unit) }
    fun notifyModelsChanged(endpointId: Long) { _modelsChanged.tryEmit(endpointId) }
    fun notifyChatsChanged() { _chatsChanged.tryEmit(Unit) }
    fun notifyMessagesChanged(chatId: String) { _messagesChanged.tryEmit(chatId) }
}
