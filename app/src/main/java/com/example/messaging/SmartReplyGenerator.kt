package com.example.messaging

import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.model.ReplyStyleCategory
import com.example.data.model.ReplyTone

/**
 * مجموعة ردود مقترحة تابعة لأحد التصنيفات الستة الملوّنة
 */
data class CategorizedReplyGroup(
    val category: ReplyStyleCategory,
    val usageCount: Int,
    val replies: List<String>,
)

/**
 * مولّد الردود الذكية المصنّفة باللغة العربية:
 * يرتب التصنيفات الستة تلقائياً وفق تفضيلات ContactPreferenceEntity للشخص،
 * ويصيغ ردوداً مناسبة لسياق آخر رسالة مع استبعاد التكرار الحرفي لآخر ٣ رسائل.
 */
class SmartReplyGenerator {

    /**
     * يرتب التصنيفات الستة بناءً على سجل ContactPreferenceEntity لهذا الشخص
     * بحيث يظهر التصنيف الأكثر اختياراً أولاً (في السطر الأول).
     */
    fun getOrderedCategories(preference: ContactPreferenceEntity?): List<ReplyStyleCategory> {
        if (preference == null) return ReplyStyleCategory.entries

        val counts = preference.categoryUsageCounts
        val savedOrder = preference.orderedCategories

        return ReplyStyleCategory.entries.sortedWith(
            compareByDescending<ReplyStyleCategory> { counts[it.displayNameAr] ?: 0 }
                .thenByDescending { it.displayNameAr == preference.lastUsedCategory }
                .thenBy { category ->
                    val idx = savedOrder.indexOf(category.displayNameAr)
                    if (idx == -1) Int.MAX_VALUE else idx
                }
                .thenBy { it.ordinal }
        )
    }

    /**
     * يولد جميع التصنيفات الستة مرتبة مع الردود المقترحة غير المكررة لكل تصنيف
     */
    fun generateCategorizedReplies(
        incomingMessage: IncomingChatMessage?,
        preference: ContactPreferenceEntity?,
        recentSentMessages: List<String> = emptyList(),
    ): List<CategorizedReplyGroup> {
        val ordered = getOrderedCategories(preference)
        val contextKind = detectContextKind(incomingMessage?.messageBody.orEmpty())
        val normalizedRecent = recentSentMessages.map { normalizeText(it) }.toSet()
        val firstName = extractFirstName(incomingMessage?.displayName.orEmpty())

        return ordered.map { category ->
            val rawCandidates = buildCandidatesForCategory(
                category = category,
                contextKind = contextKind,
                firstName = firstName,
            )
            val nonRepeated = rawCandidates.filterNot { normalizeText(it) in normalizedRecent }
            val finalReplies = (if (nonRepeated.isNotEmpty()) nonRepeated else rawCandidates).take(3)
            CategorizedReplyGroup(
                category = category,
                usageCount = preference?.categoryUsageCounts?.get(category.displayNameAr) ?: 0,
                replies = finalReplies,
            )
        }
    }

    /**
     * يولد رداً واحداً مناسبًا للرد الآلي وفق النبرة والملاحظة الاختيارية مع تجنب التكرار
     */
    fun generateAutoReplyText(
        senderName: String,
        incomingBody: String,
        tone: ReplyTone,
        optionalNote: String?,
        recentSentMessages: List<String>,
    ): String {
        val firstName = extractFirstName(senderName)
        val contextKind = detectContextKind(incomingBody)
        val category = when (tone) {
            ReplyTone.ROMANTIC, ReplyTone.AFFECTIONATE -> ReplyStyleCategory.ROMANTIC_GENTLE
            ReplyTone.WISE, ReplyTone.DIPLOMATIC -> ReplyStyleCategory.WISE_COMPOSED
            ReplyTone.FORMAL -> ReplyStyleCategory.POLITE_FORMAL
            ReplyTone.FIRM, ReplyTone.CONCISE -> ReplyStyleCategory.FIRM_STRONG
            ReplyTone.FRIENDLY, ReplyTone.GENTLE -> ReplyStyleCategory.WITTY_PLAYFUL
            ReplyTone.SERIOUS, ReplyTone.SAD -> ReplyStyleCategory.SERIOUS_WARNING
        }

        val candidates = buildCandidatesForCategory(category, contextKind, firstName).map { base ->
            val note = optionalNote?.trim().orEmpty()
            if (note.isNotEmpty()) "$base ($note)" else base
        }
        val normalizedRecent = recentSentMessages.map { normalizeText(it) }.toSet()
        return candidates.firstOrNull { normalizeText(it) !in normalizedRecent }
            ?: candidates.first()
    }

    private enum class MessageContextKind {
        GREETING,
        APOLOGY,
        REQUEST_OR_HELP,
        INVITATION_OR_MEETING,
        URGENT_OR_WAITING,
        THANKS,
        GENERAL,
    }

    private fun detectContextKind(body: String): MessageContextKind {
        val text = body.lowercase()
        return when {
            text.contains("آسف") || text.contains("اعذرني") || text.contains("معذرة") ||
                text.contains("تأخرت") || text.contains("المعذرة") -> MessageContextKind.APOLOGY
            text.contains("شكر") || text.contains("يعطيك العافية") || text.contains("ما قصرت") ||
                text.contains("تسلم") || text.contains("جزاك الله") -> MessageContextKind.THANKS
            text.contains("موعد") || text.contains("نتقابل") || text.contains("عزيمة") ||
                text.contains("حياك") || text.contains("تفضل") || text.contains("اجتماع") -> MessageContextKind.INVITATION_OR_MEETING
            text.contains("ممكن") || text.contains("تقدر") || text.contains("أبي") ||
                text.contains("أبغى") || text.contains("لو سمحت") || text.contains("مساعدة") ||
                text.contains("أرسل") -> MessageContextKind.REQUEST_OR_HELP
            text.contains("وينك") || text.contains("رد") || text.contains("عاجل") ||
                text.contains("بسرعة") || text.contains("ضروري") || text.contains("انتظرك") -> MessageContextKind.URGENT_OR_WAITING
            text.contains("السلام") || text.contains("مرحبا") || text.contains("أهلا") ||
                text.contains("صباح") || text.contains("مساء") || text.contains("كيف حالك") ||
                text.contains("شلونك") || text.contains("أخبارك") -> MessageContextKind.GREETING
            else -> MessageContextKind.GENERAL
        }
    }

    private fun buildCandidatesForCategory(
        category: ReplyStyleCategory,
        contextKind: MessageContextKind,
        firstName: String,
    ): List<String> {
        val namePrefix = if (firstName.isNotEmpty()) "يا $firstName" else ""
        val politeName = if (firstName.isNotEmpty()) " $firstName" else ""

        return when (category) {
            ReplyStyleCategory.ROMANTIC_GENTLE -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "هلا وغلا$namePrefix، وجودك يسعد القلب دايم، أنا بخير بشوفتك، طمّني عنك؟",
                    "مساء الورد واللطف، أسعدتني رسالتك جداً، أتمنى يومك مليان راحة وبهجة.",
                    "يا أهلاً بالروح الطيبة، نورت يومي برسالتك، الله يسعد قلبك.",
                )
                MessageContextKind.APOLOGY -> listOf(
                    "لا تشيل هم أبداً، وجودك يغني عن أي عذر، وأقدّر اهتمامك من القلب.",
                    "معذور يا غالي، ما بيننا إلا كل ود وتقدير، خذ راحتك تماماً.",
                    "عذرك مقبول بكل حب، المهم إنك بخير وطيب.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "أبشر من عيوني، دقائق وأكون معك بكل اهتمام، لا تشيل هم.",
                    "حقك علي على التأخير، أنا متواجد الآن وتحت أمرك.",
                    "جايك حالاً بكل ود، ثواني بسيطة بس.",
                )
                else -> listOf(
                    "تسلم لي والله، كلامك دايم يترك أثر جميل، أبشر باللي يسرّك.",
                    "من عيوني والله، غالي والطلب رخيص، يسعدني دايم أكون عند حسن ظنك.",
                    "الله يسعدك ويجبر خاطرك، أقدّر تواصلك الدافئ هذا جداً.",
                )
            }

            ReplyStyleCategory.WISE_COMPOSED -> when (contextKind) {
                MessageContextKind.REQUEST_OR_HELP -> listOf(
                    "أقدّر ثقتك، دعني أراجع التفاصيل بهدوء وأعود لك بردٍ وافٍ ومرتب.",
                    "بكل سرور، سأرتب الأولويات وأوافيك بالأنسب خلال وقت قصير بإذن الله.",
                    "أمر مهم يستحق التروّي؛ أمهلني قليلاً لأرتّب لك الصورة كاملة.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "كل تأخيرة وفيها خيرة، أتابع الموضوع الآن وسأضعك في الصورة فور اتضاحها.",
                    "الأمور تُحل بالهدوء والترتيب؛ أعمل عليها الآن وسأتواصل معك قريباً.",
                    "وصلتني رسالتك وأقدر أهميتها، أمنحها الأولوية حالياً.",
                )
                else -> listOf(
                    "كلام سليم ومتزن، دعنا نمضي على ما فيه المصلحة والراحة للجميع.",
                    "أشكرك على وضوحك وحسن طرحك، وأتفق معك في السعي للأصلح دائماً.",
                    "بارك الله فيك، النظرة الهادئة للأمور تقود دائماً لأفضل النتائج.",
                )
            }

            ReplyStyleCategory.POLITE_FORMAL -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "وعليكم السلام ورحمة الله وبركاته$politeName، أهلاً بك، أشكرك على تواصلك الكريم وأتمنى لك دوام التوفيق.",
                    "أهلاً وسهلاً بك، يسعدني تواصلك، أرجو أن تكون في أتم الصحة والعافية.",
                    "حياك الله، شاكراً لك حسن تواصلك، تفضل كيف يمكنني مساعدتك؟",
                )
                MessageContextKind.THANKS -> listOf(
                    "العفو، هذا واجبي ويسعدني دائماً التعاون معكم بكل تقدير.",
                    "لا شكر على واجب، أتشرف بخدمتكم وتحت أمركم في أي وقت.",
                    "الشكر موصول لكم على حسن تعاملكم وكريم تقديركم.",
                )
                MessageContextKind.INVITATION_OR_MEETING -> listOf(
                    "أشكركم جزيل الشكر على الدعوة الكريمة، سأؤكد لكم الموعد المناسب بعد مراجعة جدولي.",
                    "يشرفني ذلك، فضلاً زودني بالتوقيت المقترح للتنسيق والاعتماد.",
                    "ممتن لتنسيقكم، يسعدني الحضور والمشاركة في الموعد المتفق عليه.",
                )
                else -> listOf(
                    "شكراً لتواصلك الكريم، تم استلام رسالتك وسيتم الرد عليك بالتفصيل في أقرب وقت ممكن.",
                    "أقدّر اهتمامك وتواصلك، سأراجع المطلوب وأوافيك بالمستجدات رسمياً.",
                    "لك خالص التحية والتقدير، تم أخذ ملاحظتك بعين الاعتبار.",
                )
            }

            ReplyStyleCategory.FIRM_STRONG -> when (contextKind) {
                MessageContextKind.REQUEST_OR_HELP -> listOf(
                    "وصلتني رسالتك؛ سألتزم بما هو متفق عليه وبالمواعيد المحددة دون تغيير.",
                    "أعتذر، لا يناسبني هذا التعديل حالياً، نلتزم بالخطة الأصلية.",
                    "مفهوم، حدّد المطلوب بدقة في نقاط واضحة حتى ننجز الأمر مباشرة.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "الموضوع قيد التنفيذ الآن، وسأتواصل معك فور الانتهاء ولا داعي للاستعجال.",
                    "وصلت الرسالة، الرد النهائي سيكون بعد إتمام المراجعة اللازمة.",
                    "نعم، تم الاستلام؛ سأرد عليك عند التفرغ مباشرة.",
                )
                else -> listOf(
                    "واضح تماماً، القرار النهائي هو الالتزام بما تم الاتفاق عليه مسبقاً.",
                    "تم الاطلاع، وسأتعامل مع الأمر وفق الأولويات المعتمدة فقط.",
                    "أشكرك على الاختصار، لن نمضي في هذا المسار إلا بضوابط واضحة.",
                )
            }

            ReplyStyleCategory.WITTY_PLAYFUL -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "يا مرحبا ومسهلا$namePrefix! توّ ما نور الجوال، أخبارك يا بطل؟",
                    "أهلاً بصاحب الذوق الرفيع، افتقدنا رسائلك الحلوة، كيف الأمور؟",
                    "حيّ الله هالطلة! قهوتي كانت ناقصة لين وصلت رسالتك.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "هدّ السرعة شوي، أنا قادم بأقصى سرعة متاحة بشرياً!",
                    "أبشر أبشر، لا تشغّل صفارة الإنذار، دقايق وأنا عندك!",
                    "سمعت النداء العاجل، جاري الانتقال من وضع الصامت لوضع الإنجاز!",
                )
                else -> listOf(
                    "فكرة رهيبة الصراحة، كأنك تقرأ أفكاري قبل القهوة!",
                    "تم الاستلام بنجاح مع ابتسامة عريضة، خلّنا نرتبها على رواق!",
                    "أبشر بعزّك، ما يردّك إلا لسانك يا صاحب السعادة.",
                )
            }

            ReplyStyleCategory.SERIOUS_WARNING -> when (contextKind) {
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "تنبيه مهم: هذا الأمر حساس ويحتاج دقة عالية قبل أي خطوة، انتظر تأكيدي أولاً.",
                    "أرجو عدم اتخاذ أي إجراء حالياً حتى نتحقق من كافة التفاصيل رسمياً.",
                    "الوضع يتطلب حذراً تاماً؛ سنتابع الموضوع خطوة بخطوة لتجنب أي خطأ.",
                )
                else -> listOf(
                    "يرجى الانتباه: الالتزام بهذا الشرط ضروري جداً لتفادي أي تبعات لاحقة.",
                    "أود التنبيه بوضوح أن تكرار هذا الأمر غير مقبول ويجب معالجته فوراً.",
                    "الموضوع جاد ولا يحتمل التأجيل أو التهاون؛ نرجو التحرك السريع والمسؤول.",
                )
            }
        }
    }

    private fun extractFirstName(displayName: String): String {
        val cleaned = displayName.trim()
        if (cleaned.isEmpty() || cleaned.any { it.isDigit() } && cleaned.none { it.isLetter() }) {
            return ""
        }
        return cleaned.split(Regex("\\s+")).firstOrNull().orEmpty()
    }

    private fun normalizeText(text: String): String {
        return text
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace(Regex("[\\p{Punct}،؛؟]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }
}
