package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LabiqDatabase
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyStyleCategory
import com.example.data.repository.LabiqRepository
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage
import kotlinx.coroutines.flow.first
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabiqIncomingHistoryRoomTest {

    private lateinit var context: Context
    private lateinit var database: LabiqDatabase
    private lateinit var repository: LabiqRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LabiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LabiqRepository(database)
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `IncomingMessageLog and SuggestedReplyLog persist, relate, and track selection`() = runTest {
        val incoming = IncomingChatMessage(
            id = "wa_1001",
            sourcePackage = "com.whatsapp",
            appNameAr = "واتساب",
            platform = MessagingPlatform.WHATSAPP,
            rawSender = "+966501112233",
            displayName = "أبو فهد",
            normalizedPhone = "+966501112233",
            messageBody = "السلام عليكم، نلتقي بعد صلاة العشاء؟",
            receivedAt = 10_000L,
        )

        val initialId = repository.saveIncomingMessageLog(incoming)
        assertTrue(initialId > 0)

        val groups = listOf(
            CategorizedReplyGroup(
                category = ReplyStyleCategory.POLITE_FORMAL,
                usageCount = 0,
                replies = listOf("وعليكم السلام ورحمة الله، بكل سرور يناسبني الموعد.", "حياك الله، تم تأكيد الموعد بعد العشاء."),
            ),
            CategorizedReplyGroup(
                category = ReplyStyleCategory.ROMANTIC_GENTLE,
                usageCount = 0,
                replies = listOf("وعليكم السلام يا غالي، يشرفني ويسعدني لقاؤك."),
            ),
        )

        val updatedId = repository.saveIncomingAnalysisAndSuggestions(
            externalMessageId = incoming.id,
            senderName = incoming.displayName,
            normalizedPhone = incoming.normalizedPhone,
            appNameAr = incoming.appNameAr,
            platform = incoming.platform,
            messageBody = incoming.messageBody,
            receivedAt = incoming.receivedAt,
            detectedDialect = "خليجية",
            messageAnalysis = "رسالة دعوة لطيفة لتحديد موعد لقاء مسائي.",
            isAiAnalyzed = true,
            groupedReplies = groups,
        )
        assertEquals(initialId, updatedId)

        repository.markSuggestedReplySelected(
            externalMessageId = incoming.id,
            replyText = "وعليكم السلام يا غالي، يشرفني ويسعدني لقاؤك.",
        )

        val saved = repository.getIncomingLogWithSuggestionsById(updatedId)!!
        assertEquals("أبو فهد", saved.incomingMessage.senderName)
        assertEquals("خليجية", saved.incomingMessage.detectedDialect)
        assertTrue(saved.incomingMessage.isAiAnalyzed)
        assertEquals(3, saved.orderedSuggestions.size)

        val selected = saved.orderedSuggestions.first {
            it.replyText == "وعليكم السلام يا غالي، يشرفني ويسعدني لقاؤك."
        }
        assertTrue(selected.isSelected)
        assertFalse(saved.orderedSuggestions.first().isSelected)
    }

    @Test
    fun `searchIncomingMessagesWithSuggestions filters and cascade delete removes suggestions`() = runTest {
        val id1 = repository.saveIncomingAnalysisAndSuggestions(
            externalMessageId = "sms_1",
            senderName = "سارة",
            normalizedPhone = "+966509991111",
            appNameAr = "رسائل SMS",
            platform = MessagingPlatform.SMS,
            messageBody = "لا تنسى موعد الاجتماع الصباحي",
            receivedAt = 20_000L,
            detectedDialect = "فصحى مبسطة",
            messageAnalysis = "تذكير بالاجتماع",
            isAiAnalyzed = true,
            groupedReplies = listOf(
                CategorizedReplyGroup(
                    category = ReplyStyleCategory.WISE_COMPOSED,
                    usageCount = 0,
                    replies = listOf("شكراً على التذكير، سأكون جاهزاً في الموعد."),
                ),
            ),
        )
        repository.saveIncomingAnalysisAndSuggestions(
            externalMessageId = "wa_2",
            senderName = "محمد",
            normalizedPhone = "+966509992222",
            appNameAr = "واتساب",
            platform = MessagingPlatform.WHATSAPP,
            messageBody = "مساء الخير يا صديقي",
            receivedAt = 30_000L,
            detectedDialect = "مصرية",
            messageAnalysis = "تحية مسائية ودودة",
            isAiAnalyzed = true,
            groupedReplies = listOf(
                CategorizedReplyGroup(
                    category = ReplyStyleCategory.WITTY_PLAYFUL,
                    usageCount = 0,
                    replies = listOf("مساء النور والفل يا غالي!"),
                ),
            ),
        )

        val filtered = repository.searchIncomingMessagesWithSuggestions("الاجتماع").first()
        assertEquals(1, filtered.size)
        assertEquals("سارة", filtered.first().incomingMessage.senderName)

        repository.deleteIncomingMessageLog(id1)
        assertNull(repository.getIncomingLogWithSuggestionsById(id1))
        val remaining = repository.incomingMessagesWithSuggestions.first()
        assertEquals(1, remaining.size)
        assertEquals("محمد", remaining.first().incomingMessage.senderName)
    }
}
