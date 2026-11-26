package com.example.ai

import android.util.Log
import com.example.data.model.ReplyStyleCategory
import com.example.data.model.ReplyTone
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/**
 * نتيجة توليد الردود السياقية من محرك الذكاء الاصطناعي
 */
sealed interface LabiqAiResult {
    data class Success(
        val replies: List<String>,
        val contextSummary: String = "",
    ) : LabiqAiResult

    data class Error(val message: String) : LabiqAiResult
}

/**
 * محرك الذكاء الاصطناعي لتطبيق "لَبِق" (LabiqAiEngine):
 * يستخدم Firebase AI Logic (Gemini) لتوليد ردود عربية سياقية وبليغة
 * بناءً على آخر رسالة مستلمة وتصنيف النبرة المطلوب، مع مراعاة عدم تكرار آخر ٣ رسائل.
 */
class LabiqAiEngine {

    private val replyListSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(
                    description = "رد عربي طبيعي ولَبِق مطابق للسياق والنبرة المطلوبة"
                ),
                description = "قائمة من ٣ ردود عربية مقترحة ومتنوعة",
            ),
            "detectedContextSummary" to Schema.string(
                description = "ملخص موجز من ٣ إلى ٥ كلمات بالعربية لنِيّة الرسالة الواردة",
            ),
        ),
        optionalProperties = listOf("detectedContextSummary"),
    )

    private val structuredConfig = generationConfig {
        temperature = 0.75f
        responseMimeType = "application/json"
        responseSchema = replyListSchema
    }

    private val systemPrompt = content {
        text(
            """
            أنت «لَبِق»، مساعد يكتب ردوداً عربية بشرية طبيعية جداً كما يكتبها إنسان حقيقي في محادثات الواتساب اليومية.
            قواعدك الصارمة:
            1. اكتب بأسلوب حيّ ودافئ وطبيعي قريب من لهجة الشخص أو اللهجة البيضاء المألوفة، وبجمل قصيرة سلسة (3 إلى 12 كلمة) بعيدة عن التكلف والخطابية.
            2. تجنّب تماماً العبارات الآلية الجافة مثل: «تم استلام رسالتك»، «وفق الأولويات»، «سأضعك في الصورة»، «يسعدني التعاون معكم».
            3. قدّم ٣ ردود مختلفة فعلاً في الصياغة والطول بحيث تكون جاهزة للإرسال المباشر فوراً دون شروحات أو تنصيص.
            4. تجنّب تماماً التكرار الحرفي أو القريب جداً من قائمة الرسائل السابقة المرسلة لنفس الشخص.
            5. لا تضف إيموجي مبالغ فيه إلا بلمسة لطيفة خفيفة إذا ناسب الموقف.
            """.trimIndent()
        )
    }

    // تهيئة كسولة (by lazy) للنماذج لتجنب التقييم المبكر عند إنشاء الكلاس
    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL_NAME,
            generationConfig = structuredConfig,
            systemInstruction = systemPrompt,
        )
    }

    private val streamingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL_NAME,
            generationConfig = generationConfig { temperature = 0.75f },
            systemInstruction = systemPrompt,
        )
    }

    /**
     * يولّد ٣ ردود عربية سياقية مصنّفة حسب تصنيف النبرة المطلوب من البالونة العائمة
     */
    suspend fun generateContextualReplies(
        incomingMessage: String,
        senderName: String,
        styleCategory: ReplyStyleCategory,
        recentSentMessages: List<String> = emptyList(),
        optionalNote: String? = null,
    ): LabiqAiResult {
        val cleanIncoming = incomingMessage.trim()
        if (cleanIncoming.isEmpty()) {
            return LabiqAiResult.Error("لا توجد رسالة مستلمة لتوليد رد سياقي لها.")
        }

        val prompt = buildContextualPrompt(
            incomingMessage = cleanIncoming,
            senderName = senderName,
            styleLabel = styleCategory.displayNameAr,
            styleGuidance = describeStyleCategory(styleCategory),
            recentSentMessages = recentSentMessages,
            optionalNote = optionalNote,
        )

        return executeStructuredGeneration(prompt)
    }

    /**
     * يولّد ردوداً عربية سياقية لنبرة الرد الآلي أو نبض الود
     */
    suspend fun generateRepliesForTone(
        incomingMessage: String,
        senderName: String,
        tone: ReplyTone,
        recentSentMessages: List<String> = emptyList(),
        optionalNote: String? = null,
    ): LabiqAiResult {
        val cleanIncoming = incomingMessage.trim()
        if (cleanIncoming.isEmpty()) {
            return LabiqAiResult.Error("نص الرسالة المستلمة فارغ.")
        }

        val prompt = buildContextualPrompt(
            incomingMessage = cleanIncoming,
            senderName = senderName,
            styleLabel = tone.labelAr,
            styleGuidance = describeReplyTone(tone),
            recentSentMessages = recentSentMessages,
            optionalNote = optionalNote,
        )

        return executeStructuredGeneration(prompt)
    }

    /**
     * يولّد رداً واحداً مناسباً للاستخدام المباشر في الرد الآلي
     */
    suspend fun generateSingleAutoReply(
        incomingMessage: String,
        senderName: String,
        tone: ReplyTone,
        optionalNote: String? = null,
        recentSentMessages: List<String> = emptyList(),
    ): Result<String> {
        return when (val result = generateRepliesForTone(
            incomingMessage = incomingMessage,
            senderName = senderName,
            tone = tone,
            recentSentMessages = recentSentMessages,
            optionalNote = optionalNote,
        )) {
            is LabiqAiResult.Success -> {
                val chosen = result.replies.firstOrNull { it.isNotBlank() }
                if (chosen != null) Result.success(chosen)
                else Result.failure(IllegalStateException("لم يُرجع النموذج رداً صالحاً."))
            }
            is LabiqAiResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    /**
     * يبث الردود تدريجياً (Streaming) لتقليل زمن الاستجابة الأولية في الواجهة التفاعلية
     */
    fun generateReplyStream(
        incomingMessage: String,
        senderName: String,
        styleCategory: ReplyStyleCategory,
        recentSentMessages: List<String> = emptyList(),
    ): Flow<String> {
        val prompt = buildContextualPrompt(
            incomingMessage = incomingMessage.trim(),
            senderName = senderName,
            styleLabel = styleCategory.displayNameAr,
            styleGuidance = describeStyleCategory(styleCategory),
            recentSentMessages = recentSentMessages,
            optionalNote = null,
        ) + "\nاكتب الردود الثلاثة مرقّمة بوضوح في أسطر منفصلة."
        return streamingModel.generateContentStream(prompt).mapNotNull { it.text }
    }

    private suspend fun executeStructuredGeneration(prompt: String): LabiqAiResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = withTimeout(TIMEOUT_MILLIS) {
                    structuredModel.generateContent(prompt)
                }
                val jsonText = response.text?.trim()
                if (jsonText.isNullOrEmpty()) {
                    return@withContext LabiqAiResult.Error("أعاد النموذج استجابة فارغة.")
                }

                parseStructuredReplies(jsonText)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini generation timed out after ${TIMEOUT_MILLIS}ms", e)
                LabiqAiResult.Error("انتهت مهلة الاتصال بنموذج Gemini. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                LabiqAiResult.Error(e.localizedMessage ?: "تعذّر توليد الردود عبر Gemini.")
            }
        }
    }

    internal fun parseStructuredReplies(jsonString: String): LabiqAiResult {
        return try {
            val json = JSONObject(jsonString)
            val repliesArray = json.optJSONArray("replies")
            val parsedReplies = buildList {
                if (repliesArray != null) {
                    for (i in 0 until repliesArray.length()) {
                        val item = repliesArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
            if (parsedReplies.isEmpty()) {
                LabiqAiResult.Error("لم يتم العثور على ردود مقترحة في استجابة النموذج.")
            } else {
                LabiqAiResult.Success(
                    replies = parsedReplies.take(3),
                    contextSummary = json.optString("detectedContextSummary").trim(),
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse structured JSON reply from Gemini", e)
            LabiqAiResult.Error("تعذّر قراءة صيغة الردود المستلمة من النموذج.")
        }
    }

    internal fun buildContextualPrompt(
        incomingMessage: String,
        senderName: String,
        styleLabel: String,
        styleGuidance: String,
        recentSentMessages: List<String>,
        optionalNote: String?,
    ): String {
        val safeSender = senderName.trim().ifBlank { "المُرسِل" }
        val avoidSection = if (recentSentMessages.isNotEmpty()) {
            val joined = recentSentMessages.take(3).mapIndexed { index, msg ->
                "${index + 1}. $msg"
            }.joinToString("\n")
            "\nآخر الرسائل التي أُرسلت لهذا الشخص سابقاً (يُمنع تكرارها حرفياً):\n$joined"
        } else {
            ""
        }

        val noteSection = optionalNote?.trim()?.takeIf { it.isNotEmpty() }?.let {
            "\nملاحظة إضافية من المستخدم لتوجيه الرد: $it"
        }.orEmpty()

        return """
            اسم المرسل: $safeSender
            آخر رسالة مستلمة منه: "$incomingMessage"
            التصنيف / النبرة المطلوبة: $styleLabel
            توجيه الأسلوب: $styleGuidance$noteSection$avoidSection

            المطلوب: اقترح ٣ ردود عربية سياقية مختلفة وطبيعية تطابق تماماً التصنيف المطلوب وتعكس لباقة الرد.
        """.trimIndent()
    }

    private fun describeStyleCategory(category: ReplyStyleCategory): String {
        return when (category) {
            ReplyStyleCategory.ROMANTIC_GENTLE ->
                "أسلوب دافئ، حنون، لطيف، يعبّر عن المودة والاهتمام الصادق بألفاظ راقية غير مبتذلة."
            ReplyStyleCategory.WISE_COMPOSED ->
                "أسلوب حكيم، متزن، رزين، يظهر البصيرة والهدوء وحسن التقدير في معالجة الموقف."
            ReplyStyleCategory.POLITE_FORMAL ->
                "أسلوب مؤدب، رسمي، محترم، مناسب لبيئة العمل والجهات الرسمية وكبار السن بلغة عربية فصحى راقية."
            ReplyStyleCategory.FIRM_STRONG ->
                "أسلوب حازم، واضح، قوي الشخصية، يضع الحدود أو القرار المباشر بأدب دون تردد أو إساءة."
            ReplyStyleCategory.WITTY_PLAYFUL ->
                "أسلوب ساخر ذكي ومرح، خفيف الظل بلمسة طريفة ومحببة تناسب الأصدقاء دون تجاوز الذوق العام."
            ReplyStyleCategory.SERIOUS_WARNING ->
                "أسلوب جاد، حاسم، تحذيري، ينبه إلى أهمية الموقف أو خطورته بوضوح ومسؤولية تامة."
        }
    }

    private fun describeReplyTone(tone: ReplyTone): String {
        return when (tone) {
            ReplyTone.SAD -> "نبرة حزينة ومتعاطفة وهادئة تحترم المشاعر والمواقف الصعبة بلطف ووقار."
            ReplyTone.FIRM -> "نبرة حازمة وواضحة ومباشرة تضع حدوداً محترمة دون تردد."
            ReplyTone.ROMANTIC -> "نبرة رومانسية دافئة ورقيقة مفعمة بالاهتمام والمحبة الصادقة."
            ReplyTone.SERIOUS -> "نبرة جادة ومسؤولة ومركّزة تناسب الأمور المهمة والحاسمة."
            ReplyTone.WISE -> "نبرة حكيمة ورزينة ومتزنة تظهر البصيرة واللباقة."
            ReplyTone.GENTLE -> "نبرة لطيفة وناعمة ومريحة تبعث الطمأنينة والود."
            ReplyTone.FORMAL -> "نبرة رسمية ومهذبة للغاية مناسبة للتعاملات المهنية."
            ReplyTone.FRIENDLY -> "نبرة ودودة ومريحة وبسيطة قريبة للقلب."
            ReplyTone.AFFECTIONATE -> "نبرة دافئة ومحبة مفعمة بالتقدير والمودة."
            ReplyTone.CONCISE -> "نبرة مختصرة ومباشرة وواضحة بأقل عدد من الكلمات."
            ReplyTone.DIPLOMATIC -> "نبرة دبلوماسية متزنة ولَبِقة تحافظ على العلاقات وتحتوي الموقف."
        }
    }

    companion object {
        private const val TAG = "LabiqAiEngine"
        private const val DEFAULT_MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MILLIS = 60_000L
    }
}
