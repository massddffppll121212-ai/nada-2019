package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiReplyEngine
import com.example.contacts.ContactMatcher
import com.example.data.local.LabiqDatabase
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.ArabicDialect
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit
import com.example.data.model.ReplyTone
import com.example.data.repository.LabiqRepository
import com.example.data.settings.LabiqSettings
import com.example.data.settings.LabiqSettingsRepository
import com.example.nudge.NudgeSchedulerEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabiqStep5Test {

    private lateinit var context: Context
    private lateinit var database: LabiqDatabase
    private lateinit var repository: LabiqRepository
    private lateinit var settingsRepository: LabiqSettingsRepository
    private lateinit var nudgeEngine: NudgeSchedulerEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LabiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LabiqRepository(database)
        settingsRepository = LabiqSettingsRepository(context)
        nudgeEngine = NudgeSchedulerEngine(
            context = context,
            repository = repository,
            contactMatcher = ContactMatcher(context),
            aiEngine = AiReplyEngine(),
            settingsRepository = settingsRepository,
        )
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `LabiqSettings isInQuietHours handles overnight windows correctly`() {
        val settings = LabiqSettings(
            quietHoursEnabled = true,
            quietStartHour = 22,
            quietStartMinute = 0,
            quietEndHour = 7,
            quietEndMinute = 0,
        )

        assertTrue(settings.isInQuietHours(23, 30))
        assertTrue(settings.isInQuietHours(3, 15))
        assertFalse(settings.isInQuietHours(8, 0))
        assertFalse(settings.isInQuietHours(16, 45))

        val disabled = settings.copy(quietHoursEnabled = false)
        assertFalse(disabled.isInQuietHours(23, 30))
    }

    @Test
    fun `LabiqSettingsRepository persists and updates settings`() = runTest {
        settingsRepository.setMasterEnabled(true)
        settingsRepository.setDefaultDialect(ArabicDialect.YEMENI)
        settingsRepository.setQuietHoursRange(23, 0, 6, 30)
        settingsRepository.setEmergencyShieldEnabled(false)

        val current = settingsRepository.currentSettings()
        assertTrue(current.masterEnabled)
        assertEquals(ArabicDialect.YEMENI, current.defaultDialect)
        assertEquals(23, current.quietStartHour)
        assertEquals(6, current.quietEndHour)
        assertEquals(30, current.quietEndMinute)
        assertFalse(current.emergencyShieldEnabled)
    }

    @Test
    fun `NudgeSchedulerEngine enforces Quiet Hours and Morning validity window`() {
        val rule = NudgeRuleEntity(
            phoneNumber = "0501234567",
            normalizedPhone = "+966501234567",
            contactName = "الوالد",
            relationshipCategory = RelationshipCategory.FAMILY,
            platform = MessagingPlatform.WHATSAPP,
            repeatInterval = 1,
            repeatUnit = RepeatUnit.DAYS,
            scheduledHour = 23,
            scheduledMinute = 15,
            messageType = NudgeMessageType.MORNING,
        )

        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val settings = LabiqSettings(
            quietHoursEnabled = true,
            quietStartHour = 22,
            quietStartMinute = 0,
            quietEndHour = 7,
            quietEndMinute = 0,
        )

        val nextMillis = nudgeEngine.calculateNextTriggerTime(
            rule = rule,
            fromMillis = baseCal.timeInMillis,
            settings = settings,
        )
        val resultCal = Calendar.getInstance().apply { timeInMillis = nextMillis }
        val resultHour = resultCal.get(Calendar.HOUR_OF_DAY)

        assertTrue(nudgeEngine.isWithinValidTimeWindow(NudgeMessageType.MORNING, resultHour))
        assertFalse(settings.isInQuietHours(resultHour, resultCal.get(Calendar.MINUTE)))
    }

    @Test
    fun `Repository supports custom Nudge message and ContactPreference tone edit or reset`() = runTest {
        val phone = "+966505556677"
        val nudgeId = repository.saveNudgeRule(
            NudgeRuleEntity(
                phoneNumber = "0505556677",
                normalizedPhone = phone,
                contactName = "أحمد",
                messageType = NudgeMessageType.CUSTOM,
                customMessageText = "جمعتك طيبة يا أخي الغالي",
            )
        )
        val savedNudge = repository.getNudgeRuleById(nudgeId)!!
        assertEquals("جمعتك طيبة يا أخي الغالي", savedNudge.customMessageText)

        repository.recordCategorySelection(phone, "أحمد", "حكيم / رزين", ReplyTone.WISE)
        repository.updateContactPreferredTone(phone, ReplyTone.ROMANTIC)
        assertEquals(ReplyTone.ROMANTIC, repository.getContactPreference(phone)?.preferredTone)

        repository.deleteContactPreference(phone)
        assertNull(repository.getContactPreference(phone))
    }
}
