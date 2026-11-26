package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.LabiqApplication
import com.example.data.model.MessagingPlatform
import com.example.messaging.IncomingChatMessage
import com.example.messaging.MessageFilter
import com.example.messaging.MessageFilterResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * مستقبل رسائل SMS الواردة:
 * يستخرج رقم المرسل ونص الرسالة الكاملة، يصفّي رموز OTP والرسائل البنكية،
 * ويحفظ الرسالة في الذاكرة اللحظية ويمررها لمحرك الرد الآلي.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val groupedBySender = messages.groupBy { it.displayOriginatingAddress.orEmpty().trim() }
        val app = context.applicationContext as? LabiqApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                for ((rawSender, parts) in groupedBySender) {
                    val fullBody = parts.joinToString(separator = "") { it.displayMessageBody.orEmpty() }.trim()
                    if (rawSender.isEmpty() || fullBody.isEmpty()) continue

                    when (val filter = MessageFilter.evaluate(rawSender, fullBody)) {
                        is MessageFilterResult.Ignored -> {
                            app.incomingMessageStore.recordActivity(
                                title = "تم تجاهل SMS من $rawSender",
                                detail = "السبب: ${filter.reason.labelAr}",
                            )
                            continue
                        }
                        MessageFilterResult.Accepted -> Unit
                    }

                    val matched = app.contactMatcher.findContactByPhone(rawSender)
                    val normalizedPhone = matched?.normalizedPhone
                        ?: app.contactMatcher.normalizePhone(rawSender)
                    val displayName = matched?.displayName ?: rawSender
                    val timestamp = parts.lastOrNull()?.timestampMillis ?: System.currentTimeMillis()

                    val incoming = IncomingChatMessage(
                        id = "sms_${timestamp}_${normalizedPhone.hashCode()}",
                        sourcePackage = "com.android.mms",
                        appNameAr = "رسائل SMS",
                        platform = MessagingPlatform.SMS,
                        rawSender = rawSender,
                        displayName = displayName,
                        normalizedPhone = normalizedPhone,
                        messageBody = fullBody,
                        receivedAt = timestamp,
                    )
                    app.incomingMessageStore.publishIncomingMessage(incoming)
                    app.repository.saveIncomingMessageLog(incoming)
                    app.autoReplyEngine.processIncomingMessage(incoming)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
