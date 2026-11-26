package com.example.messaging

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput as CompatRemoteInput
import androidx.core.content.ContextCompat
import com.example.LabiqApplication
import com.example.ai.AiEngineResponse
import com.example.ai.AiReplyEngine
import com.example.contacts.ContactMatcher
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.repository.LabiqRepository
import com.example.data.settings.LabiqSettings
import com.example.data.settings.LabiqSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * محرك الرد الآلي الذكي (SMS وواتساب):
 * - يلتزم بالمفتاح الشامل (Master Switch) ويعمل حصراً على SMS وواتساب.
 * - يدعم خيار الرد الصوتي بالذكاء الاصطناعي (Text-to-Speech) وتحويل الردود لصوت مسموع.
 * - يطبق فترة تهدئة (Cooldown 5 دقائق) ويدمج الرسائل المتتالية من نفس الشخص.
 * - يدعم درع الطوارئ (Emergency Shield) لإيقاف الرد الآلي عند رصد خطر أو حالة صحية طارئة.
 * - يعرض إشعار معاينة وتنبؤ فورياً مع أزرار تفاعلية حقيقية: [إرسال الآن] - [تعديل] - [إلغاء].
 */
class AutoReplyEngine(
    private val context: Context,
    private val repository: LabiqRepository,
    private val contactMatcher: ContactMatcher,
    private val replyGenerator: SmartReplyGenerator,
    private val incomingStore: IncomingMessageStore,
    private val aiEngine: AiReplyEngine,
    private val settingsRepository: LabiqSettingsRepository? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pendingJobs = ConcurrentHashMap<String, Job>()
    private val pendingReplies = ConcurrentHashMap<Long, PendingAutoReply>()
    private val lastAutoReplyTimestamps = ConcurrentHashMap<String, Long>()
    private val bufferedMessages = ConcurrentHashMap<String, MutableList<String>>()
    private var tts: TextToSpeech? = null

    init {
        runCatching {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.forLanguageTag("ar")
                }
            }
        }
    }

    data class PendingAutoReply(
        val jobKey: String,
        val notificationId: Int,
        val message: IncomingChatMessage,
        val rule: AutoReplyRuleEntity,
        val replyText: String,
    )

    fun processIncomingMessage(message: IncomingChatMessage): Boolean {
        // حصر التشغيل على SMS وواتساب (الرسمي والأعمال) فقط
        if (message.platform != MessagingPlatform.SMS &&
            !message.platform.isWhatsAppFamily &&
            message.platform != MessagingPlatform.BOTH
        ) {
            return false
        }

        val phoneKey = message.normalizedPhone.ifBlank { message.rawSender }

        // فحص فترة التهدئة (Cooldown 5 دقائق = 300,000 مللي ثانية) لمنع الحلقات اللانهائية
        val lastTime = lastAutoReplyTimestamps[phoneKey] ?: 0L
        val now = System.currentTimeMillis()
        if (now - lastTime < COOLDOWN_DURATION_MS) {
            incomingStore.recordActivity(
                title = "تم تجاهل الرد الآلي مؤقتاً (فترة التهدئة)",
                detail = "المرسل: ${message.displayName} ضمن نافذة الـ 5 دقائق للتهدئة",
            )
            return false
        }

        val jobKey = "${phoneKey}_${message.platform.name}"
        pendingJobs[jobKey]?.cancel()

        val messageList = bufferedMessages.getOrPut(jobKey) { mutableListOf() }
        synchronized(messageList) {
            messageList.add(message.messageBody)
        }

        val job = scope.launch {
            val settings = settingsRepository?.currentSettings() ?: LabiqSettings(masterEnabled = true)
            if (!settings.masterEnabled) {
                bufferedMessages.remove(jobKey)
                return@launch
            }

            val rules = repository.getEnabledAutoReplyRulesSync()
            val matchedRule = findMatchingRule(rules, message)
            if (matchedRule == null) {
                bufferedMessages.remove(jobKey)
                return@launch
            }

            // نافذة دمج الرسائل المتتالية من نفس الشخص خلال ثانيتين
            delay(MERGE_WINDOW_MS)
            val mergedBody = synchronized(messageList) {
                val combined = messageList.distinct().joinToString(" | ")
                messageList.clear()
                combined
            }.ifBlank { message.messageBody }

            val lastThree = repository.getLastThreeMessagesSync(matchedRule.normalizedPhone)
                .map { it.messageBody }

            val aiResponse = aiEngine.generateAutoReply(
                incomingMessage = mergedBody,
                senderName = message.displayName,
                tone = matchedRule.tone,
                optionalNote = matchedRule.optionalNote,
                recentSentMessages = lastThree,
                preferredDialect = settings.defaultDialect,
            )

            when (aiResponse) {
                is AiEngineResponse.AutoReplySuccess -> {
                    if (aiResponse.emergency && settings.emergencyShieldEnabled) {
                        postEmergencyAlertNotification(context, message.displayName, aiResponse.emergencyReason)
                        incomingStore.recordActivity(
                            title = "تفعيل درع الطوارئ لـ ${message.displayName}",
                            detail = aiResponse.emergencyReason ?: "تم رصد حالة طارئة وإيقاف الرد الآلي",
                        )
                        return@launch
                    }

                    val replyText = aiResponse.autoReplyText.ifBlank {
                        replyGenerator.generateAutoReplyText(
                            senderName = message.displayName,
                            incomingBody = mergedBody,
                            tone = matchedRule.tone,
                            optionalNote = matchedRule.optionalNote,
                            recentSentMessages = lastThree,
                        )
                    }

                    scheduleAndPreviewReply(
                        jobKey = jobKey,
                        phoneKey = phoneKey,
                        message = message.copy(messageBody = mergedBody),
                        rule = matchedRule,
                        replyText = replyText,
                    )
                }
                else -> {
                    val fallbackText = replyGenerator.generateAutoReplyText(
                        senderName = message.displayName,
                        incomingBody = mergedBody,
                        tone = matchedRule.tone,
                        optionalNote = matchedRule.optionalNote,
                        recentSentMessages = lastThree,
                    )
                    scheduleAndPreviewReply(
                        jobKey = jobKey,
                        phoneKey = phoneKey,
                        message = message.copy(messageBody = mergedBody),
                        rule = matchedRule,
                        replyText = fallbackText,
                    )
                }
            }
        }
        pendingJobs[jobKey] = job
        return true
    }

    private suspend fun scheduleAndPreviewReply(
        jobKey: String,
        phoneKey: String,
        message: IncomingChatMessage,
        rule: AutoReplyRuleEntity,
        replyText: String,
    ) {
        val delayMs = rule.delayInMillis()
        val notificationId = PREVIEW_NOTIFICATION_BASE_ID + rule.id.toInt()
        lastAutoReplyTimestamps[phoneKey] = System.currentTimeMillis()
        pendingReplies[rule.id] = PendingAutoReply(
            jobKey = jobKey,
            notificationId = notificationId,
            message = message,
            rule = rule,
            replyText = replyText,
        )

        postPreviewNotification(
            context = context,
            ruleId = rule.id,
            notificationId = notificationId,
            contactName = message.displayName,
            replyText = replyText,
            delaySeconds = (delayMs / 1000).toInt().coerceAtLeast(1),
        )

        if (delayMs > 0L) {
            delay(delayMs)
        }

        val currentPending = pendingReplies.remove(rule.id) ?: return
        val latestRules = repository.getEnabledAutoReplyRulesSync()
        if (latestRules.none { it.id == rule.id && it.isEnabled }) return

        dismissNotification(notificationId)
        executeDispatch(currentPending.message, currentPending.rule, currentPending.replyText)
    }

    fun sendPendingNow(ruleId: Long, editedReplyText: String? = null) {
        val pending = pendingReplies.remove(ruleId) ?: return
        pendingJobs[pending.jobKey]?.cancel()
        pendingJobs.remove(pending.jobKey)
        dismissNotification(pending.notificationId)

        val finalReply = editedReplyText?.trim()?.takeIf { it.isNotEmpty() } ?: pending.replyText
        scope.launch {
            executeDispatch(pending.message, pending.rule, finalReply)
        }
    }

    fun cancelPendingRule(ruleId: Long) {
        val pending = pendingReplies.remove(ruleId)
        if (pending != null) {
            pendingJobs[pending.jobKey]?.cancel()
            pendingJobs.remove(pending.jobKey)
            dismissNotification(pending.notificationId)
            incomingStore.recordActivity(
                title = "تم إلغاء الرد الآلي لـ ${pending.message.displayName}",
                detail = "تم الإلغاء بواسطة المستخدم من معاينة الإشعار",
            )
        }
    }

    suspend fun executeDispatch(
        message: IncomingChatMessage,
        rule: AutoReplyRuleEntity,
        replyText: String,
    ) {
        if (rule.isAudioReply) {
            runCatching {
                tts?.speak(replyText, TextToSpeech.QUEUE_FLUSH, null, "labiq_audio_${System.currentTimeMillis()}")
            }
            incomingStore.recordActivity(
                title = "توليد وبث الرد الصوتي بالذكاء الاصطناعي لـ ${message.displayName}",
                detail = replyText,
            )
        }

        val dispatched = dispatchReply(message, rule, replyText)
        if (dispatched) {
            repository.logSentMessage(
                MessageHistoryEntity(
                    normalizedPhone = rule.normalizedPhone,
                    contactName = rule.contactName.ifBlank { message.displayName },
                    messageBody = replyText,
                    platform = message.platform,
                    sourceType = MessageSourceType.AUTO_REPLY,
                    tone = rule.tone,
                    category = if (rule.isAudioReply) "رد صوتي ذكي (TTS)" else "رد آلي ذكي - ${message.platform.labelAr}",
                )
            )
            postConfirmationNotification(context, message.displayName, if (rule.isAudioReply) "🔊 [رد صوتي] $replyText" else replyText)
            incomingStore.recordActivity(
                title = "تم إرسال الرد الآلي إلى ${message.displayName}",
                detail = if (rule.isAudioReply) "🔊 رد صوتي ذكي: $replyText" else replyText,
            )
        } else {
            incomingStore.recordActivity(
                title = "تعذّر الإرسال الآلي إلى ${message.displayName}",
                detail = "تحقق من صلاحية SMS أو توفر إشعار الدردشة",
            )
        }
    }

    internal fun findMatchingRule(
        rules: List<AutoReplyRuleEntity>,
        message: IncomingChatMessage,
    ): AutoReplyRuleEntity? {
        return rules.firstOrNull { rule ->
            if (!rule.isEnabled) return@firstOrNull false
            val platformMatches = when (rule.platform) {
                MessagingPlatform.BOTH ->
                    message.platform == MessagingPlatform.SMS || message.platform.isWhatsAppFamily
                MessagingPlatform.SMS ->
                    message.platform == MessagingPlatform.SMS
                MessagingPlatform.WHATSAPP ->
                    message.platform.isWhatsAppFamily
                MessagingPlatform.WHATSAPP_OFFICIAL ->
                    message.platform == MessagingPlatform.WHATSAPP_OFFICIAL ||
                        message.sourcePackage == SupportedChatApps.PACKAGE_WHATSAPP_OFFICIAL
                MessagingPlatform.WHATSAPP_BUSINESS ->
                    message.platform == MessagingPlatform.WHATSAPP_BUSINESS ||
                        message.sourcePackage == SupportedChatApps.PACKAGE_WHATSAPP_BUSINESS
            }
            if (!platformMatches) return@firstOrNull false

            val phoneMatch = contactMatcher.areNumbersEquivalent(rule.normalizedPhone, message.normalizedPhone) ||
                contactMatcher.areNumbersEquivalent(rule.phoneNumber, message.rawSender)
            val nameMatch = rule.contactName.isNotBlank() &&
                rule.contactName.equals(message.displayName, ignoreCase = true)

            phoneMatch || nameMatch
        }
    }

    private fun dispatchReply(
        message: IncomingChatMessage,
        rule: AutoReplyRuleEntity,
        replyText: String,
    ): Boolean {
        if (rule.platform.isWhatsAppFamily || message.platform.isWhatsAppFamily) {
            if (sendViaRemoteInput(message, replyText)) return true
        }

        val targetPhone = message.normalizedPhone.ifBlank { rule.normalizedPhone }
        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasSmsPermission && targetPhone.any { it.isDigit() }) {
            return runCatching {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager?.sendTextMessage(targetPhone, null, replyText, null, null)
                smsManager != null
            }.getOrDefault(false)
        }

        return false
    }

    fun sendViaRemoteInput(message: IncomingChatMessage, replyText: String): Boolean {
        val pendingIntent = message.replyPendingIntent ?: return false
        val remoteInput = message.remoteInput ?: return false
        val inputKey = message.replyInputKey ?: return false

        return runCatching {
            val fillInIntent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(inputKey, replyText)
            }
            android.app.RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillInIntent, bundle)
            pendingIntent.send(context, 0, fillInIntent)
            true
        }.getOrDefault(false)
    }

    private fun dismissNotification(notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.cancel(notificationId)
    }

    private fun postEmergencyAlertNotification(context: Context, contactName: String, reason: String?) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val text = "تم تفعيل درع الطوارئ وإيقاف الرد الآلي لـ $contactName. السبب: ${reason ?: "حالة طارئة تستدعي التدخل البشري"}"
        val notification = NotificationCompat.Builder(context, LabiqApplication.CHANNEL_NUDGE_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("تنبيه عاجل: درع الطوارئ مفعل")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .build()
        manager.notify(7777, notification)
    }

    private fun postPreviewNotification(
        context: Context,
        ruleId: Long,
        notificationId: Int,
        contactName: String,
        replyText: String,
        delaySeconds: Int,
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val sendNowIntent = Intent(context, AutoReplyActionReceiver::class.java).setAction(ACTION_SEND_NOW).apply {
            putExtra(EXTRA_RULE_ID, ruleId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_REPLY_TEXT, replyText)
        }
        val sendNowPending = PendingIntent.getBroadcast(
            context,
            ruleId.toInt() * 10 + 1,
            sendNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val editRemoteInput = CompatRemoteInput.Builder(KEY_EDITED_REPLY)
            .setLabel("عدّل نص الرد ثم أرسل")
            .build()
        val editIntent = Intent(context, AutoReplyActionReceiver::class.java).setAction(ACTION_EDIT_SEND).apply {
            putExtra(EXTRA_RULE_ID, ruleId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
        }
        val editPendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val editPending = PendingIntent.getBroadcast(
            context,
            ruleId.toInt() * 10 + 2,
            editIntent,
            editPendingFlags,
        )
        val editAction = NotificationCompat.Action.Builder(
            com.example.R.mipmap.ic_launcher,
            "تعديل",
            editPending,
        ).addRemoteInput(editRemoteInput).build()

        val cancelIntent = Intent(context, AutoReplyActionReceiver::class.java).setAction(ACTION_CANCEL).apply {
            putExtra(EXTRA_RULE_ID, ruleId)
        }
        val cancelPending = PendingIntent.getBroadcast(
            context,
            ruleId.toInt() * 10 + 3,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val content = "الرد المقترح: «$replyText» (يُرسل خلال $delaySeconds ثانية)"
        val notification = NotificationCompat.Builder(context, LabiqApplication.CHANNEL_SERVICE_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("معاينة الرد الآلي لـ $contactName")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(com.example.R.mipmap.ic_launcher, "إرسال الآن", sendNowPending)
            .addAction(editAction)
            .addAction(com.example.R.mipmap.ic_launcher, "إلغاء", cancelPending)
            .setAutoCancel(true)
            .build()

        manager.notify(notificationId, notification)
    }

    private fun postConfirmationNotification(context: Context, contactName: String, replyText: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val text = "تم إرسال الرد الآلي بنجاح إلى $contactName: «$replyText»"
        val notification = NotificationCompat.Builder(context, LabiqApplication.CHANNEL_SERVICE_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("تأكيد الرد الآلي")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }

    fun cancelAllPending() {
        pendingJobs.values.forEach { it.cancel() }
        pendingJobs.clear()
        pendingReplies.clear()
        bufferedMessages.clear()
    }

    companion object {
        private const val COOLDOWN_DURATION_MS = 5 * 60 * 1000L // 5 دقائق فترة تهدئة
        private const val MERGE_WINDOW_MS = 1_800L // نافذة دمج الرسائل المتتالية
        private const val PREVIEW_NOTIFICATION_BASE_ID = 2_000
        const val ACTION_SEND_NOW = "com.example.action.AUTOREPLY_SEND_NOW"
        const val ACTION_EDIT_SEND = "com.example.action.AUTOREPLY_EDIT_SEND"
        const val ACTION_CANCEL = "com.example.action.AUTOREPLY_CANCEL"
        const val KEY_EDITED_REPLY = "key_edited_reply"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"
        const val EXTRA_REPLY_TEXT = "extra_reply_text"
        const val EXTRA_RULE_ID = "extra_rule_id"
    }
}

/**
 * مستقبل أزرار إشعار الرد الآلي ([إرسال الآن] - [تعديل] - [إلغاء])
 */
class AutoReplyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val ruleId = intent.getLongExtra(AutoReplyEngine.EXTRA_RULE_ID, -1L)
        if (ruleId == -1L) return

        val app = context.applicationContext as? LabiqApplication ?: return

        when (action) {
            AutoReplyEngine.ACTION_SEND_NOW -> {
                app.autoReplyEngine.sendPendingNow(ruleId)
            }
            AutoReplyEngine.ACTION_EDIT_SEND -> {
                val results = CompatRemoteInput.getResultsFromIntent(intent)
                val editedText = results?.getCharSequence(AutoReplyEngine.KEY_EDITED_REPLY)?.toString()
                app.autoReplyEngine.sendPendingNow(ruleId, editedReplyText = editedText)
            }
            AutoReplyEngine.ACTION_CANCEL -> {
                app.autoReplyEngine.cancelPendingRule(ruleId)
            }
        }
    }
}
