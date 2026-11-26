package com.example.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.example.LabiqApplication
import com.example.ai.AiEngineResponse
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.ReplyTone
import com.example.nudge.NudgeSchedulerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * مستقبل منبهات "نبض الود" الدقيقة (AlarmManager)
 */
class NudgeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != NudgeSchedulerEngine.ACTION_TRIGGER_NUDGE) return
        val ruleId = intent.getLongExtra(NudgeSchedulerEngine.EXTRA_RULE_ID, -1L)
        if (ruleId == -1L) return

        val app = context.applicationContext as? LabiqApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val rule = app.repository.getNudgeRuleById(ruleId) ?: return@launch
                if (rule.isPaused) return@launch

                val settings = app.settingsRepository.currentSettings()
                val nowCal = Calendar.getInstance()
                val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
                val currentMinute = nowCal.get(Calendar.MINUTE)

                // التحقق من ساعات الهدوء أو نافذة صلاحية الوقت (مثل الرسالة الصباحية)
                val inQuietHours = settings.isInQuietHours(currentHour, currentMinute)
                val validWindow = app.nudgeSchedulerEngine.isWithinValidTimeWindow(rule.messageType, currentHour)
                if (inQuietHours || !validWindow) {
                    val deferredTrigger = app.nudgeSchedulerEngine.calculateNextTriggerTime(
                        rule = rule,
                        fromMillis = System.currentTimeMillis() + 60_000L,
                        settings = settings,
                    )
                    app.repository.markNudgeTriggered(rule.id, rule.lastSentAt ?: 0L, deferredTrigger)
                    app.nudgeSchedulerEngine.scheduleNudgeAlarm(rule.copy(nextTriggerAt = deferredTrigger))
                    return@launch
                }

                val recentBodies = app.repository.getLastThreeMessagesSync(rule.normalizedPhone).map { it.messageBody }

                val messageBody = resolveNudgeMessage(
                    app = app,
                    rule = rule,
                    recentBodies = recentBodies,
                    preferredDialect = settings.defaultDialect,
                )

                // تسجيل الرسالة في السجل
                app.repository.logSentMessage(
                    MessageHistoryEntity(
                        normalizedPhone = rule.normalizedPhone,
                        contactName = rule.contactName,
                        messageBody = messageBody,
                        platform = rule.platform,
                        sourceType = MessageSourceType.NUDGE,
                        tone = ReplyTone.ROMANTIC,
                        category = "نبض الود - ${rule.relationshipCategory.labelAr}",
                    )
                )

                // جدولة الموعد القادم
                val nextTrigger = app.nudgeSchedulerEngine.calculateNextTriggerTime(
                    rule = rule,
                    fromMillis = System.currentTimeMillis() + 60_000L,
                    settings = settings,
                )
                app.repository.markNudgeTriggered(rule.id, System.currentTimeMillis(), nextTrigger)
                app.nudgeSchedulerEngine.scheduleNudgeAlarm(rule.copy(nextTriggerAt = nextTrigger))

                // إشعار + فتح تطبيق المراسلة إذا كان متاحاً
                dispatchNudgeMessage(context, rule, messageBody)
                postNudgeNotification(context, rule.contactName, messageBody)
            } catch (_: Exception) {
                postFailureNotification(context, "تعذر تجهيز رسالة نبض الود")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun resolveNudgeMessage(
        app: LabiqApplication,
        rule: NudgeRuleEntity,
        recentBodies: List<String>,
        preferredDialect: com.example.data.model.ArabicDialect,
    ): String {
        val customText = rule.customMessageText?.trim().orEmpty()
        if (rule.messageType == NudgeMessageType.CUSTOM && customText.isNotEmpty() && !rule.smartVariationEnabled) {
            return customText
        }

        val aiResult = app.advancedAiEngine.generateNudgeInitiative(
            contactName = rule.contactName,
            category = rule.relationshipCategory,
            messageType = rule.messageType,
            recentSentMessages = recentBodies,
            preferredDialect = preferredDialect,
            customSeedText = customText.takeIf { it.isNotEmpty() },
        )

        return when (aiResult) {
            is AiEngineResponse.NudgeSuccess -> aiResult.initiativeMessage.ifBlank {
                fallbackNudgeText(rule)
            }
            else -> customText.ifEmpty { fallbackNudgeText(rule) }
        }
    }

    private fun fallbackNudgeText(rule: NudgeRuleEntity): String {
        val name = rule.contactName.ifBlank { "الغالي" }
        return when (rule.messageType) {
            NudgeMessageType.LOVE -> "الله يحفظك لي يا $name، وجودك في حياتي نعمة لا تُقدّر بثمن."
            NudgeMessageType.MORNING -> "صباح الخير والرضا يا $name، أسأل الله أن يفتح لك أبواب الخير اليوم."
            NudgeMessageType.JUMAA -> "جمعة مباركة يا $name، أسأل الله أن يتقبل دعاءك ويبارك لك في يومك."
            NudgeMessageType.CUSTOM -> rule.customMessageText?.takeIf { it.isNotBlank() }
                ?: "السلام عليكم يا $name، طمّني عنك وعن أخبارك؟"
            else -> "السلام عليكم يا $name، طمّني عنك عساك بألف خير وسلامة."
        }
    }

    private fun dispatchNudgeMessage(context: Context, rule: NudgeRuleEntity, message: String) {
        val digits = rule.normalizedPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return

        val intent = if (rule.platform == MessagingPlatform.SMS) {
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${rule.normalizedPhone}")).apply {
                putExtra("sms_body", message)
            }
        } else {
            val encoded = Uri.encode(message)
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun postNudgeNotification(context: Context, contactName: String, body: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notification = NotificationCompat.Builder(context, LabiqApplication.CHANNEL_NUDGE_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("نبض الود إلى $contactName")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }

    private fun postFailureNotification(context: Context, error: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notification = NotificationCompat.Builder(context, LabiqApplication.CHANNEL_NUDGE_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("تنبيه نبض الود")
            .setContentText(error)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(9999, notification)
    }
}
