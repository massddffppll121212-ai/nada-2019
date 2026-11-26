package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyTone

/**
 * جدول سجل الرسائل المرسلة:
 * يُحفظ فيه جميع الرسائل المرسلة مع الاستعلام السريع عن آخر ٣ رسائل لكل شخص
 * لتجنب التكرار الحرفي في الردود الآلية ورسائل نبض الود.
 */
@Entity(
    tableName = "message_history",
    indices = [
        Index(value = ["normalizedPhone", "sentAt"]),
    ],
)
data class MessageHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val normalizedPhone: String,
    val contactName: String = "",
    val messageBody: String,
    val platform: MessagingPlatform,
    val sourceType: MessageSourceType,
    val tone: ReplyTone,
    val category: String? = null,
    val sentAt: Long = System.currentTimeMillis(),
)
