package com.example.messaging

/**
 * نتيجة تصفية الرسالة الواردة لتجاهل الرسائل غير الحوارية
 */
sealed class MessageFilterResult {
    data object Accepted : MessageFilterResult()
    data class Ignored(val reason: IgnoreReason) : MessageFilterResult()
}

enum class IgnoreReason(val labelAr: String) {
    EMPTY_OR_STICKER("ملصق أو رسالة وسائط فارغة"),
    OTP_VERIFICATION("رمز تحقق (OTP)"),
    BANKING_ALERT("تنبيه بنكي أو مالي"),
    SYSTEM_OR_DELETED("رسالة نظام أو محذوفة"),
}

/**
 * مرشّح ذكي لتجاهل رموز التحقق (OTP)، الرسائل البنكية الآلية، والملصقات الفارغة
 */
object MessageFilter {

    private val PLACEHOLDER_EXACT_SET = setOf(
        "ملصق",
        "sticker",
        "صورة",
        "photo",
        "image",
        "فيديو",
        "video",
        "gif",
        "صورة gif",
        "مقطع صوتي",
        "رسالة صوتية",
        "voice message",
        "audio",
        "مستند",
        "document",
        "file",
        "جهة اتصال",
        "contact",
        "موقع",
        "الموقع",
        "location",
        "تم حذف هذه الرسالة",
        "حذفت هذه الرسالة",
        "رسالة محذوفة",
        "this message was deleted",
        "you deleted this message",
        "waiting for this message",
        "في انتظار هذه الرسالة",
    )

    private val PLACEHOLDER_PREFIXES = listOf(
        "📷",
        "🎥",
        "📹",
        "🎵",
        "🎤",
        "🎙",
        "📄",
        "📎",
        "📍",
        "💟",
        "🎭",
        "GIF",
    )

    private val OTP_KEYWORDS = listOf(
        "رمز التحقق",
        "كود التحقق",
        "رمز التفعيل",
        "كود التفعيل",
        "رمز التأكيد",
        "كود التأكيد",
        "رمز الدخول",
        "رمز الأمان",
        "كلمة المرور لمرة واحدة",
        "لا تشارك الرمز",
        "لا تشاركه مع أحد",
        "لا تشارك هذا الرمز",
        "otp",
        "verification code",
        "verify code",
        "security code",
        "one-time password",
        "one time password",
        "passcode",
        "2fa",
        "auth code",
        "login code",
        "pin code",
    )

    private val BANKING_SENDER_HINTS = listOf(
        "alrajhi", "rajhi", "snb", "alahli", "alinma", "riyadbank", "sab", "sabb",
        "anb", "albilad", "aljazira", "stcpay", "urpay", "tamara", "tabby",
        "mada", "visa", "mastercard", "cib", "nbe", "qnb", "emiratesnbd", "adcb",
        "مصرف الراجحي", "الراجحي", "البنك الأهلي", "بنك الإنماء", "بنك الرياض",
        "بنك البلاد", "بنك الجزيرة", "العربي", "ساب", "مدى",
    )

    private val BANKING_STRONG_PATTERNS = listOf(
        "بطاقة مدى",
        "بطاقة ائتمانية",
        "بطاقة:",
        "الرصيد المتاح",
        "رصيد الحساب",
        "رقم الحساب",
        "حساب رقم",
        "عملية شراء",
        "سحب نقدي",
        "شراء عبر نقاط البيع",
        "شراء إنترنت",
        "إيداع بمبلغ",
        "خصم بمبلغ",
        "تم خصم",
        "حوالة واردة",
        "حوالة صادرة",
        "مبلغ العملية",
        "فاتورة سداد",
        "pos purchase",
        "atm withdrawal",
        "available balance",
        "debited from",
        "credited to",
        "iban",
    )

    private val OTP_CODE_REGEX = Regex("\\b\\d{4,8}\\b")
    private val ARABIC_DIGITS_MAP = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
    )

    fun evaluate(sender: String, body: String): MessageFilterResult {
        val cleanBody = normalizeDigits(body).trim()
        val cleanSender = sender.trim()

        if (isEmptyOrStickerOrPlaceholder(cleanBody)) {
            return MessageFilterResult.Ignored(IgnoreReason.EMPTY_OR_STICKER)
        }

        if (isOtpMessage(cleanBody)) {
            return MessageFilterResult.Ignored(IgnoreReason.OTP_VERIFICATION)
        }

        if (isBankingAlert(cleanSender, cleanBody)) {
            return MessageFilterResult.Ignored(IgnoreReason.BANKING_ALERT)
        }

        return MessageFilterResult.Accepted
    }

    fun isEmptyOrStickerOrPlaceholder(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true

        // إزالة محارف الاتجاه والوسائط
        val stripped = trimmed
            .replace(Regex("[\\u200E\\u200F\\u202A-\\u202E\\uFEFF]"), "")
            .trim()
        if (stripped.isEmpty()) return true

        val lower = stripped.lowercase()
        if (lower in PLACEHOLDER_EXACT_SET) return true

        // مثل "📷 صورة" أو "🎤 رسالة صوتية (0:05)"
        if (PLACEHOLDER_PREFIXES.any { stripped.startsWith(it, ignoreCase = true) }) {
            val withoutIcon = stripped.dropWhile { !it.isLetterOrDigit() }.trim().lowercase()
            if (withoutIcon.isEmpty() || PLACEHOLDER_EXACT_SET.any { withoutIcon.startsWith(it) }) {
                return true
            }
        }

        // إذا كانت الرسالة مجرد رموز/مسافات بدون أي حرف أو رقم
        val hasLetterOrDigit = stripped.any { it.isLetterOrDigit() }
        if (!hasLetterOrDigit) return true

        return false
    }

    fun isOtpMessage(rawText: String): Boolean {
        val text = normalizeDigits(rawText).lowercase()
        if (OTP_KEYWORDS.any { text.contains(it) }) {
            // إذا وردت عبارة رمز التحقق مع أرقام أو تحذير بعدم المشاركة
            if (OTP_CODE_REGEX.containsMatchIn(text) ||
                text.contains("لا تشارك") ||
                text.contains("do not share") ||
                text.contains("valid for") ||
                text.contains("صالح لمدة")
            ) {
                return true
            }
            // أو إذا كانت رسالة قصيرة جداً وتحتوي كلمة التحقق/OTP صراحة
            if (text.length <= 120) return true
        }

        // صيغ مثل: "G-123456 is your Google verification code" أو "Your code is 492011"
        if (Regex("(?:code|رمز|كود)[:\\s-]*\\d{4,8}", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
            return true
        }
        return false
    }

    fun isBankingAlert(sender: String, rawText: String): Boolean {
        val text = normalizeDigits(rawText).lowercase()
        val lowerSender = sender.lowercase()

        val senderIsBank = BANKING_SENDER_HINTS.any { lowerSender.contains(it) }
        val hasStrongBankPattern = BANKING_STRONG_PATTERNS.any { text.contains(it) }
        if (hasStrongBankPattern) return true

        val mentionsCurrencyOrAmount =
            text.contains("sar") || text.contains("ر.س") || text.contains("ريال") ||
                text.contains("aed") || text.contains("egp") || text.contains("usd")
        val mentionsTransactionVerb =
            text.contains("خصم") || text.contains("إيداع") || text.contains("سحب") ||
                text.contains("حوالة") || text.contains("الرصيد") || text.contains("بطاقة") ||
                text.contains("مبلغ")

        if (senderIsBank && (mentionsCurrencyOrAmount || mentionsTransactionVerb)) {
            return true
        }
        return false
    }

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(ARABIC_DIGITS_MAP[ch] ?: ch)
        }
        return sb.toString()
    }
}
