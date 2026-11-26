package com.example.messaging

import android.app.Notification
import com.example.data.model.MessagingPlatform

/**
 * تعريف تطبيقات الدردشة والرسائل المدعومة في مستمع الإشعارات
 */
data class ChatAppInfo(
    val packageName: String,
    val appNameAr: String,
    val platform: MessagingPlatform,
)

object SupportedChatApps {

    const val PACKAGE_WHATSAPP_OFFICIAL = "com.whatsapp"
    const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    private val KNOWN_APPS: Map<String, ChatAppInfo> = listOf(
        ChatAppInfo(PACKAGE_WHATSAPP_OFFICIAL, "واتساب الرسمي", MessagingPlatform.WHATSAPP_OFFICIAL),
        ChatAppInfo(PACKAGE_WHATSAPP_BUSINESS, "واتساب للأعمال", MessagingPlatform.WHATSAPP_BUSINESS),
        ChatAppInfo("org.telegram.messenger", "تيليجرام", MessagingPlatform.BOTH),
        ChatAppInfo("org.telegram.messenger.web", "تيليجرام", MessagingPlatform.BOTH),
        ChatAppInfo("org.thunderdog.challegram", "تيليجرام X", MessagingPlatform.BOTH),
        ChatAppInfo("com.google.android.apps.messaging", "رسائل SMS", MessagingPlatform.SMS),
        ChatAppInfo("com.android.mms", "رسائل SMS", MessagingPlatform.SMS),
        ChatAppInfo("com.samsung.android.messaging", "رسائل سامسونج", MessagingPlatform.SMS),
        ChatAppInfo("com.facebook.orca", "ماسنجر", MessagingPlatform.BOTH),
        ChatAppInfo("org.thoughtcrime.securesms", "سيجنال", MessagingPlatform.BOTH),
        ChatAppInfo("com.viber.voip", "فايبر", MessagingPlatform.BOTH),
        ChatAppInfo("com.instagram.android", "إنستغرام", MessagingPlatform.BOTH),
        ChatAppInfo("com.snapchat.android", "سناب شات", MessagingPlatform.BOTH),
    ).associateBy { it.packageName }

    fun resolve(packageName: String, notificationCategory: String? = null): ChatAppInfo? {
        KNOWN_APPS[packageName]?.let { return it }
        if (notificationCategory == Notification.CATEGORY_MESSAGE) {
            return ChatAppInfo(
                packageName = packageName,
                appNameAr = "تطبيق محادثة",
                platform = MessagingPlatform.BOTH,
            )
        }
        return null
    }

    fun isWhatsApp(packageName: String): Boolean {
        return packageName == PACKAGE_WHATSAPP_OFFICIAL || packageName == PACKAGE_WHATSAPP_BUSINESS
    }

    fun whatsAppLabel(packageName: String?): String = when (packageName) {
        PACKAGE_WHATSAPP_OFFICIAL -> "واتساب الرسمي"
        PACKAGE_WHATSAPP_BUSINESS -> "واتساب للأعمال"
        else -> "واتساب"
    }

    fun toggleOtherWhatsAppPackage(currentPackage: String?): String {
        return if (currentPackage == PACKAGE_WHATSAPP_BUSINESS) {
            PACKAGE_WHATSAPP_OFFICIAL
        } else {
            PACKAGE_WHATSAPP_BUSINESS
        }
    }

    fun isSmsApp(packageName: String): Boolean {
        return KNOWN_APPS[packageName]?.platform == MessagingPlatform.SMS
    }
}
