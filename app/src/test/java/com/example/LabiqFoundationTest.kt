package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.contacts.ContactMatcher
import com.example.data.local.LabiqDatabase
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.DelayUnit
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit
import com.example.data.model.ReplyTone
import com.example.data.repository.LabiqRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabiqFoundationTest {

    private lateinit var context: Context
    private lateinit var database: LabiqDatabase
    private lateinit var repository: LabiqRepository
    private lateinit var contactMatcher: ContactMatcher

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LabiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LabiqRepository(database)
        contactMatcher = ContactMatcher(context)
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `ContactMatcher normalizes Arabic digits, spaces, and international prefixes`() {
        assertEquals("+966501234567", contactMatcher.normalizePhone("٠٥٠ ١٢٣ ٤٥٦٧", "966"))
        assertEquals("+966501234567", contactMatcher.normalizePhone("00966-50-123-4567", "966"))
        assertEquals("+966501234567", contactMatcher.normalizePhone("+966 50 123 4567", "966"))
        assertEquals("+201012345678", contactMatcher.normalizePhone("01012345678", "20"))
        assertTrue(contactMatcher.areNumbersEquivalent("0501234567", "+966 50 123 4567"))
        assertTrue(contactMatcher.areNumbersEquivalent("00966501234567", "٠٥٠١٢٣٤٥٦٧"))
        assertFalse(contactMatcher.areNumbersEquivalent("0501234567", "0559998888"))
    }

    @Test
    fun `ContactPreferenceEntity promotes frequently chosen category to top`() = runTest {
        val phone = "+966501234567"
        repository.recordCategorySelection(phone, "خالد", "الاعتذار اللبق", ReplyTone.DIPLOMATIC)
        repository.recordCategorySelection(phone, "خالد", "الاعتذار اللبق", ReplyTone.DIPLOMATIC)
        repository.recordCategorySelection(phone, "خالد", "الشكر والتقدير", ReplyTone.FRIENDLY)

        val pref = repository.getContactPreference(phone)!!
        assertEquals("الاعتذار اللبق", pref.orderedCategories.first())
        assertEquals("الشكر والتقدير", pref.orderedCategories[1])
        assertEquals(ReplyTone.FRIENDLY, pref.preferredTone)
    }

    @Test
    fun `AutoReplyRule and NudgeRule persist and query properly`() = runTest {
        val phone = "+966551112233"
        val autoId = repository.saveAutoReplyRule(
            AutoReplyRuleEntity(
                phoneNumber = "0551112233",
                normalizedPhone = phone,
                contactName = "سعد",
                platform = MessagingPlatform.WHATSAPP,
                tone = ReplyTone.CONCISE,
                delayValue = 2,
                delayUnit = DelayUnit.MINUTES,
                optionalNote = "في اجتماع",
                isEnabled = true,
            )
        )
        assertTrue(autoId > 0)
        val activeRules = repository.getActiveAutoReplyRulesForPhone(phone)
        assertEquals(1, activeRules.size)
        assertEquals(120_000L, activeRules.first().delayInMillis())

        val nudgeId = repository.saveNudgeRule(
            NudgeRuleEntity(
                phoneNumber = "0551112233",
                normalizedPhone = phone,
                contactName = "الوالدة",
                relationshipCategory = RelationshipCategory.FAMILY,
                platform = MessagingPlatform.BOTH,
                repeatInterval = 1,
                repeatUnit = RepeatUnit.DAYS,
                scheduledHour = 9,
                scheduledMinute = 0,
                messageType = NudgeMessageType.SUPPLICATION,
                smartVariationEnabled = true,
                isPaused = false,
                nextTriggerAt = 1_000L,
            )
        )
        assertTrue(nudgeId > 0)
        val due = repository.getDueNudgeRulesSync(nowMillis = 2_000L)
        assertEquals(1, due.size)
        assertEquals("الوالدة", due.first().contactName)
    }

    @Test
    fun `MessageHistory prevents literal duplicates within last 3 messages`() = runTest {
        val phone = "+966509998877"
        listOf(
            "صباح الخير يا غالي",
            "كيف حالك اليوم؟",
            "طمني عنك وعن الأهل",
            "مساء النور والسرور",
        ).forEachIndexed { idx, msg ->
            repository.logSentMessage(
                MessageHistoryEntity(
                    normalizedPhone = phone,
                    contactName = "فهد",
                    messageBody = msg,
                    platform = MessagingPlatform.WHATSAPP,
                    sourceType = MessageSourceType.NUDGE,
                    tone = ReplyTone.FRIENDLY,
                    sentAt = 1_000L + idx,
                )
            )
        }

        val lastThree = repository.getLastThreeMessagesSync(phone)
        assertEquals(3, lastThree.size)
        assertTrue(repository.isLiteralDuplicateForContact(phone, "مساء النور والسرور!"))
        assertFalse(repository.isLiteralDuplicateForContact(phone, "صباح الخير يا غالي"))
    }
}
