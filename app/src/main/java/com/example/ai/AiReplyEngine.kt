package com.example.ai

import android.util.Log
import com.example.data.model.ArabicDialect
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/**
 * نتائج التنفيذ من محرك AiReplyEngine بالذكاء الاصطناعي
 */
sealed interface AiEngineResponse {
    data class SmartReplySuccess(
        val detectedDialect: String,
        val messageAnalysis: String = "",
        val repliesByCategory: Map<String, List<String>>,
        val rawJson: String,
    ) : AiEngineResponse

    data class AutoReplySuccess(
        val detectedDialect: String,
        val autoReplyText: String,
        val emergency: Boolean,
        val emergencyReason: String?,
    ) : AiEngineResponse

    data class NudgeSuccess(
        val initiativeMessage: String,
        val toneDescription: String,
    ) : AiEngineResponse

    data class Error(val message: String) : AiEngineResponse
}

/**
 * محرك AiReplyEngine المتقدم لتطبيق "لَبِق" عبر Firebase AI Logic (Gemini):
 * - يحلل الرسائل الواردة (النبرة، السياق، المشاعر، واللهجة: يمنية، خليجية، مصرية، شامية، مغاربية، فصحى مبسطة).
 * - يدعم 3 أوضاع: smart_reply، auto_reply (مع درع الطوارئ)، وnudge_initiative.
 * - يستقبل مخرجات JSON منظمة عبر responseSchema ويحولها إلى كائنات Kotlin جاهزة مع معالجة صريحة للأخطاء.
 */
class AiReplyEngine {

    private val masterSystemPrompt = content {
        text(
            """
            أنت «لَبِق»، مساعد عربي يكتب ردوداً بشرية طبيعية ودافئة وكأن الإنسان نفسه هو من يكتبها بيده في الواتساب أو الرسائل.
            قواعدك الصارمة:
            1. الأسلوب البشري الحقيقي: اكتب بلغة يومية طبيعية قريبة من القلب (حسب لهجة المرسل أو اللهجة المختارة: يمنية، خليجية، مصرية، شامية، مغاربية، أو فصحى ميسّرة). اجعل الرد قصيراً (4 إلى 14 كلمة غالباً) ومباشراً وسلساً.
            2. ممنوع العبارات الآلية: يُمنع تماماً الكلام المصطنع أو الرسمي الجاف مثل: «تم استلام رسالتك»، «وفق الأولويات»، «سأضعك في الصورة»، «يسعدني التعاون معكم»، «في أقرب وقت ممكن» إلا إذا كان السياق رسمياً جداً.
            3. تنويع الردود الذكية: في وضع smart_reply، قدّم 3 ردود مختلفة فعلاً في المعنى والطول لكل تصنيف بحيث يجد المستخدم رداً يناسب مزاج المحادثة فوراً.
            4. درع الطوارئ (Emergency Shield): في وضع الرد الآلي، افحص بدقة ما إذا كانت الرسالة تتضمن طارئاً حقيقياً (مرض خطير، حادث، وفاة، خطر، أو استغاثة). إذا وجدته، ضع "emergency": true واذكر السبب في "emergencyReason".
            5. نبض الود (Nudge Initiative): صغ رسالة ود دافئة وطبيعية حسب الفئة ونوع الرسالة مع منع تكرار آخر 3 رسائل، وممنوع منعاً باتاً ذكر اسم الشخص أو المناداة عليه بـ «يا فلان» داخل نص الرسالة.
            6. المخرج يجب أن يكون بصيغة JSON صحيحة تماماً مطابقة للمخطط دون أي نص خارج JSON.
            """.trimIndent()
        )
    }

    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "detectedDialect" to Schema.string(description = "اللهجة المكتشفة (يمنية، خليجية، مصرية، شامية، مغاربية، فصحى مبسطة)"),
            "messageAnalysis" to Schema.string(description = "تحليل موجز لنية الرسالة الواردة ونبرتها ومشاعر المرسل في جملة أو جملتين بالعربية"),
            "categories" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "categoryName" to Schema.string(description = "اسم التصنيف بالضبط من القائمة: رومانسي / لطيف، حكيم / رزين، مؤدب / رسمي، حازم / قوي، ساخر ذكي / مرح، جاد / تحذيري"),
                        "replies" to Schema.array(
                            items = Schema.string(),
                            description = "قائمة من 3 ردود مقترحة بلباقة عربية عالية متوافقة مع اللهجة والتصنيف",
                        ),
                    ),
                ),
                description = "قائمة التصنيفات الستة مع ردودها",
            ),
        ),
        optionalProperties = listOf("messageAnalysis"),
    )

    private val autoReplySchema = Schema.obj(
        properties = mapOf(
            "detectedDialect" to Schema.string(description = "اللهجة المكتشفة"),
            "autoReplyText" to Schema.string(description = "النص المقترح للرد الآلي المتئد والمتقن بلباقة عربية عالية"),
            "emergency" to Schema.boolean(description = "true إذا كانت الرسالة تتضمن طارئاً أو مرضا خطيرا أو حادثا أو وفاة، وفقط في هذه الحالة"),
            "emergencyReason" to Schema.string(description = "سبب تفعيل درع الطوارئ إن وجد، وإلا فارغ", nullable = true),
        ),
        optionalProperties = listOf("emergencyReason"),
    )

    private val nudgeSchema = Schema.obj(
        properties = mapOf(
            "initiativeMessage" to Schema.string(description = "رسالة المبادرة الدافئة لنبض الود"),
            "toneDescription" to Schema.string(description = "وصف وجيز للنبرة المستخدمة"),
        ),
    )

    private val smartModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = smartReplySchema
            },
            systemInstruction = masterSystemPrompt,
        )
    }

    private val autoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.4f
                responseMimeType = "application/json"
                responseSchema = autoReplySchema
            },
            systemInstruction = masterSystemPrompt,
        )
    }

    private val nudgeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.8f
                responseMimeType = "application/json"
                responseSchema = nudgeSchema
            },
            systemInstruction = masterSystemPrompt,
        )
    }

    /**
     * وضع أ) smart_reply: يحلل الرسالة الواردة ويولد 6 تصنيفات من الردود اللبقة مرتبة حسب أولوية الشخص
     */
    suspend fun generateSmartReplies(
        incomingMessage: String,
        senderName: String,
        recentSentMessages: List<String> = emptyList(),
        preferredDialect: ArabicDialect = ArabicDialect.AUTO,
        orderedCategoryNames: List<String> = ReplyStyleCategory.entries.map { it.displayNameAr },
    ): AiEngineResponse = withContext(Dispatchers.IO) {
        val cleanMsg = incomingMessage.trim()
        if (cleanMsg.isEmpty()) return@withContext AiEngineResponse.Error("الرسالة الواردة فارغة.")

        val prompt = buildSmartReplyPrompt(
            incomingMessage = cleanMsg,
            senderName = senderName,
            recentSentMessages = recentSentMessages,
            preferredDialect = preferredDialect,
            orderedCategoryNames = orderedCategoryNames,
        )

        try {
            val response = withTimeout(TIMEOUT_MS) { smartModel.generateContent(prompt) }
            val text = response.text?.trim()
            if (text.isNullOrEmpty()) return@withContext AiEngineResponse.Error("استجابة النموذج فارغة.")
            parseSmartRepliesJson(text)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart replies timed out", e)
            AiEngineResponse.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي (60 ثانية). يرجى المحاولة مجدداً.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart replies generation failed", e)
            AiEngineResponse.Error(e.localizedMessage ?: "حدث خطأ غير متوقع أثناء تحليل الرسالة وتوليد الردود.")
        }
    }

    internal fun buildSmartReplyPrompt(
        incomingMessage: String,
        senderName: String,
        recentSentMessages: List<String> = emptyList(),
        preferredDialect: ArabicDialect = ArabicDialect.AUTO,
        orderedCategoryNames: List<String> = ReplyStyleCategory.entries.map { it.displayNameAr },
    ): String {
        val safeSender = senderName.trim().ifBlank { "المُرسِل" }
        return buildString {
            append("الوضع: smart_reply\n")
            append("اسم المرسل: $safeSender\n")
            append("الرسالة الواردة: \"$incomingMessage\"\n")
            if (preferredDialect != ArabicDialect.AUTO) {
                append("اللهجة المفضلة للمستخدم: ${preferredDialect.labelAr}\n")
            }
            if (orderedCategoryNames.isNotEmpty()) {
                append("ترتيب التصنيفات المطلوب: ${orderedCategoryNames.joinToString("، ")}\n")
            }
            if (recentSentMessages.isNotEmpty()) {
                append("آخر رسائل أُرسلت له (تجنب تكرارها):\n")
                recentSentMessages.take(3).forEachIndexed { idx, m -> append("${idx + 1}. $m\n") }
            }
            append("المطلوب: تحليل الرسالة واللهجة وكتابة messageAnalysis موجز، وتوليد 3 ردود عربية عالية اللباقة لكل تصنيف من التصنيفات الستة بصيغة JSON مطابقة للمخطط.")
        }
    }

    internal fun parseSmartRepliesJson(jsonText: String): AiEngineResponse {
        return try {
            val json = JSONObject(jsonText)
            val dialect = json.optString("detectedDialect", "فصحى مبسطة").ifBlank { "فصحى مبسطة" }
            val analysis = json.optString("messageAnalysis", "").trim()
            val catArray = json.optJSONArray("categories")
            val map = linkedMapOf<String, List<String>>()

            if (catArray != null) {
                for (i in 0 until catArray.length()) {
                    val obj = catArray.optJSONObject(i) ?: continue
                    val rawName = obj.optString("categoryName").trim()
                    val canonicalName = ReplyStyleCategory.fromDisplayName(rawName)?.displayNameAr ?: rawName
                    val rArr = obj.optJSONArray("replies")
                    val list = buildList {
                        if (rArr != null) {
                            for (j in 0 until rArr.length()) {
                                val r = rArr.optString(j).trim()
                                if (r.isNotEmpty()) add(r)
                            }
                        }
                    }
                    if (canonicalName.isNotEmpty() && list.isNotEmpty()) {
                        map[canonicalName] = list
                    }
                }
            }

            if (map.isEmpty()) {
                AiEngineResponse.Error("لم يتم العثور على ردود مصنفة في استجابة Gemini.")
            } else {
                AiEngineResponse.SmartReplySuccess(
                    detectedDialect = dialect,
                    messageAnalysis = analysis,
                    repliesByCategory = map,
                    rawJson = jsonText,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse smart replies JSON", e)
            AiEngineResponse.Error("تعذّرت قراءة مخرجات التحليل من Gemini.")
        }
    }

    /**
     * وضع ب) auto_reply: يولد رد آلي واحد مع تفعيل درع الطوارئ (Emergency Shield) إن وجد
     */
    suspend fun generateAutoReply(
        incomingMessage: String,
        senderName: String,
        tone: ReplyTone,
        optionalNote: String? = null,
        recentSentMessages: List<String> = emptyList(),
        preferredDialect: ArabicDialect = ArabicDialect.AUTO,
    ): AiEngineResponse = withContext(Dispatchers.IO) {
        val cleanMsg = incomingMessage.trim()
        if (cleanMsg.isEmpty()) return@withContext AiEngineResponse.Error("الرسالة الواردة فارغة.")

        val prompt = buildString {
            append("الوضع: auto_reply\n")
            append("اسم المرسل: $senderName\n")
            append("الرسالة الواردة: \"$cleanMsg\"\n")
            append("النبرة المطلوبة: ${tone.labelAr}\n")
            if (preferredDialect != ArabicDialect.AUTO) {
                append("التزم باللهجة: ${preferredDialect.labelAr}\n")
            }
            if (!optionalNote.isNullOrBlank()) append("ملاحظة توجيهية: $optionalNote\n")
            if (recentSentMessages.isNotEmpty()) {
                append("آخر رسائل أُرسلت له (تجنب تكرارها):\n")
                recentSentMessages.take(3).forEachIndexed { idx, m -> append("${idx + 1}. $m\n") }
            }
            append("المطلوب: فحص درع الطوارئ (emergency) أولاً، وإذا كانت سليمة، توليد رد آلي متقن بلباقة عربية عالية بصيغة JSON.")
        }

        try {
            val response = withTimeout(TIMEOUT_MS) { autoModel.generateContent(prompt) }
            val text = response.text?.trim()
            if (text.isNullOrEmpty()) return@withContext AiEngineResponse.Error("استجابة النموذج فارغة.")

            val json = JSONObject(text)
            val dialect = json.optString("detectedDialect", "فصحى مبسطة")
            val isEmergency = json.optBoolean("emergency", false)
            val emergencyReason = json.optString("emergencyReason").takeIf { it.isNotBlank() }
            val replyText = json.optString("autoReplyText", "")

            AiEngineResponse.AutoReplySuccess(
                detectedDialect = dialect,
                autoReplyText = replyText,
                emergency = isEmergency,
                emergencyReason = emergencyReason,
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Auto reply timed out", e)
            AiEngineResponse.Error("انتهت مهلة الرد الآلي الذكي.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Auto reply generation failed", e)
            AiEngineResponse.Error(e.localizedMessage ?: "حدث خطأ في شبكة الذكاء الاصطناعي.")
        }
    }

    /**
     * وضع ج) nudge_initiative: يصيغ رسالة مبادرة دافئة لنبض الود حسب الفئة ونوع الرسالة بدون ذكر اسم الشخص
     */
    suspend fun generateNudgeInitiative(
        @Suppress("UNUSED_PARAMETER") contactName: String,
        category: RelationshipCategory,
        messageType: NudgeMessageType,
        recentSentMessages: List<String> = emptyList(),
        preferredDialect: ArabicDialect = ArabicDialect.AUTO,
        customSeedText: String? = null,
    ): AiEngineResponse = withContext(Dispatchers.IO) {
        val prompt = buildNudgePrompt(
            category = category,
            messageType = messageType,
            recentSentMessages = recentSentMessages,
            preferredDialect = preferredDialect,
            customSeedText = customSeedText,
        )

        try {
            val response = withTimeout(TIMEOUT_MS) { nudgeModel.generateContent(prompt) }
            val text = response.text?.trim()
            if (text.isNullOrEmpty()) return@withContext AiEngineResponse.Error("استجابة النموذج فارغة.")

            val json = JSONObject(text)
            val msg = json.optString("initiativeMessage", "")
            val toneDesc = json.optString("toneDescription", "")

            AiEngineResponse.NudgeSuccess(
                initiativeMessage = msg,
                toneDescription = toneDesc,
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Nudge initiative timed out", e)
            AiEngineResponse.Error("انتهت مهلة صياغة نبض الود.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Nudge initiative generation failed", e)
            AiEngineResponse.Error(e.localizedMessage ?: "تعذّر الاتصال بخدمة نبض الود.")
        }
    }

    internal fun buildNudgePrompt(
        category: RelationshipCategory,
        messageType: NudgeMessageType,
        recentSentMessages: List<String> = emptyList(),
        preferredDialect: ArabicDialect = ArabicDialect.AUTO,
        customSeedText: String? = null,
    ): String {
        return buildString {
            append("الوضع: nudge_initiative\n")
            append("فئة العلاقة: ${category.labelAr} (أهل / أصدقاء / أحباب)\n")
            append("نوع رسالة نبض الود: ${messageType.labelAr}\n")
            if (preferredDialect != ArabicDialect.AUTO) {
                append("اللهجة المفضلة: ${preferredDialect.labelAr}\n")
            }
            if (!customSeedText.isNullOrBlank()) {
                append("فكرة أو نص المستخدم الأساسي (أعد صياغته بأسلوب بشري دافئ ومتجدد دون تكرار حرفي): $customSeedText\n")
            }
            if (recentSentMessages.isNotEmpty()) {
                append("آخر رسائل أُرسلت له سابقاً (يُمنع تكرارها حرفياً):\n")
                recentSentMessages.take(3).forEachIndexed { idx, m -> append("${idx + 1}. $m\n") }
            }
            append("تنبيه صارم: ممنوع منعاً باتاً ذكر اسم الشخص أو المناداة عليه بـ (يا فلان) داخل نص الرسالة؛ اكتب الرسالة مباشرة وطبيعية كإنسان يطمئن دون أي اسم بصيغة JSON.")
        }
    }

    companion object {
        private const val TAG = "AiReplyEngine"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
    }
}
