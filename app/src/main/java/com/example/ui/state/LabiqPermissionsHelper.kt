package com.example.ui.state

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * حالة كافة الأذونات والوصول الخاص بتطبيق "لَبِق"
 */
data class LabiqPermissionsState(
    val notificationListener: Boolean = false,
    val overlayWindow: Boolean = false,
    val sendSms: Boolean = false,
    val receiveSms: Boolean = false,
    val readContacts: Boolean = false,
    val postNotifications: Boolean = true,
    val exactAlarm: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
) {
    val smsBothGranted: Boolean
        get() = sendSms && receiveSms

    val grantedCount: Int
        get() = listOf(
            notificationListener,
            overlayWindow,
            smsBothGranted,
            readContacts,
            postNotifications,
            exactAlarm,
            batteryOptimizationIgnored,
        ).count { it }

    val totalCount: Int = 7
}

object LabiqPermissionsHelper {

    fun readStatus(context: Context): LabiqPermissionsState {
        val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
        val notificationListener = enabledListeners.contains(context.packageName)

        val overlayWindow = Settings.canDrawOverlays(context)

        val sendSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        val receiveSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        val readContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED

        val postNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val exactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return LabiqPermissionsState(
            notificationListener = notificationListener,
            overlayWindow = overlayWindow,
            sendSms = sendSms,
            receiveSms = receiveSms,
            readContacts = readContacts,
            postNotifications = postNotifications,
            exactAlarm = exactAlarm,
            batteryOptimizationIgnored = batteryIgnored,
        )
    }

    fun openNotificationListenerSettings(context: Context) {
        launchSettingsIntent(
            context = context,
            primary = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
    }

    fun openOverlaySettings(context: Context) {
        launchSettingsIntent(
            context = context,
            primary = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ),
        )
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            launchSettingsIntent(
                context = context,
                primary = Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        launchSettingsIntent(
            context = context,
            primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun launchSettingsIntent(context: Context, primary: Intent) {
        primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(primary)
            true
        }.getOrDefault(false)
        if (!launched) {
            openAppDetailsSettings(context)
        }
    }
}
