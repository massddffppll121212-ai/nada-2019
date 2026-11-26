package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LabiqApplication
import com.example.contacts.MatchedContact
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.model.DelayUnit
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyTone
import com.example.messaging.MessagingActivityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AutoReplyUiState(
    val rules: List<AutoReplyRuleEntity> = emptyList(),
    val autoReplyLogs: List<MessageHistoryEntity> = emptyList(),
    val recentAutoEvents: List<MessagingActivityEvent> = emptyList(),
    val deviceContacts: List<MatchedContact> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val isLoadingContacts: Boolean = false,
    val feedbackMessage: String? = null,
)

class AutoReplyViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LabiqApplication
    private val repository = app.repository
    private val contactMatcher = app.contactMatcher

    private val contactsFlow = MutableStateFlow<List<MatchedContact>>(emptyList())
    private val hasPermissionFlow = MutableStateFlow(contactMatcher.hasContactsPermission())
    private val loadingContactsFlow = MutableStateFlow(false)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    private val logsFlow = combine(
        repository.allMessageHistory,
        app.incomingMessageStore.activityLog,
    ) { history, activity ->
        history.filter { it.sourceType == MessageSourceType.AUTO_REPLY } to
            activity.filter {
                it.title.contains("الرد الآلي") || it.title.contains("طوارئ") || it.title.contains("التهدئة")
            }.take(6)
    }

    val uiState: StateFlow<AutoReplyUiState> = combine(
        repository.allAutoReplyRules,
        logsFlow,
        contactsFlow,
        hasPermissionFlow,
        loadingContactsFlow,
        feedbackFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rules = values[0] as List<AutoReplyRuleEntity>
        @Suppress("UNCHECKED_CAST")
        val logsPair = values[1] as Pair<List<MessageHistoryEntity>, List<MessagingActivityEvent>>
        @Suppress("UNCHECKED_CAST")
        val contacts = values[2] as List<MatchedContact>
        val hasPerm = values[3] as Boolean
        val loading = values[4] as Boolean
        val feedback = values[5] as String?

        AutoReplyUiState(
            rules = rules,
            autoReplyLogs = logsPair.first,
            recentAutoEvents = logsPair.second,
            deviceContacts = contacts,
            hasContactsPermission = hasPerm,
            isLoadingContacts = loading,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AutoReplyUiState(
            hasContactsPermission = hasPermissionFlow.value,
        ),
    )

    fun loadDeviceContacts() {
        hasPermissionFlow.value = contactMatcher.hasContactsPermission()
        if (!hasPermissionFlow.value) {
            contactsFlow.value = emptyList()
            return
        }
        viewModelScope.launch {
            loadingContactsFlow.value = true
            contactsFlow.value = contactMatcher.getAllContacts()
            loadingContactsFlow.value = false
        }
    }

    fun addRule(
        rawPhone: String,
        contactName: String,
        platform: MessagingPlatform,
        tone: ReplyTone,
        delayValue: Int,
        delayUnit: DelayUnit,
        optionalNote: String?,
        isAudioReply: Boolean,
    ) {
        val cleanedPhone = contactMatcher.sanitizeInput(rawPhone)
        if (cleanedPhone.isBlank()) {
            feedbackFlow.value = "يرجى إدخال رقم هاتف صحيح"
            return
        }

        viewModelScope.launch {
            val normalized = contactMatcher.normalizePhone(cleanedPhone)
            val resolvedName = contactName.trim().ifBlank {
                contactMatcher.findContactByPhone(cleanedPhone)?.displayName ?: cleanedPhone
            }

            repository.saveAutoReplyRule(
                AutoReplyRuleEntity(
                    phoneNumber = cleanedPhone,
                    normalizedPhone = normalized,
                    contactName = resolvedName,
                    platform = platform,
                    tone = tone,
                    delayValue = delayValue.coerceAtLeast(1),
                    delayUnit = delayUnit,
                    optionalNote = optionalNote?.trim()?.takeIf { it.isNotEmpty() },
                    isEnabled = true,
                    isAudioReply = isAudioReply,
                )
            )
            feedbackFlow.value = if (isAudioReply) {
                "تمت إضافة قاعدة الرد الصوتي بالذكاء الاصطناعي لـ $resolvedName"
            } else {
                "تمت إضافة قاعدة الرد الآلي لـ $resolvedName"
            }
        }
    }

    fun toggleRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoReplyEnabled(id, enabled)
            if (!enabled) {
                app.autoReplyEngine.cancelPendingRule(id)
            }
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch {
            app.autoReplyEngine.cancelPendingRule(id)
            repository.deleteAutoReplyRule(id)
            feedbackFlow.value = "تم حذف القاعدة بنجاح"
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }
}
