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

enum class ReplyRefinementStyle(val labelAr: String, val aiNote: String) {
    SHORTER("أقصر وأسرع", "اجعل الردود الثلاثة قصيرة جداً ومختصرة من ٢ إلى ٦ كلمات بروح بشرية عفوية."),
    WARMER("أدفأ وأقرب", "اجعل الردود الثلاثة دافئة وحنونة جداً وتشعر المرسل بالاهتمام الصادق دون تكلف."),
    FRESH("تغيير الصياغة", "قدّم ٣ صياغات بشرية جديدة ومبتكرة كلياً تختلف عن الأسلوب المعتاد."),
}

/**
 * مولّد الردود الذكية المصنّفة باللغة العربية:
 * يرتب التصنيفات الستة تلقائياً وفق تفضيلات ContactPreferenceEntity للشخص،
 * ويصيغ ردوداً بشرية دافئة وطبيعية لسياق آخر رسالة مع استبعاد التكرار الحرفي لآخر ٣ رسائل.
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
     * يولد جميع التصنيفات الستة مرتبة مع الردود البشرية المقترحة غير المكررة لكل تصنيف
     */
    fun generateCategorizedReplies(
        incomingMessage: IncomingChatMessage?,
        preference: ContactPreferenceEntity?,
        recentSentMessages: List<String> = emptyList(),
    ): List<CategorizedReplyGroup> {
        val ordered = getOrderedCategories(preference)
        val contextKind = detectContextKind(incomingMessage?.messageBody.orEmpty())
        val normalizedRecent = recentSentMessages.map { normalizeText(it) }.toSet()

        return ordered.map { category ->
            val rawCandidates = buildCandidatesForCategory(
                category = category,
                contextKind = contextKind,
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
     * يكيّف الردود فوراً دون انتظار الشبكة عند ضغط المستخدم على (أقصر / أدفأ / تغيير الصياغة)
     */
    fun refineCategoryRepliesLocally(
        category: ReplyStyleCategory,
        incomingBody: String,
        style: ReplyRefinementStyle,
        recentSentMessages: List<String> = emptyList(),
    ): List<String> {
        val contextKind = detectContextKind(incomingBody)
        val basePool = when (style) {
            ReplyRefinementStyle.SHORTER -> buildShortHumanCandidates(category, contextKind)
            ReplyRefinementStyle.WARMER -> buildWarmHumanCandidates(category, contextKind)
            ReplyRefinementStyle.FRESH -> buildCandidatesForCategory(category, contextKind).reversed()
        }
        val normalizedRecent = recentSentMessages.map { normalizeText(it) }.toSet()
        val filtered = basePool.filterNot { normalizeText(it) in normalizedRecent }
        return (if (filtered.isNotEmpty()) filtered else basePool).take(3)
    }

    /**
     * يولد رداً واحداً مناسبًا للرد الآلي وفق النبرة والملاحظة الاختيارية مع تجنب التكرار
     */
    fun generateAutoReplyText(
        @Suppress("UNUSED_PARAMETER") senderName: String,
        incomingBody: String,
        tone: ReplyTone,
        optionalNote: String?,
        recentSentMessages: List<String>,
    ): String {
        val contextKind = detectContextKind(incomingBody)
        val category = when (tone) {
            ReplyTone.ROMANTIC, ReplyTone.AFFECTIONATE -> ReplyStyleCategory.ROMANTIC_GENTLE
            ReplyTone.WISE, ReplyTone.DIPLOMATIC -> ReplyStyleCategory.WISE_COMPOSED
            ReplyTone.FORMAL -> ReplyStyleCategory.POLITE_FORMAL
            ReplyTone.FIRM, ReplyTone.CONCISE -> ReplyStyleCategory.FIRM_STRONG
            ReplyTone.FRIENDLY, ReplyTone.GENTLE -> ReplyStyleCategory.WITTY_PLAYFUL
            ReplyTone.SERIOUS, ReplyTone.SAD -> ReplyStyleCategory.SERIOUS_WARNING
        }

        val candidates = buildCandidatesForCategory(category, contextKind).map { base ->
            val note = optionalNote?.trim().orEmpty()
            if (note.isNotEmpty()) "$base — $note" else base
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
            text.contains("آسف") || text.contains("اسف") || text.contains("اعذرني") ||
                text.contains("معذرة") || text.contains("تأخرت") || text.contains("المعذرة") -> MessageContextKind.APOLOGY
            text.contains("شكر") || text.contains("يعطيك العافية") || text.contains("ما قصرت") ||
                text.contains("تسلم") || text.contains("جزاك الله") -> MessageContextKind.THANKS
            text.contains("موعد") || text.contains("نتقابل") || text.contains("عزيمة") ||
                text.contains("حياك") || text.contains("تفضل") || text.contains("اجتماع") -> MessageContextKind.INVITATION_OR_MEETING
            text.contains("ممكن") || text.contains("تقدر") || text.contains("أبي") ||
                text.contains("أبغى") || text.contains("ابغى") || text.contains("لو سمحت") ||
                text.contains("مساعدة") || text.contains("أرسل") -> MessageContextKind.REQUEST_OR_HELP
            text.contains("وينك") || text.contains("رد") || text.contains("عاجل") ||
                text.contains("بسرعة") || text.contains("ضروري") || text.contains("انتظرك") -> MessageContextKind.URGENT_OR_WAITING
            text.contains("السلام") || text.contains("مرحبا") || text.contains("أهلا") ||
                text.contains("اهلا") || text.contains("صباح") || text.contains("مساء") ||
                text.contains("كيف حالك") || text.contains("شلونك") || text.contains("أخبارك") -> MessageContextKind.GREETING
            else -> MessageContextKind.GENERAL
        }
    }

    private fun buildCandidatesForCategory(
        category: ReplyStyleCategory,
        contextKind: MessageContextKind,
    ): List<String> {
        return when (category) {
            ReplyStyleCategory.ROMANTIC_GENTLE -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "هلا وغلا، والله رسالتك لحالها تعدّل المزاج، كيفك اليوم؟",
                    "يا حي الله هالطلة، أنا بخير دامك بخير، طمّني عنك؟",
                    "مساء الورد، توّ ما نور الجوال بسؤالك، شلون أمورك؟",
                )
                MessageContextKind.APOLOGY -> listOf(
                    "لا تشيل هم أبد، بيننا ما فيه أي زعل، المهم إنك طيب.",
                    "معذور يا غالي، ما حصل إلا كل خير، خذ راحتك تماماً.",
                    "عذرك واصل قبل كلامك، لا تشغل بالك أبد.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "من عيوني الثنتين، دقائق بس وأكون معك.",
                    "حقك علي على التأخير، أنا الحين فاضي لك وتحت أمرك.",
                    "ثواني وأرد عليك بالتفصيل، لا تشيل هم.",
                )
                else -> listOf(
                    "تسلم لي والله، كلامك دايم يثلج الصدر، أبشر باللي يسرّك.",
                    "من عيوني، غالي والطلب رخيص، ولا يهمك أبد.",
                    "الله يسعد قلبك، أقدّر كلامك الطيب هذا من كل قلبي.",
                )
            }

            ReplyStyleCategory.WISE_COMPOSED -> when (contextKind) {
                MessageContextKind.REQUEST_OR_HELP -> listOf(
                    "أبشر، خلّني أشوف الموضوع على رواق وأرجع لك بالرد الصافي.",
                    "من عيوني، برتبها الحين وأعطيك خبر خلال وقت قريب بإذن الله.",
                    "الموضوع يحتاج شوية تركيز، أمهلني شوي وأرد لك بالأنسب.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "معك حق، قاعد أتابعها الحين وبأعطيك العلم أول ما تخلص.",
                    "الأمور تنحل بالهدوء، شغال عليها الآن وبإذن الله تتيسر.",
                    "وصلتني رسالتك ومهتم فيها، دقايق وأرجع لك.",
                )
                else -> listOf(
                    "كلامك عين العقل، خلّنا نمشي على اللي يريّح الجميع.",
                    "أشكرك على صراحتك ووضوحك، وأتفق معك في اللي فيه الخير.",
                    "بارك الله فيك، النظرة الهادئة دايم توصلنا لأفضل حل.",
                )
            }

            ReplyStyleCategory.POLITE_FORMAL -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "وعليكم السلام ورحمة الله، حياك الله ويسعدني تواصلك.",
                    "أهلاً وسهلاً بك، عساك بأتم صحة وعافية.",
                    "حياك الله، تفضل أبشر كيف أقدر أخدمك؟",
                )
                MessageContextKind.THANKS -> listOf(
                    "العفو، هذا واجبنا والله يسعدك ويبارك فيك.",
                    "لا شكر على واجب، تحت أمرك في أي وقت.",
                    "تستاهل كل خير، وشاكر لك لطفك وتقديرك.",
                )
                MessageContextKind.INVITATION_OR_MEETING -> listOf(
                    "مشكورين على الدعوة الكريمة، بشيك جدولي وأأكد لكم الحضور.",
                    "يتشرف حضوركم، فضلاً عطني الوقت المناسب عشان ننسق.",
                    "إن شاء الله معكم في الموعد، شاكر ومقدر دعوتكم.",
                )
                else -> listOf(
                    "شكراً على تواصلك، وصلت الرسالة وبراجعها وأرجع لك قريب.",
                    "أقدّر اهتمامك، بشوف التفاصيل الحين وأوافيك بالخبر.",
                    "لك كل التحية والتقدير، أبشر بناخذ كلامك بعين الاعتبار.",
                )
            }

            ReplyStyleCategory.FIRM_STRONG -> when (contextKind) {
                MessageContextKind.REQUEST_OR_HELP -> listOf(
                    "المعذرة منك، خلّنا ماشيين على اللي اتفقنا عليه قبل بدون تغيير.",
                    "حالياً صعب علي هالشي، نلتزم بالخطة اللي حددناها.",
                    "تمام، اختصر لي المطلوب في نقطتين واضحة عشان ننجزه الحين.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "قاعد أخلصها الحين، أول ما أفرغ بتواصل معك مباشرة.",
                    "وصلتني، والرد النهائي بيكون بعد ما أراجع كل شي بنفسي.",
                    "تمام وصلت، برد عليك أول ما أكون متفرغ.",
                )
                else -> listOf(
                    "واضح كلامك، وقرارنا النهائي نلتزم بالاتفاق الأول.",
                    "مفهوم، بس هذا اللي أقدر ألتزم فيه حالياً.",
                    "خلّنا واضحين من البداية عشان ما نتأخر، هذا الأنسب للكل.",
                )
            }

            ReplyStyleCategory.WITTY_PLAYFUL -> when (contextKind) {
                MessageContextKind.GREETING -> listOf(
                    "وين الغيبة يا بطل! توّ ما نور الجوال برسالتك.",
                    "هلا بصاحب الذوق، فاقدين رسايلك الحلوة، كيف الدنيا معك؟",
                    "حيّ الله هالطلة! القهوة كانت ناقصة لين وصلني كلامك.",
                )
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "هدّ اللعب شوي، جايك بأقصى سرعة بشرية عندي!",
                    "أبشر أبشر، لا تشغّل الإنذار، دقايق وأنا عندك!",
                    "وصل النداء العاجل، الحين بطلع من وضع الصامت لوضع الإنجاز!",
                )
                else -> listOf(
                    "والله فكرة رهيبة، كأنك تقرأ أفكاري قبل القهوة!",
                    "وصلت مع ابتسامة عريضة، خلّنا نرتبها على رواق!",
                    "أبشر بعزّك، ما يردّك إلا لسانك والله.",
                )
            }

            ReplyStyleCategory.SERIOUS_WARNING -> when (contextKind) {
                MessageContextKind.URGENT_OR_WAITING -> listOf(
                    "انتبه بس، الموضوع حساس ومحتاج نتأكد قبل أي خطوة.",
                    "وقف أي إجراء الحين لين نتأكد من التفاصيل بالكامل.",
                    "الوضع ما يحتمل أي غلطة، خلّنا نمشي خطوة خطوة.",
                )
                else -> listOf(
                    "لازم ننتبه لهالنقطة ضروري عشان ما تصير مشاكل بعدين.",
                    "الصراحة تكرار هالشي مو مقبول ولازم ينحل اليوم.",
                    "الموضوع جاد وما يتأجل، لازم نتحرك الحين بمسؤولية.",
                )
            }
        }
    }

    private fun buildShortHumanCandidates(
        category: ReplyStyleCategory,
        @Suppress("UNUSED_PARAMETER") contextKind: MessageContextKind,
    ): List<String> {
        return when (category) {
            ReplyStyleCategory.ROMANTIC_GENTLE -> listOf(
                "من عيوني والله",
                "هلا وغلا، يسعد قلبك",
                "أبشر باللي يسرّك",
            )
            ReplyStyleCategory.WISE_COMPOSED -> listOf(
                "أبشر، برتبها وأرجع لك",
                "كلام سليم، تمّ",
                "على خير بإذن الله",
            )
            ReplyStyleCategory.POLITE_FORMAL -> listOf(
                "حياك الله، أبشر",
                "تحت أمرك، ولا يهمك",
                "مشكور وما قصرت",
            )
            ReplyStyleCategory.FIRM_STRONG -> listOf(
                "تمام، نلتزم بالاتفاق",
                "صعب حالياً، المعذرة",
                "واضح، برد لك بعدين",
            )
            ReplyStyleCategory.WITTY_PLAYFUL -> listOf(
                "أبشر بعزّك!",
                "دقايق وأنا عندك!",
                "يا هلا بهالطلة!",
            )
            ReplyStyleCategory.SERIOUS_WARNING -> listOf(
                "انتبه، تأكد أولاً",
                "لا تسوي شي الحين",
                "الموضوع ما يتأجل",
            )
        }
    }

    private fun buildWarmHumanCandidates(
        category: ReplyStyleCategory,
        @Suppress("UNUSED_PARAMETER") contextKind: MessageContextKind,
    ): List<String> {
        return when (category) {
            ReplyStyleCategory.ROMANTIC_GENTLE -> listOf(
                "وجودك وكلامك يطمنون القلب، الله يحفظك ولا يحرمني منك.",
                "من عيوني الثنتين، أي شي تبيه جاهز لك من كل قلبي.",
                "رسالتك أسعدتني كثير والله، عسى يومك كله فرح وراحة.",
            )
            ReplyStyleCategory.WISE_COMPOSED -> listOf(
                "الله يرضى عليك، خذ راحتك تماماً وأنا معك بكل خطوة.",
                "ما تشيل هم أبداً، بنرتبها سوا بالتي هي أحسن.",
                "أقدّر تعبك واهتمامك كثير، الله يكتب لنا ولك الخير دايم.",
            )
            ReplyStyleCategory.POLITE_FORMAL -> listOf(
                "يسعدني جداً خدمتك والتواصل معك، الله يوفقك ويبارك لك.",
                "على الرحب والسعة دائماً، لك كل التقدير والمحبة.",
                "تشرفت برسالتك الكريمة، أبشر بكل ما يسرك بإذن الله.",
            )
            ReplyStyleCategory.FIRM_STRONG -> listOf(
                "أقدّرك جداً، بس الأنسب لنا الحين نلتزم بالاتفاق المسبق.",
                "معذرة منك يا غالي، هالوقت صعب علي ومستعد نرتبها وقت ثاني.",
                "واضح لي طلبك تماماً، وأعتذر ما أقدر أغيّر الموعد حالياً.",
            )
            ReplyStyleCategory.WITTY_PLAYFUL -> listOf(
                "والله سوالفك تفتح النفس، دقايق وأكون معك على الخط!",
                "يا زين هالطلة والله، خلّنا نرتبها وحنا رايقين!",
                "أبشر من عيوني، مع إن القهوة لسه ما بردت بس تمّ!",
            )
            ReplyStyleCategory.SERIOUS_WARNING -> listOf(
                "حرصاً عليك والله، أفضّل نتأكد من كل التفاصيل قبل ما نخطي.",
                "أخاف عليك من أي تعب، انتظر تأكيدي أولاً الله يحفظك.",
                "خلّنا نكون حذرين هالمرة عشان تمشي الأمور بسلام.",
            )
        }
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
