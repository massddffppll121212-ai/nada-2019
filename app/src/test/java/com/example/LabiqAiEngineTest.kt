package com.example

import com.example.ai.LabiqAiEngine
import com.example.ai.LabiqAiResult
import com.example.data.model.ReplyStyleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabiqAiEngineTest {

    @Test
    fun `buildContextualPrompt includes Arabic context, tone guidance, and anti-repetition history`() {
        val engine = LabiqAiEngine()
        val prompt = engine.buildContextualPrompt(
            incomingMessage = "آسف على التأخير، هل يناسبك نلتقي غداً؟",
            senderName = "خالد",
            styleLabel = ReplyStyleCategory.ROMANTIC_GENTLE.displayNameAr,
            styleGuidance = "أسلوب دافئ ولطيف",
            recentSentMessages = listOf("معذور يا غالي، خذ راحتك."),
            optionalNote = "أقترح الساعة السابعة مساءً",
        )

        assertTrue(prompt.contains("خالد"))
        assertTrue(prompt.contains("آسف على التأخير"))
        assertTrue(prompt.contains("رومانسي / لطيف"))
        assertTrue(prompt.contains("معذور يا غالي، خذ راحتك."))
        assertTrue(prompt.contains("أقترح الساعة السابعة مساءً"))
    }

    @Test
    fun `parseStructuredReplies parses valid JSON replies cleanly`() {
        val engine = LabiqAiEngine()
        val rawJson = """
            {
              "replies": [
                "لا تشيل هم يا غالي، موعدنا غداً بكل سرور.",
                "عذرك مقبول بكل محبة، نلتقي غداً بإذن الله.",
                "على راحتك تماماً، يناسبني الغد جداً."
              ],
              "detectedContextSummary": "اعتذار وطلب تأجيل موعد"
            }
        """.trimIndent()

        val result = engine.parseStructuredReplies(rawJson)
        assertTrue(result is LabiqAiResult.Success)
        val success = result as LabiqAiResult.Success
        assertEquals(3, success.replies.size)
        assertEquals("اعتذار وطلب تأجيل موعد", success.contextSummary)
    }

    @Test
    fun `parseStructuredReplies returns Error when replies array is empty`() {
        val engine = LabiqAiEngine()
        val result = engine.parseStructuredReplies("""{"replies": []}""")
        assertTrue(result is LabiqAiResult.Error)
    }
}
