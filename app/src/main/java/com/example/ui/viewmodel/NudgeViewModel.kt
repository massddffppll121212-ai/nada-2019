package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LabiqApplication
import com.example.contacts.MatchedContact
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NudgeUiState(
    val rules: List<NudgeRuleEntity> = emptyList(),
    val selectedCategoryFilter: RelationshipCategory? = null,
    val sentNudges: List<MessageHistoryEntity> = emptyList(),
    val deviceContacts: List<MatchedContact> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val isLoadingContacts: Boolean = false,
    val feedbackMessage: String? = null,
) {
    val filteredRules: List<NudgeRuleEntity>
        get() = if (selectedCategoryFilter == null) {
            rules
        } else {
            rules.filter { it.relationshipCategory == selectedCategoryFilter }
        }
}

class NudgeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LabiqApplication
    private val repository = app.repository
    private val contactMatcher = app.contactMatcher
    private val nudgeEngine = app.nudgeSchedulerEngine

    private val filterFlow = MutableStateFlow<RelationshipCategory?>(null)
    private val contactsFlow = MutableStateFlow<List<MatchedContact>>(emptyList())
    private val hasPermissionFlow = MutableStateFlow(contactMatcher.hasContactsPermission())
    private val loadingContactsFlow = MutableStateFlow(false)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    private val sentNudgesFlow = repository.allMessageHistory.map { list ->
        list.filter { it.sourceType == MessageSourceType.NUDGE }
    }

    val uiState: StateFlow<NudgeUiState> = combine(
        repository.allNudgeRules,
        filterFlow,
        sentNudgesFlow,
        contactsFlow,
        hasPermissionFlow,
        loadingContactsFlow,
        feedbackFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rules = values[0] as List<NudgeRuleEntity>
        val filter = values[1] as RelationshipCategory?
        @Suppress("UNCHECKED_CAST")
        val sent = values[2] as List<MessageHistoryEntity>
        @Suppress("UNCHECKED_CAST")
        val contacts = values[3] as List<MatchedContact>
        val hasPerm = values[4] as Boolean
        val loading = values[5] as Boolean
        val feedback = values[6] as String?

        NudgeUiState(
            rules = rules,
            selectedCategoryFilter = filter,
            sentNudges = sent,
            deviceContacts = contacts,
            hasContactsPermission = hasPerm,
            isLoadingContacts = loading,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NudgeUiState(hasContactsPermission = hasPermissionFlow.value),
    )

    fun setCategoryFilter(category: RelationshipCategory?) {
        filterFlow.value = category
    }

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

    fun addNudgeRule(
        rawPhone: String,
        contactName: String,
        category: RelationshipCategory,
        platform: MessagingPlatform,
        repeatInterval: Int,
        repeatUnit: RepeatUnit,
        scheduledHour: Int,
        scheduledMinute: Int,
        messageType: NudgeMessageType,
        customMessageText: String?,
        smartVariationEnabled: Boolean,
    ) {
        val cleanedPhone = contactMatcher.sanitizeInput(rawPhone)
        if (cleanedPhone.isBlank()) {
            feedbackFlow.value = "يرجى إدخال رقم الهاتف أو اختيار جهة اتصال"
            return
        }

        viewModelScope.launch {
            val normalized = contactMatcher.normalizePhone(cleanedPhone)
            val resolvedName = contactName.trim().ifBlank {
                contactMatcher.findContactByPhone(cleanedPhone)?.displayName ?: cleanedPhone
            }

            val draftRule = NudgeRuleEntity(
                phoneNumber = cleanedPhone,
                normalizedPhone = normalized,
                contactName = resolvedName,
                relationshipCategory = category,
                platform = platform,
                repeatInterval = repeatInterval.coerceAtLeast(1),
                repeatUnit = repeatUnit,
                scheduledHour = scheduledHour.coerceIn(0, 23),
                scheduledMinute = scheduledMinute.coerceIn(0, 59),
                messageType = messageType,
                customMessageText = customMessageText?.trim()?.takeIf { it.isNotEmpty() },
                smartVariationEnabled = smartVariationEnabled,
                isPaused = false,
            )

            val settings = app.settingsRepository.currentSettings()
            val nextTrigger = nudgeEngine.calculateNextTriggerTime(draftRule, settings = settings)
            val savedId = repository.saveNudgeRule(draftRule.copy(nextTriggerAt = nextTrigger))
            nudgeEngine.scheduleNudgeAlarm(draftRule.copy(id = savedId, nextTriggerAt = nextTrigger))

            feedbackFlow.value = "تمت جدولة رسالة ود لـ $resolvedName بنجاح"
        }
    }

    fun updateNudgeRule(
        ruleId: Long,
        rawPhone: String,
        contactName: String,
        category: RelationshipCategory,
        platform: MessagingPlatform,
        repeatInterval: Int,
        repeatUnit: RepeatUnit,
        scheduledHour: Int,
        scheduledMinute: Int,
        messageType: NudgeMessageType,
        customMessageText: String?,
        smartVariationEnabled: Boolean,
    ) {
        val cleanedPhone = contactMatcher.sanitizeInput(rawPhone)
        if (cleanedPhone.isBlank()) {
            feedbackFlow.value = "يرجى إدخال رقم الهاتف أو اختيار جهة اتصال"
            return
        }

        viewModelScope.launch {
            val existing = repository.getNudgeRuleById(ruleId) ?: return@launch
            val normalized = contactMatcher.normalizePhone(cleanedPhone)
            val resolvedName = contactName.trim().ifBlank {
                contactMatcher.findContactByPhone(cleanedPhone)?.displayName ?: cleanedPhone
            }

            val updatedBase = existing.copy(
                phoneNumber = cleanedPhone,
                normalizedPhone = normalized,
                contactName = resolvedName,
                relationshipCategory = category,
                platform = platform,
                repeatInterval = repeatInterval.coerceAtLeast(1),
                repeatUnit = repeatUnit,
                scheduledHour = scheduledHour.coerceIn(0, 23),
                scheduledMinute = scheduledMinute.coerceIn(0, 59),
                messageType = messageType,
                customMessageText = customMessageText?.trim()?.takeIf { it.isNotEmpty() },
                smartVariationEnabled = smartVariationEnabled,
            )

            val settings = app.settingsRepository.currentSettings()
            val nextTrigger = nudgeEngine.calculateNextTriggerTime(updatedBase, settings = settings)
            val finalRule = updatedBase.copy(nextTriggerAt = nextTrigger)

            repository.updateNudgeRule(finalRule)
            nudgeEngine.cancelNudgeAlarm(ruleId)
            if (!finalRule.isPaused) {
                nudgeEngine.scheduleNudgeAlarm(finalRule)
            }

            feedbackFlow.value = "تم تعديل رسالة الود لـ $resolvedName وحفظها"
        }
    }

    fun togglePaused(rule: NudgeRuleEntity) {
        val nextPaused = !rule.isPaused
        viewModelScope.launch {
            repository.setNudgePaused(rule.id, nextPaused)
            if (nextPaused) {
                nudgeEngine.cancelNudgeAlarm(rule.id)
                feedbackFlow.value = "تم إيقاف نبض الود لـ ${rule.contactName} مؤقتاً"
            } else {
                val nextTrigger = nudgeEngine.scheduleWithCurrentSettings(rule.copy(isPaused = false))
                repository.markNudgeTriggered(rule.id, rule.lastSentAt ?: 0L, nextTrigger)
                feedbackFlow.value = "تم استئناف نبض الود لـ ${rule.contactName}"
            }
        }
    }

    fun deleteRule(ruleId: Long) {
        viewModelScope.launch {
            nudgeEngine.cancelNudgeAlarm(ruleId)
            repository.deleteNudgeRule(ruleId)
            feedbackFlow.value = "تم حذف جدول نبض الود"
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }
}
