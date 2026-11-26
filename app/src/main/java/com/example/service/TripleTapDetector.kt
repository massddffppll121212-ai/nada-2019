package com.example.service

/**
 * كاشف الضغطات الثلاثية (Triple-Tap Detector) لإظهار بالونة لَبِق من وضع الاختفاء أو الشفافية الفائقة:
 * يراقب أوقات الضغطات المتتالية ويرجع true بمجرد تسجيل ٣ ضغطات ضمن النافذة الزمنية المحددة.
 */
class TripleTapDetector(
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    private val minIntervalMillis: Long = DEFAULT_MIN_INTERVAL_MILLIS,
    private val requiredTaps: Int = REQUIRED_TAPS,
) {
    private val tapTimestamps = ArrayDeque<Long>()

    @Synchronized
    fun registerTap(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val last = tapTimestamps.lastOrNull()
        if (last != null && (nowMillis - last) < minIntervalMillis) {
            return false
        }

        tapTimestamps.addLast(nowMillis)
        while (tapTimestamps.isNotEmpty() && (nowMillis - tapTimestamps.first()) > windowMillis) {
            tapTimestamps.removeFirst()
        }

        if (tapTimestamps.size >= requiredTaps) {
            tapTimestamps.clear()
            return true
        }
        return false
    }

    @Synchronized
    fun reset() {
        tapTimestamps.clear()
    }

    companion object {
        const val DEFAULT_WINDOW_MILLIS = 1_100L
        const val DEFAULT_MIN_INTERVAL_MILLIS = 45L
        const val REQUIRED_TAPS = 3
    }
}
