package com.example.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LabiqApplication
import com.example.ai.AiEngineResponse
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.local.entity.IncomingMessageWithSuggestions
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.SuggestedReplyLogEntity
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyStyleCategory
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage
import com.example.messaging.MessagingActivityEvent
import com.example.service.FloatingBubbleService
import com.example.ui.state.LabiqPermissionsHelper
import com.example.ui.state.LabiqPermissionsState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HomeAiAnalysisState {
    data object Idle : HomeAiAnalysisState
    data object Loading : HomeAiAnalysisState
    data class Success(
        val senderName: String,
        val analyzedMessage: String,
        val detectedDialect: String,
        val messageAnalysis: String,
        val orderedGroups: List<CategorizedReplyGroup>,
    ) : HomeAiAnalysisState

    data class Error(val message: String) : HomeAiAnalysisState
}

private data class HomeAiPanelState(
    val senderInput: String = "",
    val messageInput: String = "",
    val selectedCategory: ReplyStyleCategory? = null,
    val analysisState: HomeAiAnalysisState = HomeAiAnalysisState.Idle,
    val activeExternalMessageId: String? = null,
)

private data class HomeHistoryArchiveState(
    val searchQuery: String = "",
    val items: List<IncomingMessageWithSuggestions> = emptyList(),
)

data class HomeUiState(
    val masterEnabled: Boolean = false,
    val isBubbleRunning: Boolean = false,
    val permissions: LabiqPermissionsState = LabiqPermissionsState(),
    val latestIncoming: IncomingChatMessage? = null,
    val recentMessages: List<MessageHistoryEntity> = emptyList(),
    val recentActivities: List<MessagingActivityEvent> = emptyList(),
    val activeAutoReplyCount: Int = 0,
    val activeNudgeCount: Int = 0,
    val bannerMessage: String? = null,
    val incomingSenderInput: String = "",
    val incomingMessageInput: String = "",
    val selectedReplyCategory: ReplyStyleCategory? = null,
    val aiAnalysisState: HomeAiAnalysisState = HomeAiAnalysisState.Idle,
    val historySearchQuery: String = "",
    val savedIncomingHistory: List<IncomingMessageWithSuggestions> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LabiqApplication
    private val repository = app.repository
    private val settingsRepository = app.settingsRepository
    private val incomingStore = app.incomingMessageStore

    private val permissionsFlow = MutableStateFlow(LabiqPermissionsHelper.readStatus(app))
    private val bannerFlow = MutableStateFlow<String?>(null)
    private val aiPanelFlow = MutableStateFlow(HomeAiPanelState())
    private val historySearchQueryFlow = MutableStateFlow("")

    private var lastAutoAnalyzedIncomingId: String? = null
    private var analysisJob: Job? = null

    private val countsFlow = combine(
        repository.enabledAutoReplyRules,
        repository.allNudgeRules,
        repository.allMessageHistory,
    ) { enabledAuto, nudges, history ->
        Triple(
            enabledAuto.size,
            nudges.count { !it.isPaused },
            history.take(6),
        )
    }

    private val liveFlow = combine(
        FloatingBubbleService.isRunning,
        incomingStore.latestMessage,
        incomingStore.activityLog,
    ) { bubbleRunning, latestIncoming, activities ->
        Triple(bubbleRunning, latestIncoming, activities.take(4))
    }

    private val archiveFlow = historySearchQueryFlow.flatMapLatest { query ->
        repository.searchIncomingMessagesWithSuggestions(query).combine(historySearchQueryFlow) { items, q ->
            HomeHistoryArchiveState(searchQuery = q, items = items)
        }
    }

    private val extrasFlow = combine(
        bannerFlow,
        aiPanelFlow,
        archiveFlow,
    ) { banner, aiPanel, archive ->
        Triple(banner, aiPanel, archive)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settingsFlow,
        permissionsFlow,
        countsFlow,
        liveFlow,
        extrasFlow,
    ) { settings, permissions, counts, live, extras ->
        val (banner, aiPanel, archive) = extras
        HomeUiState(
            masterEnabled = settings.masterEnabled,
            isBubbleRunning = live.first,
            permissions = permissions,
            latestIncoming = live.second,
            recentMessages = counts.third,
            recentActivities = live.third,
            activeAutoReplyCount = counts.first,
            activeNudgeCount = counts.second,
            bannerMessage = banner,
            incomingSenderInput = aiPanel.senderInput,
            incomingMessageInput = aiPanel.messageInput,
            selectedReplyCategory = aiPanel.selectedCategory,
            aiAnalysisState = aiPanel.analysisState,
            historySearchQuery = archive.searchQuery,
            savedIncomingHistory = archive.items,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            permissions = permissionsFlow.value,
        ),
    )

    init {
        viewModelScope.launch {
            val current = settingsRepository.currentSettings()
            if (current.masterEnabled &&
                Settings.canDrawOverlays(app) &&
                !FloatingBubbleService.isRunning.value
            ) {
                FloatingBubbleService.start(app)
            }
        }

        // مراقبة الرسائل الواردة الجديدة لتحليلها وحفظها في Room تلقائياً عبر Gemini
        viewModelScope.launch {
            incomingStore.latestMessage.collectLatest { incoming ->
                if (incoming != null && incoming.id != lastAutoAnalyzedIncomingId) {
                    lastAutoAnalyzedIncomingId = incoming.id
                    aiPanelFlow.update {
                        it.copy(
                            senderInput = incoming.displayName,
                            messageInput = incoming.messageBody,
                            activeExternalMessageId = incoming.id,
                        )
                    }
                    analyzeIncomingMessageInternal(
                        externalMessageId = incoming.id,
                        senderName = incoming.displayName,
                        messageText = incoming.messageBody,
                        normalizedPhone = incoming.normalizedPhone,
                        appNameAr = incoming.appNameAr,
                        platform = incoming.platform,
                        receivedAt = incoming.receivedAt,
                    )
                }
            }
        }
    }

    fun refreshPermissions() {
        permissionsFlow.value = LabiqPermissionsHelper.readStatus(app)
        app.contactMatcher.invalidateCache()
    }

    /**
     * يشغّل أو يوقف المفتاح الشامل (البالونة العائمة + محرك الرد الآلي الذكي معاً)
     */
    fun toggleMasterSwitch(enable: Boolean) {
        viewModelScope.launch {
            settingsRepository.setMasterEnabled(enable)
            if (enable) {
                if (Settings.canDrawOverlays(app)) {
                    FloatingBubbleService.start(app)
                    bannerFlow.value = "تم تفعيل لَبِق: البالونة العائمة والرد الآلي الذكي يعملان الآن"
                } else {
                    bannerFlow.value = "تم تفعيل الرد الآلي، ويرجى منح إذن الظهور فوق التطبيقات لتشغيل البالونة العائمة"
                }
            } else {
                FloatingBubbleService.stop(app)
                app.autoReplyEngine.cancelAllPending()
                bannerFlow.value = "تم إيقاف البالونة العائمة والرد الآلي مؤقتاً"
            }
        }
    }

    fun updateIncomingSenderInput(sender: String) {
        aiPanelFlow.update { it.copy(senderInput = sender) }
    }

    fun updateIncomingMessageInput(message: String) {
        aiPanelFlow.update { it.copy(messageInput = message) }
    }

    fun selectAiReplyCategory(category: ReplyStyleCategory) {
        aiPanelFlow.update { it.copy(selectedCategory = category) }
    }

    fun updateHistorySearchQuery(query: String) {
        historySearchQueryFlow.value = query
    }

    fun loadLatestIncomingAndAnalyze() {
        val incoming = incomingStore.latestMessage.value ?: return
        lastAutoAnalyzedIncomingId = incoming.id
        aiPanelFlow.update {
            it.copy(
                senderInput = incoming.displayName,
                messageInput = incoming.messageBody,
                activeExternalMessageId = incoming.id,
            )
        }
        analyzeIncomingMessageInternal(
            externalMessageId = incoming.id,
            senderName = incoming.displayName,
            messageText = incoming.messageBody,
            normalizedPhone = incoming.normalizedPhone,
            appNameAr = incoming.appNameAr,
            platform = incoming.platform,
            receivedAt = incoming.receivedAt,
        )
    }

    fun analyzeCurrentInputWithGemini() {
        val current = aiPanelFlow.value
        val trimmedMessage = current.messageInput.trim()
        if (trimmedMessage.isEmpty()) {
            aiPanelFlow.update {
                it.copy(
                    analysisState = HomeAiAnalysisState.Error("يرجى إدخال نص الرسالة الواردة لتحليلها عبر Gemini."),
                )
            }
            return
        }
        val matchingLatest = incomingStore.latestMessage.value?.takeIf {
            it.messageBody.trim() == trimmedMessage
        }
        val sender = current.senderInput.trim().ifBlank {
            matchingLatest?.displayName ?: "المُرسِل"
        }
        val phone = matchingLatest?.normalizedPhone.orEmpty()
        val externalId = matchingLatest?.id
            ?: "manual_${sender.hashCode()}_${trimmedMessage.hashCode()}"
        analyzeIncomingMessageInternal(
            externalMessageId = externalId,
            senderName = sender,
            messageText = trimmedMessage,
            normalizedPhone = phone,
            appNameAr = matchingLatest?.appNameAr ?: "إدخال يدوي",
            platform = matchingLatest?.platform ?: MessagingPlatform.BOTH,
            receivedAt = matchingLatest?.receivedAt ?: System.currentTimeMillis(),
        )
    }

    private fun analyzeIncomingMessageInternal(
        externalMessageId: String,
        senderName: String,
        messageText: String,
        normalizedPhone: String,
        appNameAr: String,
        platform: MessagingPlatform,
        receivedAt: Long,
    ) {
        val cleanText = messageText.trim()
        if (cleanText.isEmpty()) return

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            aiPanelFlow.update {
                it.copy(
                    analysisState = HomeAiAnalysisState.Loading,
                    activeExternalMessageId = externalMessageId,
                )
            }

            val contactKey = normalizedPhone.takeIf { it.isNotBlank() } ?: GENERAL_CONTACT_KEY
            val preference = repository.getContactPreference(contactKey)
            val orderedCategories = app.smartReplyGenerator.getOrderedCategories(preference)
            val recentSent = if (normalizedPhone.isNotBlank()) {
                repository.getLastThreeMessagesSync(normalizedPhone).map { it.messageBody }
            } else {
                emptyList()
            }
            val settings = settingsRepository.currentSettings()

            when (
                val response = app.advancedAiEngine.generateSmartReplies(
                    incomingMessage = cleanText,
                    senderName = senderName,
                    recentSentMessages = recentSent,
                    preferredDialect = settings.defaultDialect,
                    orderedCategoryNames = orderedCategories.map { it.displayNameAr },
                )
            ) {
                is AiEngineResponse.SmartReplySuccess -> {
                    val groups = orderedCategories.mapNotNull { category ->
                        val replies = response.repliesByCategory[category.displayNameAr]
                        if (replies.isNullOrEmpty()) {
                            null
                        } else {
                            CategorizedReplyGroup(
                                category = category,
                                usageCount = preference?.categoryUsageCounts?.get(category.displayNameAr) ?: 0,
                                replies = replies,
                            )
                        }
                    }

                    if (groups.isEmpty()) {
                        aiPanelFlow.update {
                            it.copy(
                                analysisState = HomeAiAnalysisState.Error(
                                    "لم يتم العثور على تصنيفات ردود صالحة في استجابة Gemini.",
                                ),
                            )
                        }
                    } else {
                        repository.saveIncomingAnalysisAndSuggestions(
                            externalMessageId = externalMessageId,
                            senderName = senderName.ifBlank { "المُرسِل" },
                            normalizedPhone = normalizedPhone,
                            appNameAr = appNameAr,
                            platform = platform,
                            messageBody = cleanText,
                            receivedAt = receivedAt,
                            detectedDialect = response.detectedDialect,
                            messageAnalysis = response.messageAnalysis,
                            isAiAnalyzed = true,
                            groupedReplies = groups,
                        )
                        aiPanelFlow.update { current ->
                            val selected = current.selectedCategory
                                ?.takeIf { cat -> groups.any { it.category == cat } }
                                ?: groups.first().category
                            current.copy(
                                selectedCategory = selected,
                                activeExternalMessageId = externalMessageId,
                                analysisState = HomeAiAnalysisState.Success(
                                    senderName = senderName.ifBlank { "المُرسِل" },
                                    analyzedMessage = cleanText,
                                    detectedDialect = response.detectedDialect,
                                    messageAnalysis = response.messageAnalysis,
                                    orderedGroups = groups,
                                ),
                            )
                        }
                    }
                }
                is AiEngineResponse.Error -> {
                    aiPanelFlow.update {
                        it.copy(analysisState = HomeAiAnalysisState.Error(response.message))
                    }
                }
                else -> {
                    aiPanelFlow.update {
                        it.copy(analysisState = HomeAiAnalysisState.Idle)
                    }
                }
            }
        }
    }

    fun reopenSavedIncomingLog(item: IncomingMessageWithSuggestions) {
        val log = item.incomingMessage
        val grouped = item.orderedSuggestions
            .groupBy { it.category }
            .map { (category, list) ->
                CategorizedReplyGroup(
                    category = category,
                    usageCount = 0,
                    replies = list.map { it.replyText },
                )
            }

        aiPanelFlow.update {
            it.copy(
                senderInput = log.senderName,
                messageInput = log.messageBody,
                activeExternalMessageId = log.externalMessageId,
                selectedCategory = grouped.firstOrNull()?.category ?: it.selectedCategory,
                analysisState = if (grouped.isNotEmpty()) {
                    HomeAiAnalysisState.Success(
                        senderName = log.senderName,
                        analyzedMessage = log.messageBody,
                        detectedDialect = log.detectedDialect ?: "غير محددة",
                        messageAnalysis = log.messageAnalysis.orEmpty(),
                        orderedGroups = grouped,
                    )
                } else {
                    HomeAiAnalysisState.Idle
                },
            )
        }
        bannerFlow.value = if (grouped.isNotEmpty()) {
            "تم استرجاع رسالة «${log.senderName}» والردود المحفوظة"
        } else {
            "تم تحميل رسالة «${log.senderName}» — اضغط تحليل لاقتراح ردود ذكية"
        }
    }

    fun pickSavedSuggestedReply(
        item: IncomingMessageWithSuggestions,
        suggestion: SuggestedReplyLogEntity,
    ) {
        viewModelScope.launch {
            val log = item.incomingMessage
            val contactKey = log.normalizedPhone.takeIf { it.isNotBlank() } ?: GENERAL_CONTACT_KEY
            val displayName = log.senderName.ifBlank { "جهات الاتصال العامة" }

            repository.markSuggestedReplySelectedById(suggestion.id)
            if (repository.getContactPreference(contactKey) == null) {
                repository.upsertContactPreference(
                    ContactPreferenceEntity(
                        normalizedPhone = contactKey,
                        displayName = displayName,
                        preferredTone = suggestion.category.mappedTone,
                    ),
                )
            }
            repository.recordCategorySelection(
                normalizedPhone = contactKey,
                displayName = displayName,
                category = suggestion.category.displayNameAr,
                preferredTone = suggestion.category.mappedTone,
            )
            repository.logSentMessage(
                MessageHistoryEntity(
                    normalizedPhone = contactKey,
                    contactName = displayName,
                    messageBody = suggestion.replyText,
                    platform = log.platform,
                    sourceType = MessageSourceType.MANUAL_SUGGESTION,
                    tone = suggestion.category.mappedTone,
                    category = suggestion.category.displayNameAr,
                ),
            )
            bannerFlow.value = "تم نسخ الرد المحفوظ وتسجيل تفضيل «${suggestion.category.displayNameAr}»"
        }
    }

    fun deleteSavedIncomingLog(id: Long) {
        viewModelScope.launch {
            repository.deleteIncomingMessageLog(id)
            bannerFlow.value = "تم حذف الرسالة الواردة وردودها المقترحة من السجل"
        }
    }

    fun recordHomeReplyPicked(category: ReplyStyleCategory, replyText: String) {
        viewModelScope.launch {
            val latest = incomingStore.latestMessage.value
            val activeExtId = aiPanelFlow.value.activeExternalMessageId
            val contactKey = latest?.normalizedPhone?.takeIf { it.isNotBlank() } ?: GENERAL_CONTACT_KEY
            val displayName = aiPanelFlow.value.senderInput.trim()
                .ifBlank { latest?.displayName?.takeIf { it.isNotBlank() } ?: "جهات الاتصال العامة" }

            repository.markSuggestedReplySelected(
                externalMessageId = activeExtId,
                replyText = replyText,
            )
            if (repository.getContactPreference(contactKey) == null) {
                repository.upsertContactPreference(
                    ContactPreferenceEntity(
                        normalizedPhone = contactKey,
                        displayName = displayName,
                        preferredTone = category.mappedTone,
                    ),
                )
            }
            repository.recordCategorySelection(
                normalizedPhone = contactKey,
                displayName = displayName,
                category = category.displayNameAr,
                preferredTone = category.mappedTone,
            )
            repository.logSentMessage(
                MessageHistoryEntity(
                    normalizedPhone = contactKey,
                    contactName = displayName,
                    messageBody = replyText,
                    platform = latest?.platform ?: MessagingPlatform.BOTH,
                    sourceType = MessageSourceType.MANUAL_SUGGESTION,
                    tone = category.mappedTone,
                    category = category.displayNameAr,
                ),
            )
            bannerFlow.value = "تم نسخ الرد للحافظة وتسجيل تفضيل «${category.displayNameAr}»"
        }
    }

    fun clearBanner() {
        bannerFlow.value = null
    }

    companion object {
        private const val GENERAL_CONTACT_KEY = "_general_"
    }
}
