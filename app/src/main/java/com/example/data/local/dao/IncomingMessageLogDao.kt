package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.IncomingMessageLogEntity
import com.example.data.local.entity.IncomingMessageWithSuggestions
import com.example.data.local.entity.SuggestedReplyLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomingMessageLogDao {

    @Transaction
    @Query("SELECT * FROM incoming_message_logs ORDER BY receivedAt DESC LIMIT :limit")
    fun observeRecentWithSuggestions(limit: Int = 50): Flow<List<IncomingMessageWithSuggestions>>

    @Transaction
    @Query(
        """
        SELECT * FROM incoming_message_logs
        WHERE senderName LIKE '%' || :query || '%'
           OR messageBody LIKE '%' || :query || '%'
           OR normalizedPhone LIKE '%' || :query || '%'
        ORDER BY receivedAt DESC
        LIMIT :limit
        """
    )
    fun searchWithSuggestions(query: String, limit: Int = 50): Flow<List<IncomingMessageWithSuggestions>>

    @Transaction
    @Query("SELECT * FROM incoming_message_logs WHERE id = :id")
    suspend fun getWithSuggestionsById(id: Long): IncomingMessageWithSuggestions?

    @Query("SELECT * FROM incoming_message_logs WHERE externalMessageId = :externalId LIMIT 1")
    suspend fun getByExternalId(externalId: String): IncomingMessageLogEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIncoming(entry: IncomingMessageLogEntity): Long

    @Update
    suspend fun updateIncoming(entry: IncomingMessageLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuggestedReplies(replies: List<SuggestedReplyLogEntity>)

    @Query("DELETE FROM suggested_reply_logs WHERE incomingMessageLogId = :incomingId")
    suspend fun deleteSuggestionsForIncoming(incomingId: Long)

    @Query("UPDATE suggested_reply_logs SET isSelected = 1, selectedAt = :selectedAt WHERE id = :replyId")
    suspend fun markSuggestionSelected(replyId: Long, selectedAt: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE suggested_reply_logs
        SET isSelected = 1, selectedAt = :selectedAt
        WHERE incomingMessageLogId = :incomingId AND replyText = :replyText
        """
    )
    suspend fun markSuggestionSelectedByText(
        incomingId: Long,
        replyText: String,
        selectedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM incoming_message_logs WHERE id = :id")
    suspend fun deleteIncomingById(id: Long)

    @Query("DELETE FROM incoming_message_logs")
    suspend fun clearAll()

    @Transaction
    suspend fun upsertIncomingMessage(entry: IncomingMessageLogEntity): Long {
        val existing = getByExternalId(entry.externalMessageId)
        return if (existing == null) {
            insertIncoming(entry)
        } else {
            val merged = existing.copy(
                normalizedPhone = entry.normalizedPhone.ifBlank { existing.normalizedPhone },
                senderName = entry.senderName.ifBlank { existing.senderName },
                appNameAr = entry.appNameAr.ifBlank { existing.appNameAr },
                platform = entry.platform,
                messageBody = entry.messageBody,
                detectedDialect = entry.detectedDialect ?: existing.detectedDialect,
                messageAnalysis = entry.messageAnalysis ?: existing.messageAnalysis,
                isAiAnalyzed = entry.isAiAnalyzed || existing.isAiAnalyzed,
                analyzedAt = entry.analyzedAt ?: existing.analyzedAt,
            )
            updateIncoming(merged)
            existing.id
        }
    }

    @Transaction
    suspend fun upsertIncomingWithSuggestions(
        entry: IncomingMessageLogEntity,
        suggestionsBuilder: (incomingId: Long) -> List<SuggestedReplyLogEntity>,
    ): Long {
        val incomingId = upsertIncomingMessage(entry)
        val newSuggestions = suggestionsBuilder(incomingId)
        if (newSuggestions.isNotEmpty()) {
            deleteSuggestionsForIncoming(incomingId)
            insertSuggestedReplies(newSuggestions)
        }
        return incomingId
    }
}
