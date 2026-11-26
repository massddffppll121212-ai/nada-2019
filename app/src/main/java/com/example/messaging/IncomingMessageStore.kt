package com.example.messaging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * المخزن اللحظي في الذاكرة لآخر رسالة واردة وسجل الأحداث الفورية.
 * يربط بين LabiqNotificationListenerService و SmsReceiver و FloatingBubbleService.
 */
class IncomingMessageStore {

    private val _latestMessage = MutableStateFlow<IncomingChatMessage?>(null)
    val latestMessage: StateFlow<IncomingChatMessage?> = _latestMessage.asStateFlow()

    private val _recentMessages = MutableStateFlow<List<IncomingChatMessage>>(emptyList())
    val recentMessages: StateFlow<List<IncomingChatMessage>> = _recentMessages.asStateFlow()

    private val _activityLog = MutableStateFlow<List<MessagingActivityEvent>>(emptyList())
    val activityLog: StateFlow<List<MessagingActivityEvent>> = _activityLog.asStateFlow()

    fun publishIncomingMessage(message: IncomingChatMessage) {
        _latestMessage.value = message
        _recentMessages.update { current ->
            (listOf(message) + current.filterNot { it.id == message.id }).take(MAX_RECENT_MESSAGES)
        }
        recordActivity(
            title = "رسالة واردة من ${message.displayName}",
            detail = "${message.appNameAr}: ${message.messageBody}",
        )
    }

    fun recordActivity(title: String, detail: String) {
        _activityLog.update { current ->
            (listOf(MessagingActivityEvent(title = title, detail = detail)) + current)
                .take(MAX_ACTIVITY_EVENTS)
        }
    }

    fun clear() {
        _latestMessage.value = null
        _recentMessages.value = emptyList()
        _activityLog.value = emptyList()
    }

    companion object {
        private const val MAX_RECENT_MESSAGES = 15
        private const val MAX_ACTIVITY_EVENTS = 25
    }
}
