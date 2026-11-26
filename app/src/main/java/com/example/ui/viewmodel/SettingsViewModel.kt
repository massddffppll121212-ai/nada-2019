package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LabiqApplication
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.model.ArabicDialect
import com.example.data.model.BubbleVisibilityMode
import com.example.data.model.ReplyTone
import com.example.data.settings.LabiqSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: LabiqSettings = LabiqSettings(),
    val contactPreferences: List<ContactPreferenceEntity> = emptyList(),
    val feedbackMessage: String? = null,
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LabiqApplication
    private val repository = app.repository
    private val settingsRepository = app.settingsRepository
    private val feedbackFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        repository.allContactPreferences,
        feedbackFlow,
    ) { settings, preferences, feedback ->
        SettingsUiState(
            settings = settings,
            contactPreferences = preferences,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setDefaultDialect(dialect: ArabicDialect) {
        viewModelScope.launch {
            settingsRepository.setDefaultDialect(dialect)
            feedbackFlow.value = "تم تعيين اللهجة الافتراضية: ${dialect.labelAr}"
        }
    }

    fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) {
        viewModelScope.launch {
            settingsRepository.setBubbleVisibilityMode(mode)
            feedbackFlow.value = "تم ضبط مظهر البالونة: ${mode.labelAr}"
        }
    }

    fun setTripleTapWakeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTripleTapWakeEnabled(enabled)
            feedbackFlow.value = if (enabled) {
                "تم تفعيل إظهار البالونة بالضغط ٣ مرات في أي مكان"
            } else {
                "تم إيقاف إيماءة الضغط ٣ مرات"
            }
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setQuietHoursEnabled(enabled)
            app.nudgeSchedulerEngine.rescheduleAllActiveRules()
            feedbackFlow.value = if (enabled) "تم تفعيل ساعات الهدوء" else "تم إيقاف ساعات الهدوء"
        }
    }

    fun updateQuietHoursRange(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) {
        viewModelScope.launch {
            settingsRepository.setQuietHoursRange(startHour, startMinute, endHour, endMinute)
            app.nudgeSchedulerEngine.rescheduleAllActiveRules()
            feedbackFlow.value = "تم تحديث أوقات ساعات الهدوء"
        }
    }

    fun setEmergencyShieldEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEmergencyShieldEnabled(enabled)
            feedbackFlow.value = if (enabled) {
                "تم تفعيل درع الطوارئ لحماية المحادثات الحرجة"
            } else {
                "تم إيقاف درع الطوارئ"
            }
        }
    }

    fun updateContactPreferredTone(normalizedPhone: String, tone: ReplyTone) {
        viewModelScope.launch {
            repository.updateContactPreferredTone(normalizedPhone, tone)
            feedbackFlow.value = "تم تحديث النبرة المفضلة إلى ${tone.labelAr}"
        }
    }

    fun resetContactPreference(preference: ContactPreferenceEntity) {
        viewModelScope.launch {
            repository.deleteContactPreference(preference.normalizedPhone)
            feedbackFlow.value = "تم تصفير تفضيلات ${preference.displayName}"
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }
}
