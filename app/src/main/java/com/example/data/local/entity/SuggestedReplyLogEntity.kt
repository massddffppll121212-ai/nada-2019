package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ReplyStyleCategory

/**
 * جدول الردود المقترحة المرتبط بكل رسالة واردة في Room:
 * يُحفظ فيه نص كل رد مقترح مع تصنيفه اللوني، وما إذا كان صادراً عن Gemini أو تم اختياره ونسخه من قبل المستخدم،
 * مع حذف تلقائي متسلسل (CASCADE) عند حذف الرسالة الواردة المرتبطة به.
 */
@Entity(
    tableName = "suggested_reply_logs",
    foreignKeys = [
        ForeignKey(
            entity = IncomingMessageLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["incomingMessageLogId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["incomingMessageLogId", "displayOrder"]),
    ],
)
data class SuggestedReplyLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val incomingMessageLogId: Long,
    val category: ReplyStyleCategory,
    val replyText: String,
    val isAiGenerated: Boolean = true,
    val isSelected: Boolean = false,
    val displayOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val selectedAt: Long? = null,
)
