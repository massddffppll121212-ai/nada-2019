package com.example.data.model

/**
 * المنصة المستهدفة للرسائل أو الردود الآلية
 */
enum class MessagingPlatform(val labelAr: String) {
    SMS("رسائل SMS"),
    WHATSAPP("كلا واتساب (الرسمي والأعمال)"),
    WHATSAPP_OFFICIAL("واتساب الرسمي"),
    WHATSAPP_BUSINESS("واتساب للأعمال"),
    BOTH("SMS وكلا واتساب");

    val isWhatsAppFamily: Boolean
        get() = this == WHATSAPP || this == WHATSAPP_OFFICIAL || this == WHATSAPP_BUSINESS

    val targetWhatsAppPackage: String?
        get() = when (this) {
            WHATSAPP_OFFICIAL -> "com.whatsapp"
            WHATSAPP_BUSINESS -> "com.whatsapp.w4b"
            else -> null
        }
}

/**
 * وضع ظهور البالونة العائمة على الشاشة
 */
enum class BubbleVisibilityMode(val labelAr: String, val descriptionAr: String) {
    AUTO_HIDE_TRIPLE_TAP(
        labelAr = "اختفاء ذكي (٣ ضغطات)",
        descriptionAr = "تختفي تلقائياً عند عدم الاستخدام وتظهر عند الضغط ٣ مرات في أي مكان",
    ),
    ULTRA_TRANSPARENT(
        labelAr = "شفافة جداً",
        descriptionAr = "تتحول لدائرة شبه شفافة لا تحجب المحتوى وتبرز عند اللمس أو ٣ ضغطات",
    ),
    ALWAYS_VISIBLE(
        labelAr = "ظاهرة دائماً",
        descriptionAr = "تبقى ظاهرة بشكل مستمر مع إمكانية طيّها يدوياً للحافة",
    ),
}

/**
 * اللهجة الافتراضية المفضلة للردود
 */
enum class ArabicDialect(val labelAr: String) {
    AUTO("كشف تلقائي ذكي"),
    YEMENI("يمنية"),
    GULF("خليجية"),
    EGYPTIAN("مصرية"),
    LEVANTINE("شامية"),
    MAGHREBI("مغاربية"),
    MSA("فصحى مبسطة"),
}

/**
 * نبرة الصياغة المستخدمة في الرد أو الرسالة
 */
enum class ReplyTone(val labelAr: String) {
    SAD("حزين"),
    FIRM("حازم"),
    ROMANTIC("رومانسي"),
    SERIOUS("جاد"),
    WISE("حكيم"),
    GENTLE("لطيف"),
    FORMAL("رسمي"),
    FRIENDLY("ودود"),
    AFFECTIONATE("محب ودافئ"),
    CONCISE("مختصر"),
    DIPLOMATIC("دبلوماسي ولَبِق");

    companion object {
        /** النبرات الست الأساسية المطلوبة في شاشات الرد الآلي وتفضيلات المحادثات */
        val primaryChoices: List<ReplyTone> = listOf(
            SAD,
            FIRM,
            ROMANTIC,
            SERIOUS,
            WISE,
            GENTLE,
        )
    }
}

/**
 * التصنيفات الستة المعتمدة للردود المقترحة في البالونة العائمة بألوان مميزة
 */
enum class ReplyStyleCategory(
    val displayNameAr: String,
    val shortBadgeAr: String,
    val mappedTone: ReplyTone,
    val colorHex: Long,
    val containerColorHex: Long,
) {
    ROMANTIC_GENTLE(
        displayNameAr = "رومانسي / لطيف",
        shortBadgeAr = "لطيف",
        mappedTone = ReplyTone.ROMANTIC,
        colorHex = 0xFFC2466E,
        containerColorHex = 0xFFFCE8EF,
    ),
    WISE_COMPOSED(
        displayNameAr = "حكيم / رزين",
        shortBadgeAr = "حكيم",
        mappedTone = ReplyTone.WISE,
        colorHex = 0xFF0F5C6E,
        containerColorHex = 0xFFE2F3F7,
    ),
    POLITE_FORMAL(
        displayNameAr = "مؤدب / رسمي",
        shortBadgeAr = "مؤدب",
        mappedTone = ReplyTone.FORMAL,
        colorHex = 0xFF395285,
        containerColorHex = 0xFFE9EEF9,
    ),
    FIRM_STRONG(
        displayNameAr = "حازم / قوي",
        shortBadgeAr = "حازم",
        mappedTone = ReplyTone.FIRM,
        colorHex = 0xFFB86B1B,
        containerColorHex = 0xFFFDF0DF,
    ),
    WITTY_PLAYFUL(
        displayNameAr = "ساخر ذكي / مرح",
        shortBadgeAr = "مرح",
        mappedTone = ReplyTone.FRIENDLY,
        colorHex = 0xFF744A9B,
        containerColorHex = 0xFFF2EBFB,
    ),
    SERIOUS_WARNING(
        displayNameAr = "جاد / تحذيري",
        shortBadgeAr = "تحذيري",
        mappedTone = ReplyTone.SERIOUS,
        colorHex = 0xFFB33838,
        containerColorHex = 0xFFFCE9E9,
    );

    companion object {
        fun fromDisplayName(name: String): ReplyStyleCategory? {
            return entries.firstOrNull { it.displayNameAr == name || it.name == name }
        }
    }
}

/**
 * وحدة زمن التأخير للرد الآلي الذكي
 */
enum class DelayUnit(val labelAr: String, val millisMultiplier: Long) {
    SECONDS("ثوانٍ", 1_000L),
    MINUTES("دقائق", 60_000L),
    HOURS("ساعات", 3_600_000L),
}

/**
 * فئة جهة الاتصال في ميزة "نبض الود"
 */
enum class RelationshipCategory(val labelAr: String) {
    FAMILY("أهل"),
    FRIENDS("أصدقاء"),
    LOVED_ONES("أحباب"),
}

/**
 * وحدة التكرار في ميزة "نبض الود"
 */
enum class RepeatUnit(val labelAr: String) {
    HOURS("ساعات"),
    DAYS("يوم"),
    WEEKS("أسبوع"),
    MONTHS("شهر"),
}

/**
 * نوع رسالة نبض الود
 */
enum class NudgeMessageType(val labelAr: String) {
    LOVE("حب"),
    MORNING("صباحية"),
    JUMAA("جمعة مباركة"),
    CHECK_IN("اطمئنان"),
    CUSTOM("نص مخصص"),
    GREETING("تحية وسلام"),
    SUPPLICATION("دعاء ومودة"),
    MISS_YOU("شوق وتواصل"),
    SPECIAL_OCCASION("مناسبة وتهنئة");

    companion object {
        /** الأنواع الخمسة المعتمدة في واجهة إضافة رسالة ود */
        val primaryChoices: List<NudgeMessageType> = listOf(
            LOVE,
            MORNING,
            JUMAA,
            CHECK_IN,
            CUSTOM,
        )
    }
}

/**
 * مصدر الرسالة في السجل
 */
enum class MessageSourceType(val labelAr: String) {
    AUTO_REPLY("رد آلي"),
    NUDGE("نبض الود"),
    MANUAL_SUGGESTION("اقتراح لَبِق"),
}

/**
 * التصنيفات الافتراضية لترتيب الردود السريعة
 */
object DefaultReplyCategories {
    val DEFAULT_ORDER: List<String> = ReplyStyleCategory.entries.map { it.displayNameAr }
}
