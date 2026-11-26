package com.example.data.repository

import com.example.data.local.LabiqDatabase
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.local.entity.IncomingMessageLogEntity
import com.example.data.local.entity.IncomingMessageWithSuggestions
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.local.entity.SuggestedReplyLogEntity
import com.example.data.model.MessagingPlatform
import com.example.data.model.RelationshipCategory
import com.example.data.model.ReplyTone
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * مستودع البيانات الموحد لتطبيق لَبِق:
 * يفصل طبقة قاعدة البيانات عن واجهة المستخدم والخدمات الخلفية.
 */
class LabiqRepository(private val database: LabiqDatabase) {

    private val contactPreferenceDao = database.contactPreferenceDao()
    private val autoReplyRuleDao = database.autoReplyRuleDao()
    private val nudgeRuleDao = database.nudgeRuleDao()
    private val messageHistoryDao = database.messageHistoryDao()
    private val incomingMessageLogDao = database.incomingMessageLogDao()

    // --- تفضيلات جهات الاتصال ---
    val allContactPreferences: Flow<List<ContactPreferenceEntity>> =
        contactPreferenceDao.observeAllPreferences()

    fun observeContactPreference(normalizedPhone: String): Flow<ContactPreferenceEntity?> =
        contactPreferenceDao.observeByPhone(normalizedPhone)

    suspend fun getContactPreference(normalizedPhone: String): ContactPreferenceEntity? =
        contactPreferenceDao.getByPhone(normalizedPhone)

    suspend fun upsertContactPreference(preference: ContactPreferenceEntity) =
        contactPreferenceDao.upsert(preference)

    suspend fun recordCategorySelection(
        normalizedPhone: String,
        displayName: String,
        category: String,
        preferredTone: ReplyTone? = null,
    ) = contactPreferenceDao.recordCategorySelection(
        normalizedPhone = normalizedPhone,
        displayName = displayName,
        category = category,
        preferredTone = preferredTone,
    )

    suspend fun updateContactPreferredTone(normalizedPhone: String, tone: ReplyTone) =
        contactPreferenceDao.updatePreferredTone(normalizedPhone, tone)

    suspend fun deleteContactPreference(normalizedPhone: String) =
        contactPreferenceDao.deleteByPhone(normalizedPhone)

    // --- قواعد الرد الآلي ---
    val allAutoReplyRules: Flow<List<AutoReplyRuleEntity>> =
        autoReplyRuleDao.observeAllRules()

    val enabledAutoReplyRules: Flow<List<AutoReplyRuleEntity>> =
        autoReplyRuleDao.observeEnabledRules()

    suspend fun getActiveAutoReplyRulesForPhone(normalizedPhone: String): List<AutoReplyRuleEntity> =
        autoReplyRuleDao.getActiveRulesForPhone(normalizedPhone)

    suspend fun getEnabledAutoReplyRulesSync(): List<AutoReplyRuleEntity> =
        autoReplyRuleDao.getEnabledRulesSync()

    suspend fun saveAutoReplyRule(rule: AutoReplyRuleEntity): Long =
        autoReplyRuleDao.insert(rule)

    suspend fun setAutoReplyEnabled(id: Long, enabled: Boolean) =
        autoReplyRuleDao.setEnabled(id, enabled)

    suspend fun deleteAutoReplyRule(id: Long) =
        autoReplyRuleDao.deleteById(id)

    // --- قواعد نبض الود ---
    val allNudgeRules: Flow<List<NudgeRuleEntity>> =
        nudgeRuleDao.observeAllRules()

    fun observeNudgesByCategory(category: RelationshipCategory): Flow<List<NudgeRuleEntity>> =
        nudgeRuleDao.observeByCategory(category)

    suspend fun getDueNudgeRulesSync(nowMillis: Long = System.currentTimeMillis()): List<NudgeRuleEntity> =
        nudgeRuleDao.getDueActiveRulesSync(nowMillis)

    suspend fun getNudgeRuleById(id: Long): NudgeRuleEntity? =
        nudgeRuleDao.getRuleById(id)

    suspend fun saveNudgeRule(rule: NudgeRuleEntity): Long =
        nudgeRuleDao.insert(rule)

    suspend fun updateNudgeRule(rule: NudgeRuleEntity) =
        nudgeRuleDao.update(rule)

    suspend fun setNudgePaused(id: Long, paused: Boolean) =
        nudgeRuleDao.setPaused(id, paused)

    suspend fun markNudgeTriggered(id: Long, sentAt: Long, nextTriggerAt: Long) =
        nudgeRuleDao.markTriggered(id, sentAt, nextTriggerAt)

    suspend fun deleteNudgeRule(id: Long) =
        nudgeRuleDao.deleteById(id)

    // --- سجل الرسائل ومنع التكرار ---
    val allMessageHistory: Flow<List<MessageHistoryEntity>> =
        messageHistoryDao.observeAllHistory()

    fun observeLastThreeMessages(normalizedPhone: String): Flow<List<MessageHistoryEntity>> =
        messageHistoryDao.observeRecentForContact(normalizedPhone, limit = 3)

    suspend fun getLastThreeMessagesSync(normalizedPhone: String): List<MessageHistoryEntity> =
        messageHistoryDao.getLastThreeForContactSync(normalizedPhone)

    suspend fun logSentMessage(entry: MessageHistoryEntity): Long =
        messageHistoryDao.insert(entry)

    /**
     * يتحقق مما إذا كانت الرسالة المقترحة مطابقة حرفياً لأي من آخر ٣ رسائل مرسلة لنفس الشخص
     * بعد تجاهل الفوارق الشكلية في المسافات والتشكيل وعلامات الترقيم.
     */
    suspend fun isLiteralDuplicateForContact(
        normalizedPhone: String,
        candidateText: String,
    ): Boolean {
        val candidateClean = normalizeArabicForComparison(candidateText)
        if (candidateClean.isEmpty()) return false
        val recentBodies = messageHistoryDao.getRecentBodiesForContactSync(normalizedPhone, limit = 3)
        return recentBodies.any { normalizeArabicForComparison(it) == candidateClean }
    }

    // --- سجل الرسائل الواردة والردود المقترحة (Room) ---
    val incomingMessagesWithSuggestions: Flow<List<IncomingMessageWithSuggestions>> =
        incomingMessageLogDao.observeRecentWithSuggestions(limit = 50)

    fun searchIncomingMessagesWithSuggestions(query: String): Flow<List<IncomingMessageWithSuggestions>> {
        val clean = query.trim()
        return if (clean.isEmpty()) {
            incomingMessagesWithSuggestions
        } else {
            incomingMessageLogDao.searchWithSuggestions(clean, limit = 50)
        }
    }

    suspend fun getIncomingLogWithSuggestionsById(id: Long): IncomingMessageWithSuggestions? =
        incomingMessageLogDao.getWithSuggestionsById(id)

    suspend fun saveIncomingMessageLog(incoming: IncomingChatMessage): Long {
        return incomingMessageLogDao.upsertIncomingMessage(
            IncomingMessageLogEntity(
                externalMessageId = incoming.id,
                normalizedPhone = incoming.normalizedPhone,
                senderName = incoming.displayName,
                appNameAr = incoming.appNameAr,
                platform = incoming.platform,
                messageBody = incoming.messageBody,
                receivedAt = incoming.receivedAt,
            ),
        )
    }

    suspend fun saveIncomingAnalysisAndSuggestions(
        externalMessageId: String,
        senderName: String,
        normalizedPhone: String,
        appNameAr: String,
        platform: MessagingPlatform,
        messageBody: String,
        receivedAt: Long,
        detectedDialect: String?,
        messageAnalysis: String?,
        isAiAnalyzed: Boolean,
        groupedReplies: List<CategorizedReplyGroup>,
    ): Long {
        val now = System.currentTimeMillis()
        return incomingMessageLogDao.upsertIncomingWithSuggestions(
            entry = IncomingMessageLogEntity(
                externalMessageId = externalMessageId,
                normalizedPhone = normalizedPhone,
                senderName = senderName.ifBlank { "المُرسِل" },
                appNameAr = appNameAr,
                platform = platform,
                messageBody = messageBody,
                detectedDialect = detectedDialect?.takeIf { it.isNotBlank() },
                messageAnalysis = messageAnalysis?.takeIf { it.isNotBlank() },
                isAiAnalyzed = isAiAnalyzed,
                receivedAt = receivedAt,
                analyzedAt = if (isAiAnalyzed) now else null,
            ),
            suggestionsBuilder = { incomingId ->
                var order = 0
                groupedReplies.flatMap { group ->
                    group.replies.map { replyText ->
                        SuggestedReplyLogEntity(
                            incomingMessageLogId = incomingId,
                            category = group.category,
                            replyText = replyText,
                            isAiGenerated = isAiAnalyzed,
                            isSelected = false,
                            displayOrder = order++,
                            createdAt = now,
                        )
                    }
                }
            },
        )
    }

    suspend fun markSuggestedReplySelected(
        externalMessageId: String?,
        replyText: String,
    ) {
        if (externalMessageId.isNullOrBlank()) return
        val existing = incomingMessageLogDao.getByExternalId(externalMessageId) ?: return
        incomingMessageLogDao.markSuggestionSelectedByText(
            incomingId = existing.id,
            replyText = replyText,
        )
    }

    suspend fun markSuggestedReplySelectedById(replyId: Long) {
        incomingMessageLogDao.markSuggestionSelected(replyId)
    }

    suspend fun deleteIncomingMessageLog(id: Long) {
        incomingMessageLogDao.deleteIncomingById(id)
    }

    suspend fun clearAllData() {
        contactPreferenceDao.deleteAll()
        autoReplyRuleDao.deleteAll()
        nudgeRuleDao.deleteAll()
        messageHistoryDao.clearAll()
        incomingMessageLogDao.clearAll()
    }

    private fun normalizeArabicForComparison(text: String): String {
        return text
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "") // إزالة التشكيل
            .replace(Regex("[\\p{Punct}،؛؟]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }
}
