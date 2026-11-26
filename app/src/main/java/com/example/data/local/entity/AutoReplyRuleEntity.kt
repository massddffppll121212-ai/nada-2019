package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.DelayUnit
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyTone

/**
 * جدول قواعد الرد الآلي الذكي:
 * يحدد القاعدة المرتبطة برقم الهاتف والمنصة (SMS أو واتساب أو كلاهما)،
 * النبرة المختارة، زمن التأخير (ثوانٍ/دقائق/ساعات)، ملاحظة اختيارية، وحالة التفعيل.
 */
@Entity(
    tableName = "auto_reply_rules",
    indices = [
        Index(value = ["normalizedPhone"]),
        Index(value = ["isEnabled"]),
    ],
)
data class AutoReplyRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val phoneNumber: String,
    val normalizedPhone: String,
    val contactName: String = "",
    val platform: MessagingPlatform = MessagingPlatform.BOTH,
    val tone: ReplyTone = ReplyTone.DIPLOMATIC,
    val delayValue: Int = 15,
    val delayUnit: DelayUnit = DelayUnit.SECONDS,
    val optionalNote: String? = null,
    val isEnabled: Boolean = true,
    val isAudioReply: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    /**
     * يحول زمن التأخير المضبوط إلى ميلي ثانية لتوقيت التنفيذ
     */
    fun delayInMillis(): Long = delayValue.coerceAtLeast(0).toLong() * delayUnit.millisMultiplier
}
