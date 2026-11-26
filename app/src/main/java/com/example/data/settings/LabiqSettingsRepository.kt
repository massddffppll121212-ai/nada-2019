package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ArabicDialect
import com.example.data.model.BubbleVisibilityMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.labiqDataStore: DataStore<Preferences> by preferencesDataStore(name = "labiq_settings")

/**
 * حالة إعدادات التطبيق المحفوظة
 */
data class LabiqSettings(
    val masterEnabled: Boolean = false,
    val defaultDialect: ArabicDialect = ArabicDialect.AUTO,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0,
    val emergencyShieldEnabled: Boolean = true,
    val bubbleVisibilityMode: BubbleVisibilityMode = BubbleVisibilityMode.AUTO_HIDE_TRIPLE_TAP,
    val tripleTapWakeEnabled: Boolean = true,
) {
    /**
     * يتحقق مما إذا كانت الساعة والدقيقة تقع ضمن ساعات الهدوء المحددة
     */
    fun isInQuietHours(hour: Int, minute: Int): Boolean {
        if (!quietHoursEnabled) return false
        val targetMinutes = hour * 60 + minute
        val startMinutes = quietStartHour * 60 + quietStartMinute
        val endMinutes = quietEndHour * 60 + quietEndMinute

        return if (startMinutes <= endMinutes) {
            targetMinutes in startMinutes until endMinutes
        } else {
            // فترة تمتد عبر منتصف الليل (مثال: 22:00 إلى 07:00)
            targetMinutes >= startMinutes || targetMinutes < endMinutes
        }
    }
}

/**
 * مستودع إعدادات "لَبِق" باستخدام Jetpack DataStore
 */
class LabiqSettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val DEFAULT_DIALECT = stringPreferencesKey("default_dialect")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_START_MINUTE = intPreferencesKey("quiet_start_minute")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val QUIET_END_MINUTE = intPreferencesKey("quiet_end_minute")
        val EMERGENCY_SHIELD_ENABLED = booleanPreferencesKey("emergency_shield_enabled")
        val BUBBLE_VISIBILITY_MODE = stringPreferencesKey("bubble_visibility_mode")
        val TRIPLE_TAP_WAKE_ENABLED = booleanPreferencesKey("triple_tap_wake_enabled")
    }

    val settingsFlow: Flow<LabiqSettings> = context.labiqDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toLabiqSettings() }

    suspend fun currentSettings(): LabiqSettings = settingsFlow.first()

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.MASTER_ENABLED] = enabled
        }
    }

    suspend fun setDefaultDialect(dialect: ArabicDialect) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DIALECT] = dialect.name
        }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_ENABLED] = enabled
        }
    }

    suspend fun setQuietHoursRange(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.QUIET_START_HOUR] = startHour.coerceIn(0, 23)
            prefs[Keys.QUIET_START_MINUTE] = startMinute.coerceIn(0, 59)
            prefs[Keys.QUIET_END_HOUR] = endHour.coerceIn(0, 23)
            prefs[Keys.QUIET_END_MINUTE] = endMinute.coerceIn(0, 59)
        }
    }

    suspend fun setEmergencyShieldEnabled(enabled: Boolean) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_SHIELD_ENABLED] = enabled
        }
    }

    suspend fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.BUBBLE_VISIBILITY_MODE] = mode.name
        }
    }

    suspend fun setTripleTapWakeEnabled(enabled: Boolean) {
        context.labiqDataStore.edit { prefs ->
            prefs[Keys.TRIPLE_TAP_WAKE_ENABLED] = enabled
        }
    }

    private fun Preferences.toLabiqSettings(): LabiqSettings {
        val dialectName = this[Keys.DEFAULT_DIALECT]
        val dialect = dialectName?.let {
            runCatching { ArabicDialect.valueOf(it) }.getOrNull()
        } ?: ArabicDialect.AUTO

        val visibilityModeName = this[Keys.BUBBLE_VISIBILITY_MODE]
        val visibilityMode = visibilityModeName?.let {
            runCatching { BubbleVisibilityMode.valueOf(it) }.getOrNull()
        } ?: BubbleVisibilityMode.AUTO_HIDE_TRIPLE_TAP

        return LabiqSettings(
            masterEnabled = this[Keys.MASTER_ENABLED] ?: false,
            defaultDialect = dialect,
            quietHoursEnabled = this[Keys.QUIET_HOURS_ENABLED] ?: true,
            quietStartHour = this[Keys.QUIET_START_HOUR] ?: 22,
            quietStartMinute = this[Keys.QUIET_START_MINUTE] ?: 0,
            quietEndHour = this[Keys.QUIET_END_HOUR] ?: 7,
            quietEndMinute = this[Keys.QUIET_END_MINUTE] ?: 0,
            emergencyShieldEnabled = this[Keys.EMERGENCY_SHIELD_ENABLED] ?: true,
            bubbleVisibilityMode = visibilityMode,
            tripleTapWakeEnabled = this[Keys.TRIPLE_TAP_WAKE_ENABLED] ?: true,
        )
    }
}
