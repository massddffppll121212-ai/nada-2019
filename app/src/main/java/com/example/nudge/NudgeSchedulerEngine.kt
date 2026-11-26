package com.example.nudge

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.ai.AiReplyEngine
import com.example.contacts.ContactMatcher
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.NudgeMessageType
import com.example.data.model.RepeatUnit
import com.example.data.repository.LabiqRepository
import com.example.data.settings.LabiqSettings
import com.example.data.settings.LabiqSettingsRepository
import com.example.receiver.NudgeAlarmReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * محرك "نبض الود" (NudgeSchedulerEngine):
 * - يجدول رسائل المبادرة للأهل والأصدقاء والأحباب (ساعات، يوم، أسبوع، شهر).
 * - يحترم "ساعات الهدوء" (Quiet Hours) القابلة للتخصيص ونافذة صلاحية الوقت (مثل الرسائل الصباحية).
 * - يعيد جدولة المواعيد عبر AlarmManager ومستقبل الإقلاع BOOT_COMPLETED.
 */
class NudgeSchedulerEngine(
    private val context: Context,
    private val repository: LabiqRepository,
    private val contactMatcher: ContactMatcher,
    private val aiEngine: AiReplyEngine,
    private val settingsRepository: LabiqSettingsRepository? = null,
) {

    /**
     * يتحقق من صلاحية نافذة الوقت لنوع الرسالة (مثلاً: رسالة صباحية لا تُرسل بعد الظهر)
     */
    fun isWithinValidTimeWindow(messageType: NudgeMessageType, hourOfDay: Int): Boolean {
        return when (messageType) {
            NudgeMessageType.MORNING -> hourOfDay in 4..11
            else -> true
        }
    }

    /**
     * يحسب موعد الإطلاق القادم بناءً على التكرار والوقت المحدد، مع احترام ساعات الهدوء ونافذة الصلاحية
     */
    fun calculateNextTriggerTime(
        rule: NudgeRuleEntity,
        fromMillis: Long = System.currentTimeMillis(),
        settings: LabiqSettings = LabiqSettings(),
    ): Long {
        val targetHour = if (rule.messageType == NudgeMessageType.MORNING && !isWithinValidTimeWindow(rule.messageType, rule.scheduledHour)) {
            8
        } else {
            rule.scheduledHour.coerceIn(0, 23)
        }
        val targetMinute = rule.scheduledMinute.coerceIn(0, 59)

        val calendar = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // إذا كان الوقت المحدد قد مضى اليوم، نبدأ العد من الفترة القادمة
        if (calendar.timeInMillis <= fromMillis) {
            when (rule.repeatUnit) {
                RepeatUnit.HOURS -> {
                    val step = rule.repeatInterval.coerceAtLeast(1)
                    while (calendar.timeInMillis <= fromMillis) {
                        calendar.add(Calendar.HOUR_OF_DAY, step)
                    }
                }
                RepeatUnit.DAYS -> calendar.add(Calendar.DAY_OF_YEAR, rule.repeatInterval.coerceAtLeast(1))
                RepeatUnit.WEEKS -> calendar.add(Calendar.WEEK_OF_YEAR, rule.repeatInterval.coerceAtLeast(1))
                RepeatUnit.MONTHS -> calendar.add(Calendar.MONTH, rule.repeatInterval.coerceAtLeast(1))
            }
        }

        // احترام ساعات الهدوء المخصصة
        if (settings.quietHoursEnabled) {
            val h = calendar.get(Calendar.HOUR_OF_DAY)
            val m = calendar.get(Calendar.MINUTE)
            if (settings.isInQuietHours(h, m)) {
                calendar.set(Calendar.HOUR_OF_DAY, settings.quietEndHour)
                calendar.set(Calendar.MINUTE, settings.quietEndMinute)
                if (calendar.timeInMillis <= fromMillis || settings.isInQuietHours(calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))) {
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }

        // احترام نافذة صلاحية الرسالة الصباحية (لا تتجاوز الساعة 12 ظهراً)
        if (rule.messageType == NudgeMessageType.MORNING &&
            !isWithinValidTimeWindow(rule.messageType, calendar.get(Calendar.HOUR_OF_DAY))
        ) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 8)
            calendar.set(Calendar.MINUTE, 0)
        }

        return calendar.timeInMillis
    }

    /**
     * يحسب ويجدول قاعدة نبض الود مع أحدث إعدادات ساعات الهدوء
     */
    suspend fun scheduleWithCurrentSettings(rule: NudgeRuleEntity): Long {
        val settings = settingsRepository?.currentSettings() ?: LabiqSettings()
        val nextAt = calculateNextTriggerTime(rule = rule, settings = settings)
        val updated = rule.copy(nextTriggerAt = nextAt)
        if (!updated.isPaused) {
            scheduleNudgeAlarm(updated)
        }
        return nextAt
    }

    /**
     * يفعّل أو يجدول منبه AlarmManager لقاعدة نبض الود
     */
    fun scheduleNudgeAlarm(rule: NudgeRuleEntity) {
        if (rule.isPaused) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val triggerAt = if (rule.nextTriggerAt > System.currentTimeMillis()) {
            rule.nextTriggerAt
        } else {
            calculateNextTriggerTime(rule)
        }

        val intent = Intent(context, NudgeAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_NUDGE
            putExtra(EXTRA_RULE_ID, rule.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            rule.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
            Log.d(TAG, "Scheduled nudge alarm for ${rule.contactName} at $triggerAt")
        }.onFailure { e ->
            Log.e(TAG, "Failed to schedule exact alarm for nudge rule ${rule.id}", e)
        }
    }

    /**
     * إلغاء منبه AlarmManager لقاعدة معينة
     */
    fun cancelNudgeAlarm(ruleId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, NudgeAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_NUDGE
            putExtra(EXTRA_RULE_ID, ruleId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ruleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
    }

    /**
     * إعادة جدولة جميع قواعد نبض الود المفعلة (تُستدعى عند إقلاع الجهاز أو تغيير الإعدادات)
     */
    suspend fun rescheduleAllActiveRules() = withContext(Dispatchers.IO) {
        val settings = settingsRepository?.currentSettings() ?: LabiqSettings()
        val activeRules = repository.getDueNudgeRulesSync(Long.MAX_VALUE)
        for (rule in activeRules) {
            if (!rule.isPaused) {
                val nextTime = calculateNextTriggerTime(rule = rule, settings = settings)
                repository.markNudgeTriggered(rule.id, rule.lastSentAt ?: System.currentTimeMillis(), nextTime)
                scheduleNudgeAlarm(rule.copy(nextTriggerAt = nextTime))
            }
        }
    }

    companion object {
        private const val TAG = "NudgeSchedulerEngine"
        const val ACTION_TRIGGER_NUDGE = "com.example.action.TRIGGER_NUDGE"
        const val EXTRA_RULE_ID = "extra_nudge_rule_id"
    }
}
