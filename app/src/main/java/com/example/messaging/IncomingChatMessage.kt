package com.example.messaging

import android.app.PendingIntent
import android.app.RemoteInput
import com.example.data.model.MessagingPlatform

/**
 * نموذج يمثل رسالة دردشة واردة تم التقاطها وتحليلها لحظياً
 */
data class IncomingChatMessage(
    val id: String,
    val sourcePackage: String,
    val appNameAr: String,
    val platform: MessagingPlatform,
    val rawSender: String,
    val displayName: String,
    val normalizedPhone: String,
    val messageBody: String,
    val receivedAt: Long = System.currentTimeMillis(),
    val replyPendingIntent: PendingIntent? = null,
    val remoteInput: RemoteInput? = null,
    val replyInputKey: String? = null,
) {
    val canDirectReplyViaNotification: Boolean
        get() = replyPendingIntent != null && remoteInput != null && !replyInputKey.isNullOrBlank()
}

/**
 * سجل لحظي في الذاكرة لعمليات الرد الآلي أو التصفية الأخيرة
 */
data class MessagingActivityEvent(
    val title: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis(),
)
