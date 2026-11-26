package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.contacts.ContactMatcher
import com.example.data.local.LabiqDatabase
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.model.DelayUnit
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyStyleCategory
import com.example.data.model.ReplyTone
import com.example.data.repository.LabiqRepository
import com.example.messaging.AutoReplyEngine
import com.example.messaging.IgnoreReason
import com.example.messaging.IncomingChatMessage
import com.example.messaging.IncomingMessageStore
import com.example.messaging.MessageFilter
import com.example.messaging.MessageFilterResult
import com.example.messaging.SmartReplyGenerator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabiqStep2Test {

    private lateinit var context: Context
    private lateinit var database: LabiqDatabase
    private lateinit var repository: LabiqRepository
    private lateinit var contactMatcher: ContactMatcher
    private lateinit var replyGenerator: SmartReplyGenerator
    private lateinit var incomingStore: IncomingMessageStore
    private lateinit var autoReplyEngine: AutoReplyEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LabiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LabiqRepository(database)
        contactMatcher = ContactMatcher(context)
        replyGenerator = SmartReplyGenerator()
        incomingStore = IncomingMessageStore()
        autoReplyEngine = AutoReplyEngine(
            context = context,
            repository = repository,
            contactMatcher = contactMatcher,
            replyGenerator = replyGenerator,
            incomingStore = incomingStore,
            aiEngine = com.example.ai.AiReplyEngine(),
        )
    }

    @After
    fun teardown() {
        autoReplyEngine.cancelAllPending()
        database.close()
    }

    @Test
    fun `MessageFilter ignores OTP, banking alerts, and empty stickers while accepting chat messages`() {
        val otpResult = MessageFilter.evaluate("Bank", "رمز التحقق الخاص بك هو ٤٨٢٩١٠ لا تشاركه مع أحد")
        assertTrue(otpResult is MessageFilterResult.Ignored)
        assertEquals(IgnoreReason.OTP_VERIFICATION, (otpResult as MessageFilterResult.Ignored).reason)

        val bankResult = MessageFilter.evaluate("AlRajhi", "عملية شراء بمبلغ 120.00 ر.س عبر بطاقة مدى")
        assertTrue(bankResult is MessageFilterResult.Ignored)
        assertEquals(IgnoreReason.BANKING_ALERT, (bankResult as MessageFilterResult.Ignored).reason)

        val stickerResult = MessageFilter.evaluate("سارة", "ملصق")
        assertTrue(stickerResult is MessageFilterResult.Ignored)
        assertEquals(IgnoreReason.EMPTY_OR_STICKER, (stickerResult as MessageFilterResult.Ignored).reason)

        val photoPlaceholder = MessageFilter.evaluate("سارة", "📷 صورة")
        assertTrue(photoPlaceholder is MessageFilterResult.Ignored)

        val normalChat = MessageFilter.evaluate("أبو خالد", "السلام عليكم، هل يناسبك نلتقي بعد المغرب؟")
        assertEquals(MessageFilterResult.Accepted, normalChat)
    }

    @Test
    fun `SmartReplyGenerator promotes frequently chosen ReplyStyleCategory to first position`() = runTest {
        val phone = "+966501112233"
        repository.recordCategorySelection(
            normalizedPhone = phone,
            displayName = "خالد",
            category = ReplyStyleCategory.WITTY_PLAYFUL.displayNameAr,
            preferredTone = ReplyTone.FRIENDLY,
        )
        repository.recordCategorySelection(
            normalizedPhone = phone,
            displayName = "خالد",
            category = ReplyStyleCategory.WITTY_PLAYFUL.displayNameAr,
            preferredTone = ReplyTone.FRIENDLY,
        )
        repository.recordCategorySelection(
            normalizedPhone = phone,
            displayName = "خالد",
            category = ReplyStyleCategory.FIRM_STRONG.displayNameAr,
            preferredTone = ReplyTone.CONCISE,
        )

        val pref = repository.getContactPreference(phone)
        val incoming = IncomingChatMessage(
            id = "1",
            sourcePackage = "com.whatsapp",
            appNameAr = "واتساب",
            platform = MessagingPlatform.WHATSAPP,
            rawSender = phone,
            displayName = "خالد",
            normalizedPhone = phone,
            messageBody = "السلام عليكم كيف حالك؟",
        )

        val groups = replyGenerator.generateCategorizedReplies(incoming, pref)
        assertEquals(6, groups.size)
        assertEquals(ReplyStyleCategory.WITTY_PLAYFUL, groups[0].category)
        assertEquals(ReplyStyleCategory.FIRM_STRONG, groups[1].category)
        assertEquals(2, groups[0].usageCount)
    }

    @Test
    fun `AutoReplyEngine matches rule across phone formats and respects platform`() = runTest {
        val rule = AutoReplyRuleEntity(
            id = 10L,
            phoneNumber = "050 987 6543",
            normalizedPhone = "+966509876543",
            contactName = "فهد",
            platform = MessagingPlatform.WHATSAPP,
            tone = ReplyTone.DIPLOMATIC,
            delayValue = 15,
            delayUnit = DelayUnit.SECONDS,
            isEnabled = true,
        )

        val whatsappIncoming = IncomingChatMessage(
            id = "w1",
            sourcePackage = "com.whatsapp",
            appNameAr = "واتساب",
            platform = MessagingPlatform.WHATSAPP,
            rawSender = "00966509876543",
            displayName = "فهد",
            normalizedPhone = "+966509876543",
            messageBody = "وينك؟",
        )
        val smsIncoming = whatsappIncoming.copy(
            id = "s1",
            sourcePackage = "com.android.mms",
            appNameAr = "رسائل SMS",
            platform = MessagingPlatform.SMS,
        )

        assertNotNull(autoReplyEngine.findMatchingRule(listOf(rule), whatsappIncoming))
        assertNull(autoReplyEngine.findMatchingRule(listOf(rule), smsIncoming))
    }
}
