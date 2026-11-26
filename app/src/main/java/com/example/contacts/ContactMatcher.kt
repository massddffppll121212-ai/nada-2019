package com.example.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * نتيجة مطابقة جهة الاتصال من سجل الهاتف
 */
data class MatchedContact(
    val contactId: Long,
    val displayName: String,
    val rawPhone: String,
    val normalizedPhone: String,
    val photoUri: String? = null,
)

/**
 * كلاس ContactMatcher:
 * مسؤول عن توحيد صيغ أرقام الهواتف (بما يشمل الأرقام العربية الشرقية ورموز الدول)
 * وربط الرقم أو الاسم المرسل بجهة الاتصال الحقيقية في الهاتف بدقة.
 */
class ContactMatcher(private val context: Context) {

    private val phoneCache = ConcurrentHashMap<String, MatchedContact>()
    private val nameCache = ConcurrentHashMap<String, MatchedContact>()

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun invalidateCache() {
        phoneCache.clear()
        nameCache.clear()
    }

    /**
     * يحول الأرقام العربية/الفارسية إلى أرقام لاتينية ويزيل محارف الاتجاه المخفية
     */
    fun sanitizeInput(raw: String): String {
        if (raw.isEmpty()) return ""
        val builder = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '٠'..'٩' -> builder.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> builder.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
                '\u2066', '\u2067', '\u2068', '\u2069', '\uFEFF' -> Unit
                else -> builder.append(ch)
            }
        }
        return builder.toString().trim()
    }

    /**
     * يوحّد صيغة رقم الهاتف إلى الصيغة الدولية القياسية (مثل +966501234567)
     */
    fun normalizePhone(
        rawPhone: String,
        defaultCountryCode: String = inferDefaultCountryCode(),
    ): String {
        val cleaned = sanitizeInput(rawPhone)
        if (cleaned.isEmpty()) return ""

        // إذا كان المُرسِل اسماً نصياً (مثل رسائل البنوك والجهات: AlRajhi) نُعيده كما هو
        val hasLetters = cleaned.any { it.isLetter() }
        if (hasLetters) {
            return cleaned
        }

        val hasLeadingPlus = cleaned.startsWith("+")
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return cleaned

        // أرقام الطوارئ أو الخدمات القصيرة (3-6 أرقام)
        if (digitsOnly.length <= 6) {
            return digitsOnly
        }

        return when {
            hasLeadingPlus -> "+$digitsOnly"
            digitsOnly.startsWith("00") && digitsOnly.length > 4 -> "+${digitsOnly.substring(2)}"
            digitsOnly.startsWith(defaultCountryCode) && digitsOnly.length >= defaultCountryCode.length + 8 ->
                "+$digitsOnly"
            digitsOnly.startsWith("0") -> {
                val nationalNumber = digitsOnly.trimStart('0')
                if (nationalNumber.isEmpty()) digitsOnly else "+$defaultCountryCode$nationalNumber"
            }
            else -> "+$defaultCountryCode$digitsOnly"
        }
    }

    /**
     * يستخرج الرقم الوطني الجوهري بدون رمز الدولة أو الأصفار البادئة للمقارنة الدقيقة
     */
    fun extractNationalCore(rawPhone: String): String {
        val cleaned = sanitizeInput(rawPhone)
        val digits = cleaned.filter { it.isDigit() }
        if (digits.isEmpty()) return ""

        var core = if (digits.startsWith("00")) digits.substring(2) else digits
        for (code in KNOWN_COUNTRY_CODES) {
            if (core.startsWith(code) && core.length - code.length >= 7) {
                core = core.substring(code.length)
                break
            }
        }
        return core.trimStart('0')
    }

    /**
     * يتحقق مما إذا كان رقمان يعودان لنفس الخط الهاتفي باختلاف التنسيق أو رمز الدولة
     */
    fun areNumbersEquivalent(phoneA: String, phoneB: String): Boolean {
        val normA = normalizePhone(phoneA)
        val normB = normalizePhone(phoneB)
        if (normA.isEmpty() || normB.isEmpty()) return false
        if (normA.equals(normB, ignoreCase = true)) return true

        val digitsA = sanitizeInput(phoneA).filter { it.isDigit() }
        val digitsB = sanitizeInput(phoneB).filter { it.isDigit() }
        if (digitsA.isEmpty() || digitsB.isEmpty()) return false
        if (digitsA == digitsB) return true

        val coreA = extractNationalCore(phoneA)
        val coreB = extractNationalCore(phoneB)
        if (coreA.length >= 7 && coreB.length >= 7) {
            if (coreA == coreB) return true
            val minLen = minOf(coreA.length, coreB.length)
            if (minLen >= 8) {
                val suffixLen = minOf(9, minLen)
                if (coreA.takeLast(suffixLen) == coreB.takeLast(suffixLen)) return true
            }
        }
        return false
    }

    /**
     * يطابق رقم الهاتف مع جهات اتصال الجهاز بدقة
     */
    suspend fun findContactByPhone(rawPhone: String): MatchedContact? = withContext(Dispatchers.IO) {
        val normalized = normalizePhone(rawPhone)
        if (normalized.isEmpty()) return@withContext null

        phoneCache[normalized]?.let { return@withContext it }
        if (!hasContactsPermission()) return@withContext null

        // المرحلة 1: البحث السريع عبر PhoneLookup المفهرس من النظام
        lookupViaPhoneLookupUri(rawPhone)?.let { match ->
            phoneCache[normalized] = match
            phoneCache[match.normalizedPhone] = match
            return@withContext match
        }
        if (normalized != rawPhone) {
            lookupViaPhoneLookupUri(normalized)?.let { match ->
                phoneCache[normalized] = match
                phoneCache[match.normalizedPhone] = match
                return@withContext match
            }
        }

        // المرحلة 2: مطابقة دقيقة عبر مقارنة الأرقام الموحّدة لجميع الأرقام المخزنة
        val allContacts = queryAllContactsInternal()
        val match = allContacts.firstOrNull { contact ->
            areNumbersEquivalent(rawPhone, contact.rawPhone) ||
                areNumbersEquivalent(normalized, contact.normalizedPhone)
        }
        if (match != null) {
            phoneCache[normalized] = match
            phoneCache[match.normalizedPhone] = match
        }
        match
    }

    /**
     * يبحث عن جهة اتصال بالاسم المعروض (مفيد لإشعارات واتساب التي تعرض الاسم فقط)
     */
    suspend fun findContactByName(displayName: String): MatchedContact? = withContext(Dispatchers.IO) {
        val cleanedQuery = sanitizeInput(displayName)
        if (cleanedQuery.isEmpty()) return@withContext null

        val key = normalizeArabicName(cleanedQuery)
        nameCache[key]?.let { return@withContext it }
        if (!hasContactsPermission()) return@withContext null

        val allContacts = queryAllContactsInternal()
        val exactMatch = allContacts.firstOrNull {
            it.displayName.equals(cleanedQuery, ignoreCase = true)
        }
        val match = exactMatch ?: allContacts.firstOrNull {
            normalizeArabicName(it.displayName) == key
        }
        if (match != null) {
            nameCache[key] = match
        }
        match
    }

    /**
     * يحدد تلقائياً هل المرسل رقم هاتف أم اسم جهة اتصال ويطابقه
     */
    suspend fun resolveIncomingSender(sender: String): MatchedContact? {
        val cleaned = sanitizeInput(sender)
        if (cleaned.isEmpty()) return null
        val digitCount = cleaned.count { it.isDigit() }
        val looksLikePhone = digitCount >= 6 && cleaned.none { it.isLetter() }
        return if (looksLikePhone) {
            findContactByPhone(cleaned)
        } else {
            findContactByName(cleaned) ?: findContactByPhone(cleaned)
        }
    }

    /**
     * يُرجع جميع جهات الاتصال التي تملك أرقام هواتف، مجمّعة وموحّدة دون تكرار
     */
    suspend fun getAllContacts(): List<MatchedContact> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()
        queryAllContactsInternal()
            .distinctBy { it.normalizedPhone }
            .sortedBy { it.displayName }
    }

    private fun lookupViaPhoneLookupUri(phoneQuery: String): MatchedContact? {
        val sanitized = sanitizeInput(phoneQuery)
        if (sanitized.isEmpty()) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(sanitized),
        )
        val projection = arrayOf(
            ContactsContract.PhoneLookup._ID,
            ContactsContract.PhoneLookup.DISPLAY_NAME,
            ContactsContract.PhoneLookup.NUMBER,
            ContactsContract.PhoneLookup.PHOTO_URI,
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup._ID))
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.DISPLAY_NAME))
                        .orEmpty()
                    val number = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.NUMBER))
                        ?: sanitized
                    val photo = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.PHOTO_URI))
                    MatchedContact(
                        contactId = id,
                        displayName = name.ifBlank { number },
                        rawPhone = number,
                        normalizedPhone = normalizePhone(number),
                        photoUri = photo,
                    )
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun queryAllContactsInternal(): List<MatchedContact> {
        val results = mutableListOf<MatchedContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                while (cursor.moveToNext()) {
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    if (rawNumber.isEmpty()) continue
                    val normalized = normalizePhone(rawNumber)
                    if (normalized.isEmpty()) continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    results.add(
                        MatchedContact(
                            contactId = cursor.getLong(idIdx),
                            displayName = name.ifBlank { rawNumber },
                            rawPhone = rawNumber,
                            normalizedPhone = normalized,
                            photoUri = cursor.getString(photoIdx),
                        )
                    )
                }
            }
        }
        return results
    }

    private fun inferDefaultCountryCode(): String {
        val tm = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        val iso = (tm?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country)
            .uppercase(Locale.ROOT)
        return ISO_TO_CALLING_CODE[iso] ?: DEFAULT_FALLBACK_COUNTRY_CODE
    }

    private fun normalizeArabicName(input: String): String {
        return sanitizeInput(input)
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase(Locale.ROOT)
    }

    companion object {
        private const val DEFAULT_FALLBACK_COUNTRY_CODE = "966"

        // مرتبة تنازلياً حسب الطول لتفادي التداخل (مثل 966 قبل 96)
        private val KNOWN_COUNTRY_CODES = listOf(
            "966", "971", "965", "974", "973", "968", "962", "961",
            "963", "964", "967", "970", "212", "213", "216", "218",
            "249", "222", "252", "253", "269", "90", "44", "33", "49",
            "20", "1", "7",
        )

        private val ISO_TO_CALLING_CODE = mapOf(
            "SA" to "966",
            "AE" to "971",
            "KW" to "965",
            "QA" to "974",
            "BH" to "973",
            "OM" to "968",
            "JO" to "962",
            "LB" to "961",
            "SY" to "963",
            "IQ" to "964",
            "YE" to "967",
            "PS" to "970",
            "EG" to "20",
            "MA" to "212",
            "DZ" to "213",
            "TN" to "216",
            "LY" to "218",
            "SD" to "249",
            "US" to "1",
            "CA" to "1",
            "GB" to "44",
            "TR" to "90",
        )
    }
}
