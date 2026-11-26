package com.example.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.LabiqApplication
import com.example.messaging.IncomingChatMessage
import com.example.messaging.MessageFilter
import com.example.messaging.MessageFilterResult
import com.example.messaging.NotificationMessageParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * خدمة الاستماع لإشعارات تطبيقات الدردشة (واتساب، SMS، تيليجرام، وغيرها):
 * - تستخرج اسم المرسل وآخر رسالة واردة بدقة.
 * - تتجاهل رموز التحقق (OTP) والرسائل البنكية والملصقات الفارغة تلقائياً.
 * - تحفظ آخر رسالة واردة في الذاكرة اللحظية للتطبيق، وتمررها لمحرك الرد الآلي.
 */
class LabiqNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    override fun onListenerDisconnected() {
        isConnected = false
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        isConnected = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val payload = NotificationMessageParser.extract(sbn, packageName) ?: return
        val app = applicationContext as? LabiqApplication ?: return

        when (val filterResult = MessageFilter.evaluate(payload.rawSender, payload.messageBody)) {
            is MessageFilterResult.Ignored -> {
                app.incomingMessageStore.recordActivity(
                    title = "تم تجاهل إشعار من ${payload.rawSender}",
                    detail = "السبب: ${filterResult.reason.labelAr}",
                )
                return
            }
            MessageFilterResult.Accepted -> Unit
        }

        serviceScope.launch {
            val matched = app.contactMatcher.resolveIncomingSender(payload.rawSender)
            val resolvedName = matched?.displayName?.ifBlank { payload.rawSender } ?: payload.rawSender
            val resolvedPhone = matched?.normalizedPhone?.ifBlank {
                app.contactMatcher.normalizePhone(payload.rawSender)
            } ?: app.contactMatcher.normalizePhone(payload.rawSender)

            val signature = "${payload.packageName}|$resolvedPhone|${payload.messageBody}"
            val currentLatest = app.incomingMessageStore.latestMessage.value
            if (currentLatest != null &&
                "${currentLatest.sourcePackage}|${currentLatest.normalizedPhone}|${currentLatest.messageBody}" == signature &&
                kotlin.math.abs(payload.timestamp - currentLatest.receivedAt) < DUPLICATE_EVENT_WINDOW_MS
            ) {
                return@launch
            }

            val incomingMessage = IncomingChatMessage(
                id = "${payload.packageName}_${payload.timestamp}_${resolvedPhone.hashCode()}",
                sourcePackage = payload.packageName,
                appNameAr = payload.appInfo.appNameAr,
                platform = payload.appInfo.platform,
                rawSender = payload.rawSender,
                displayName = resolvedName,
                normalizedPhone = resolvedPhone,
                messageBody = payload.messageBody,
                receivedAt = payload.timestamp,
                replyPendingIntent = payload.replyPendingIntent,
                remoteInput = payload.remoteInput,
                replyInputKey = payload.replyInputKey,
            )

            app.incomingMessageStore.publishIncomingMessage(incomingMessage)
            app.repository.saveIncomingMessageLog(incomingMessage)
            app.autoReplyEngine.processIncomingMessage(incomingMessage)
        }
    }

    companion object {
        private const val DUPLICATE_EVENT_WINDOW_MS = 3_000L

        @Volatile
        var isConnected: Boolean = false
            private set
    }
}
