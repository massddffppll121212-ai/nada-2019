package com.example.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.model.ArabicDialect
import com.example.data.model.BubbleVisibilityMode
import com.example.data.model.ReplyTone
import com.example.ui.components.LabiqEmptyStateCard
import com.example.ui.components.LabiqSectionHeader
import com.example.ui.components.LabiqStatusPill
import com.example.ui.components.formatArabicTime
import com.example.ui.viewmodel.SettingsUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSelectDialect: (ArabicDialect) -> Unit,
    onSelectBubbleMode: (BubbleVisibilityMode) -> Unit,
    onToggleTripleTapWake: (Boolean) -> Unit,
    onToggleQuietHours: (Boolean) -> Unit,
    onUpdateQuietHoursRange: (Int, Int, Int, Int) -> Unit,
    onToggleEmergencyShield: (Boolean) -> Unit,
    onUpdateContactTone: (String, ReplyTone) -> Unit,
    onResetContactPreference: (ContactPreferenceEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingPreference by remember { mutableStateOf<ContactPreferenceEntity?>(null) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }

    val settings = uiState.settings

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                LabiqSectionHeader(
                    title = "إعدادات الذكاء والحماية",
                    subtitle = "اللهجة الافتراضية، ساعات الهدوء، ودرع الطوارئ",
                    icon = Icons.Filled.Tune,
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = "اللهجة الافتراضية",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "اللهجة الافتراضية للردود",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ArabicDialect.entries.forEach { dialect ->
                                FilterChip(
                                    selected = settings.defaultDialect == dialect,
                                    onClick = { onSelectDialect(dialect) },
                                    label = { Text(dialect.labelAr) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dialect_chip_${dialect.name}"),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = "ساعات الهدوء",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "ساعات الهدوء",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "من ${formatArabicTime(settings.quietStartHour, settings.quietStartMinute)} إلى ${formatArabicTime(settings.quietEndHour, settings.quietEndMinute)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = settings.quietHoursEnabled,
                                onCheckedChange = onToggleQuietHours,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quiet_hours_switch"),
                            )
                        }

                        if (settings.quietHoursEnabled) {
                            OutlinedButton(
                                onClick = { showQuietHoursDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_quiet_hours_btn"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("تخصيص أوقات ساعات الهدوء")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = "درع الطوارئ",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "درع الطوارئ",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "يوقف الرد الآلي فوراً عند رصد مرض أو حادث أو وفاة ويرسل تنبيهاً عاجلاً",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.emergencyShieldEnabled,
                                onCheckedChange = onToggleEmergencyShield,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("emergency_shield_switch"),
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "مظهر وسلوك البالونة العائمة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "اختر كيف تتصرف البالونة على الشاشة لمنع الإزعاج مع إمكانية الإيقاظ السريع.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BubbleVisibilityMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.bubbleVisibilityMode == mode,
                                    onClick = { onSelectBubbleMode(mode) },
                                    label = { Text(mode.labelAr) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("bubble_mode_chip_${mode.name}"),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الإيقاظ بالضغط ٣ مرات في أي مكان",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "عند إخفاء البالونة، اضغط ٣ مرات متتالية على أي مكان بالشاشة لإظهارها فوراً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.tripleTapWakeEnabled,
                                onCheckedChange = onToggleTripleTapWake,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("triple_tap_wake_switch"),
                            )
                        }
                    }
                }
            }

            item {
                LabiqSectionHeader(
                    title = "تفضيلات المحادثات المحفوظة (${uiState.contactPreferences.size})",
                    subtitle = "النبرات والتصنيفات المتعلّمة لكل شخص مع إمكانية التعديل والتصفير",
                    icon = Icons.Filled.PersonPin,
                )
            }

            if (uiState.contactPreferences.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.PersonPin,
                        title = "لا توجد تفضيلات محفوظة بعد",
                        description = "عند استخدامك للبالونة العائمة واختيار الردود لكل شخص، سيتعلم لَبِق أسلوبك المفضل هنا تلقائياً.",
                    )
                }
            } else {
                items(
                    items = uiState.contactPreferences,
                    key = { it.normalizedPhone },
                ) { preference ->
                    ContactPreferenceCard(
                        preference = preference,
                        onEditTone = { editingPreference = preference },
                        onReset = { onResetContactPreference(preference) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    editingPreference?.let { target ->
        EditContactToneDialog(
            preference = target,
            onSelectTone = { newTone ->
                onUpdateContactTone(target.normalizedPhone, newTone)
                editingPreference = null
            },
            onDismiss = { editingPreference = null },
        )
    }

    if (showQuietHoursDialog) {
        QuietHoursRangeDialog(
            startHour = settings.quietStartHour,
            startMinute = settings.quietStartMinute,
            endHour = settings.quietEndHour,
            endMinute = settings.quietEndMinute,
            onSave = { sH, sM, eH, eM ->
                onUpdateQuietHoursRange(sH, sM, eH, eM)
                showQuietHoursDialog = false
            },
            onDismiss = { showQuietHoursDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactPreferenceCard(
    preference: ContactPreferenceEntity,
    onEditTone: () -> Unit,
    onReset: () -> Unit,
) {
    val topCategories = preference.categoryUsageCounts.entries
        .sortedByDescending { it.value }
        .take(3)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_pref_card_${preference.normalizedPhone}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preference.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = preference.normalizedPhone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LabiqStatusPill(
                    label = "النبرة: ${preference.preferredTone.labelAr}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            if (topCategories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    topCategories.forEach { (category, count) ->
                        LabiqStatusPill(
                            label = "$category ($count)",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onEditTone,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("edit_pref_tone_${preference.normalizedPhone}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("تعديل النبرة")
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("reset_pref_${preference.normalizedPhone}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "تصفير",
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تصفير",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditContactToneDialog(
    preference: ContactPreferenceEntity,
    onSelectTone: (ReplyTone) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosenTone by remember { mutableStateOf(preference.preferredTone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تعديل النبرة لـ ${preference.displayName}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReplyTone.primaryChoices.forEach { tone ->
                    FilterChip(
                        selected = chosenTone == tone,
                        onClick = { chosenTone = tone },
                        label = { Text(tone.labelAr) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectTone(chosenTone) },
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
private fun QuietHoursRangeDialog(
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    onSave: (Int, Int, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var sHour by remember { mutableIntStateOf(startHour) }
    var sMinute by remember { mutableIntStateOf(startMinute) }
    var eHour by remember { mutableIntStateOf(endHour) }
    var eMinute by remember { mutableIntStateOf(endMinute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تخصيص ساعات الهدوء") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "بداية الهدوء: ${formatArabicTime(sHour, sMinute)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { sHour = (sHour + 1) % 24 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الساعة: ${sHour.toString().padStart(2, '0')}")
                    }
                    OutlinedButton(
                        onClick = { sMinute = (sMinute + 15) % 60 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الدقيقة: ${sMinute.toString().padStart(2, '0')}")
                    }
                }

                Text(
                    text = "نهاية الهدوء: ${formatArabicTime(eHour, eMinute)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { eHour = (eHour + 1) % 24 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الساعة: ${eHour.toString().padStart(2, '0')}")
                    }
                    OutlinedButton(
                        onClick = { eMinute = (eMinute + 15) % 60 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الدقيقة: ${eMinute.toString().padStart(2, '0')}")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(sHour, sMinute, eHour, eMinute) },
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("حفظ الأوقات")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("إلغاء")
            }
        },
    )
}
