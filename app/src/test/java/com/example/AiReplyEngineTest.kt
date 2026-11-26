package com.example

import com.example.ai.AiEngineResponse
import com.example.ai.AiReplyEngine
import com.example.data.model.ArabicDialect
import com.example.data.model.ReplyStyleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiReplyEngineTest {

    private val engine = AiReplyEngine()

    @Test
    fun `AiReplyEngine class exists and can be instantiated`() {
        assertNotNull(engine)
    }

    @Test
    fun `buildSmartReplyPrompt includes sender, message, dialect, ordered categories, and recent history`() {
        val prompt = engine.buildSmartReplyPrompt(
            incomingMessage = "كيف حالك يا غالي؟ وينك ما تبين اليوم؟",
            senderName = "خالد",
            recentSentMessages = listOf("أبشر يا خالد جايك بعد العصر"),
            preferredDialect = ArabicDialect.GULF,
            orderedCategoryNames = listOf(
                ReplyStyleCategory.WISE_COMPOSED.displayNameAr,
                ReplyStyleCategory.ROMANTIC_GENTLE.displayNameAr,
            ),
        )

        assertTrue(prompt.contains("smart_reply"))
        assertTrue(prompt.contains("خالد"))
        assertTrue(prompt.contains("كيف حالك يا غالي"))
        assertTrue(prompt.contains(ArabicDialect.GULF.labelAr))
        assertTrue(prompt.contains(ReplyStyleCategory.WISE_COMPOSED.displayNameAr))
        assertTrue(prompt.contains("أبشر يا خالد جايك بعد العصر"))
    }

    @Test
    fun `parseSmartRepliesJson extracts detectedDialect, messageAnalysis, and all categories`() {
        val sampleJson = """
            {
              "detectedDialect": "خليجية",
              "messageAnalysis": "رسالة ودودة يطمئن فيها المرسل ويعاتب بلطف على الغياب.",
              "categories": [
                {
                  "categoryName": "رومانسي / لطيف",
                  "replies": ["هلا وغلا يا غالي، والله لك وحشة!", "منور دايم بوجودك وسؤالك يسعدني.", "أبشر ما يغيب عن بالك إلا كل خير."]
                },
                {
                  "categoryName": "حكيم / رزين",
                  "replies": ["حياك الله، انشغلت قليلاً اليوم وسأتواصل معك بكل سرور.", "أسعدني سؤالك، الأيام تمر سريعاً وبإذن الله نلتقي قريباً.", "أقدر اهتمامك، الأمور طيبة ولله الحمد."]
                }
              ]
            }
        """.trimIndent()

        val result = engine.parseSmartRepliesJson(sampleJson)
        assertTrue(result is AiEngineResponse.SmartReplySuccess)
        val success = result as AiEngineResponse.SmartReplySuccess
        assertEquals("خليجية", success.detectedDialect)
        assertEquals(
            "رسالة ودودة يطمئن فيها المرسل ويعاتب بلطف على الغياب.",
            success.messageAnalysis,
        )
        assertEquals(2, success.repliesByCategory.size)
        assertEquals(3, success.repliesByCategory["رومانسي / لطيف"]?.size)
        assertEquals(3, success.repliesByCategory["حكيم / رزين"]?.size)
    }

    @Test
    fun `parseSmartRepliesJson returns Error on empty categories or malformed json`() {
        val emptyCategoriesResult = engine.parseSmartRepliesJson(
            """{"detectedDialect":"فصحى مبسطة","messageAnalysis":"","categories":[]}""",
        )
        assertTrue(emptyCategoriesResult is AiEngineResponse.Error)

        val malformedResult = engine.parseSmartRepliesJson("not-json")
        assertTrue(malformedResult is AiEngineResponse.Error)
    }
}
