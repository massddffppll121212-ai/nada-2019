package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.MessagingPlatform

/**
 * جدول سجل الرسائل الواردة في قاعدة بيانات Room:
 * يحفظ كل رسالة واردة مع تفاصيل المرسل، المنصة، ونتيجة التحليل السياقي واللهجة من Gemini
 * لتمكين المستخدم من الرجوع إليها ومراجعتها لاحقاً.
 */
@Entity(
    tableName = "incoming_message_logs",
    indices = [
        Index(value = ["externalMessageId"], unique = true),
        Index(value = ["receivedAt"]),
        Index(value = ["normalizedPhone", "receivedAt"]),
    ],
)
data class IncomingMessageLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val externalMessageId: String,
    val normalizedPhone: String = "",
    val senderName: String,
    val appNameAr: String = "",
    val platform: MessagingPlatform = MessagingPlatform.BOTH,
    val messageBody: String,
    val detectedDialect: String? = null,
    val messageAnalysis: String? = null,
    val isAiAnalyzed: Boolean = false,
    val receivedAt: Long = System.currentTimeMillis(),
    val analyzedAt: Long? = null,
)
