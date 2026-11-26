package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit

/**
 * جدول قواعد "نبض الود":
 * لتذكير وإرسال رسائل ودّية دورية للأهل والأصدقاء والأحباب مع دعم التنويع الذكي
 * والإيقاف المؤقت.
 */
@Entity(
    tableName = "nudge_rules",
    indices = [
        Index(value = ["normalizedPhone"]),
        Index(value = ["isPaused", "nextTriggerAt"]),
    ],
)
data class NudgeRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val phoneNumber: String,
    val normalizedPhone: String,
    val contactName: String,
    val relationshipCategory: RelationshipCategory = RelationshipCategory.FAMILY,
    val platform: MessagingPlatform = MessagingPlatform.WHATSAPP,
    val repeatInterval: Int = 1,
    val repeatUnit: RepeatUnit = RepeatUnit.WEEKS,
    val scheduledHour: Int = 10,
    val scheduledMinute: Int = 0,
    val messageType: NudgeMessageType = NudgeMessageType.CHECK_IN,
    val customMessageText: String? = null,
    val smartVariationEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val nextTriggerAt: Long = 0L,
    val lastSentAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
