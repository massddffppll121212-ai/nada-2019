package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/**
 * علاقة Room تجمع الرسالة الواردة مع كافة الردود المقترحة المرتبطة بها مرتبةً للعرض.
 */
data class IncomingMessageWithSuggestions(
    @Embedded
    val incomingMessage: IncomingMessageLogEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "incomingMessageLogId",
    )
    val suggestedReplies: List<SuggestedReplyLogEntity>,
) {
    val orderedSuggestions: List<SuggestedReplyLogEntity>
        get() = suggestedReplies.sortedBy { it.displayOrder }
}
