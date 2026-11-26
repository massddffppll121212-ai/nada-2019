package com.example.messaging

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/**
 * بيانات أولية مستخرجة من إشعار الدردشة قبل التصفية ومطابقة جهة الاتصال
 */
data class ExtractedNotificationPayload(
    val packageName: String,
    val appInfo: ChatAppInfo,
    val rawSender: String,
    val messageBody: String,
    val timestamp: Long,
    val replyPendingIntent: PendingIntent?,
    val remoteInput: RemoteInput?,
    val replyInputKey: String?,
)

/**
 * محلل إشعارات الدردشة:
 * يستخرج اسم المرسل وآخر رسالة واردة بدقة من MessagingStyle أو حقول الإشعار القياسية
 * مع استخراج إمكانية الرد المباشر (RemoteInput) إن وجدت.
 */
object NotificationMessageParser {

    fun extract(sbn: StatusBarNotification, ownPackageName: String): ExtractedNotificationPayload? {
        val pkg = sbn.packageName ?: return null
        if (pkg == ownPackageName) return null

        val notification = sbn.notification ?: return null
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return null

        val appInfo = SupportedChatApps.resolve(pkg, notification.category) ?: return null
        val extras = notification.extras ?: return null

        // تجاهل إشعارات ملخص المجموعات التي لا تحمل رسالة مفردة واضحة
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0

        var extractedSender: String? = null
        var extractedBody: String? = null
        var messageTimestamp = sbn.postTime

        // الأولوية 1: MessagingStyle لاستخراج آخر رسالة واسم مرسلها بدقة
        val messagingStyle = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)
        if (messagingStyle != null) {
            val userDisplayName = messagingStyle.user.name?.toString()?.trim()
            val lastIncoming = messagingStyle.messages.lastOrNull { msg ->
                val senderName = msg.person?.name?.toString()?.trim()
                val text = msg.text?.toString()?.trim().orEmpty()
                text.isNotEmpty() && (userDisplayName == null || senderName != userDisplayName)
            } ?: messagingStyle.messages.lastOrNull()

            if (lastIncoming != null) {
                extractedBody = lastIncoming.text?.toString()?.trim()
                val personName = lastIncoming.person?.name?.toString()?.trim()
                val convTitle = messagingStyle.conversationTitle?.toString()?.trim()
                extractedSender = when {
                    !convTitle.isNullOrBlank() && !personName.isNullOrBlank() && convTitle != personName ->
                        personName
                    !personName.isNullOrBlank() -> personName
                    !convTitle.isNullOrBlank() -> convTitle
                    else -> null
                }
                if (lastIncoming.timestamp > 0L) {
                    messageTimestamp = lastIncoming.timestamp
                }
            }
        }

        // الأولوية 2: الحقول التقليدية (EXTRA_TITLE / EXTRA_BIG_TEXT / EXTRA_TEXT_LINES / EXTRA_TEXT)
        if (extractedSender.isNullOrBlank()) {
            extractedSender = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        }

        if (extractedBody.isNullOrBlank()) {
            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            val lastLine = textLines?.lastOrNull()?.toString()?.trim()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            val plainText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            extractedBody = when {
                !lastLine.isNullOrBlank() -> lastLine
                !bigText.isNullOrBlank() && !isGroupSummary -> bigText
                !plainText.isNullOrBlank() -> plainText
                else -> null
            }
        }

        val sender = extractedSender?.trim().orEmpty()
        val body = extractedBody?.trim().orEmpty()
        if (sender.isEmpty() || body.isEmpty()) return null
        if (isGroupSummary && body.matches(Regex("^\\d+\\s+(?:رسائل|رسالة|messages?|new messages?).*", RegexOption.IGNORE_CASE))) {
            return null
        }

        // استخراج إجراء الرد المباشر عبر RemoteInput
        val replyAction = notification.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true && action.actionIntent != null
        }
        val remoteInput = replyAction?.remoteInputs?.firstOrNull()

        return ExtractedNotificationPayload(
            packageName = pkg,
            appInfo = appInfo,
            rawSender = sender,
            messageBody = body,
            timestamp = messageTimestamp,
            replyPendingIntent = replyAction?.actionIntent,
            remoteInput = remoteInput,
            replyInputKey = remoteInput?.resultKey,
        )
    }
}
