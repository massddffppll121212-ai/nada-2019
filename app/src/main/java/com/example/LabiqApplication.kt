package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.ai.AiReplyEngine
import com.example.ai.LabiqAiEngine
import com.example.contacts.ContactMatcher
import com.example.data.local.LabiqDatabase
import com.example.data.repository.LabiqRepository
import com.example.data.settings.LabiqSettingsRepository
import com.example.messaging.AutoReplyEngine
import com.example.messaging.IncomingMessageStore
import com.example.messaging.SmartReplyGenerator
import com.example.nudge.NudgeSchedulerEngine

/**
 * كلاس التطبيق الرئيسي لـ "لَبِق":
 * يهيئ قاعدة البيانات، مستودع البيانات، مستودع الإعدادات، مطابق جهات الاتصال،
 * المخزن اللحظي للرسائل، مولد الردود الذكية، محرك الرد الآلي، محرك نبض الود، ومحرك Gemini AI.
 */
class LabiqApplication : Application() {

    val database: LabiqDatabase by lazy { LabiqDatabase.getInstance(this) }
    val repository: LabiqRepository by lazy { LabiqRepository(database) }
    val settingsRepository: LabiqSettingsRepository by lazy { LabiqSettingsRepository(this) }
    val contactMatcher: ContactMatcher by lazy { ContactMatcher(this) }
    val incomingMessageStore: IncomingMessageStore by lazy { IncomingMessageStore() }
    val smartReplyGenerator: SmartReplyGenerator by lazy { SmartReplyGenerator() }
    val aiEngine: LabiqAiEngine by lazy { LabiqAiEngine() }
    val advancedAiEngine: AiReplyEngine by lazy { AiReplyEngine() }
    val autoReplyEngine: AutoReplyEngine by lazy {
        AutoReplyEngine(
            context = this,
            repository = repository,
            contactMatcher = contactMatcher,
            replyGenerator = smartReplyGenerator,
            incomingStore = incomingMessageStore,
            aiEngine = advancedAiEngine,
            settingsRepository = settingsRepository,
        )
    }
    val nudgeSchedulerEngine: NudgeSchedulerEngine by lazy {
        NudgeSchedulerEngine(
            context = this,
            repository = repository,
            contactMatcher = contactMatcher,
            aiEngine = advancedAiEngine,
            settingsRepository = settingsRepository,
        )
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE_ID,
                getString(R.string.channel_service_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.channel_service_desc)
            }

            val nudgeChannel = NotificationChannel(
                CHANNEL_NUDGE_ID,
                getString(R.string.channel_nudge_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.channel_nudge_desc)
            }

            manager.createNotificationChannels(listOf(serviceChannel, nudgeChannel))
        }
    }

    companion object {
        const val CHANNEL_SERVICE_ID = "labiq_service_channel"
        const val CHANNEL_NUDGE_ID = "labiq_nudge_channel"
    }
}
