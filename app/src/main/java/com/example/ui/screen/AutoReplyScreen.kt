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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.model.DelayUnit
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyTone
import com.example.ui.components.ContactPickerDialog
import com.example.ui.components.LabiqEmptyStateCard
import com.example.ui.components.LabiqSectionHeader
import com.example.ui.components.LabiqStatusPill
import com.example.ui.components.MessageHistoryItemCard
import com.example.ui.components.shortAr
import com.example.ui.viewmodel.AutoReplyUiState

@Composable
fun AutoReplyScreen(
    uiState: AutoReplyUiState,
    onOpenContactPicker: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onAddRule: (
        rawPhone: String,
        contactName: String,
        platform: MessagingPlatform,
        tone: ReplyTone,
        delayValue: Int,
        delayUnit: DelayUnit,
        optionalNote: String?,
        isAudioReply: Boolean,
    ) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "الرد الآلي الذكي (SMS وواتساب)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "يقرأ رسالة جهة الاتصال المحددة، يتحقق من درع الطوارئ وفترة التهدئة (5 دقائق)، ويدعم الرد الصوتي بالذكاء الاصطناعي (TTS).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("add_auto_reply_rule_btn"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "إضافة رقم جديد",
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("+ إضافة رقم جديد")
                        }
                    }
                }
            }

            item {
                LabiqSectionHeader(
                    title = "القواعد النشطة (${uiState.rules.size})",
                    subtitle = "تحكم في كل جهة اتصال على حدة",
                    icon = Icons.Filled.AutoAwesome,
                )
            }

            if (uiState.rules.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "لا توجد قواعد رد آلي بعد",
                        description = "اضغط على «+ إضافة رقم جديد» لتحديد رقم أو جهة اتصال مع النبرة وزمن التأخير المناسبين.",
                    )
                }
            } else {
                items(
                    items = uiState.rules,
                    key = { it.id },
                ) { rule ->
                    AutoReplyRuleCard(
                        rule = rule,
                        onToggle = { enabled -> onToggleRule(rule.id, enabled) },
                        onDelete = { onDeleteRule(rule.id) },
                    )
                }
            }

            item {
                LabiqSectionHeader(
                    title = "سجل الردود الآلية",
                    subtitle = "الردود التي تم إرسالها تلقائياً مؤخراً",
                    icon = Icons.Filled.History,
                )
            }

            if (uiState.autoReplyLogs.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "سجل الردود الآلية فارغ",
                        description = "ستظهر هنا جميع الردود الآلية المرسلة عبر SMS أو واتساب فور انطلاقها.",
                    )
                }
            } else {
                items(
                    items = uiState.autoReplyLogs.take(15),
                    key = { "auto_log_${it.id}" },
                ) { entry ->
                    MessageHistoryItemCard(entry = entry)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddDialog) {
        AddAutoReplyRuleDialog(
            uiState = uiState,
            onOpenContactPicker = onOpenContactPicker,
            onRequestContactsPermission = onRequestContactsPermission,
            onSave = { phone, name, platform, tone, delayVal, delayUnit, note, isAudio ->
                onAddRule(phone, name, platform, tone, delayVal, delayUnit, note, isAudio)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun AutoReplyRuleCard(
    rule: AutoReplyRuleEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auto_reply_rule_card_${rule.id}"),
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
                        text = rule.contactName.ifBlank { rule.phoneNumber },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = rule.normalizedPhone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = onToggle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_rule_switch_${rule.id}"),
                    )
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_rule_delete_${rule.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف القاعدة",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabiqStatusPill(
                    label = rule.platform.shortAr(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                LabiqStatusPill(
                    label = "النبرة: ${rule.tone.labelAr}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                LabiqStatusPill(
                    label = "${rule.delayValue} ${rule.delayUnit.labelAr}",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Filled.Schedule,
                )
                if (rule.isAudioReply) {
                    LabiqStatusPill(
                        label = "🔊 رد صوتي ذكي (TTS)",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }

            if (!rule.optionalNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ملاحظة: ${rule.optionalNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAutoReplyRuleDialog(
    uiState: AutoReplyUiState,
    onOpenContactPicker: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onSave: (
        phone: String,
        name: String,
        platform: MessagingPlatform,
        tone: ReplyTone,
        delayValue: Int,
        delayUnit: DelayUnit,
        note: String?,
        isAudioReply: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var phoneInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf(MessagingPlatform.BOTH) }
    var selectedTone by remember { mutableStateOf(ReplyTone.GENTLE) }
    var delayText by remember { mutableStateOf("15") }
    var selectedDelayUnit by remember { mutableStateOf(DelayUnit.SECONDS) }
    var noteInput by remember { mutableStateOf("") }
    var isAudioReply by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "إضافة قاعدة رد آلي",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onOpenContactPicker()
                        showContactPicker = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("pick_contact_auto_reply_btn"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Contacts, contentDescription = "اختر من جهات الاتصال")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اختيار من جهات الاتصال")
                }

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("رقم الهاتف") },
                    placeholder = { Text("مثال: 0501234567 أو +966...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_reply_phone_input"),
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("اسم الشخص (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_reply_name_input"),
                )

                Text(
                    text = "المنصة:",
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MessagingPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = selectedPlatform == platform,
                            onClick = { selectedPlatform = platform },
                            label = { Text(platform.shortAr()) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text(
                    text = "النبرة المطلوبة:",
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReplyTone.primaryChoices.forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
                            label = { Text(tone.labelAr) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text(
                    text = "زمن التأخير قبل الإرسال:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = delayText,
                        onValueChange = { value -> delayText = value.filter { it.isDigit() } },
                        label = { Text("المدة") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(96.dp),
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DelayUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = selectedDelayUnit == unit,
                                onClick = { selectedDelayUnit = unit },
                                label = { Text(unit.labelAr) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("ملاحظة توجيهية (اختياري)") },
                    placeholder = { Text("مثال: أخبره أنني في اجتماع وسأعود له") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الرد الصوتي بالذكاء الاصطناعي (TTS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "تحويل وتوليد الرد الآلي إلى صوت مسموع بذكاء",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isAudioReply,
                        onCheckedChange = { isAudioReply = it },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_reply_audio_switch"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val delayVal = delayText.toIntOrNull()?.coerceAtLeast(1) ?: 15
                    onSave(
                        phoneInput,
                        nameInput,
                        selectedPlatform,
                        selectedTone,
                        delayVal,
                        selectedDelayUnit,
                        noteInput,
                        isAudioReply,
                    )
                },
                enabled = phoneInput.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_auto_reply_rule_btn"),
            ) {
                Text("حفظ القاعدة")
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

    if (showContactPicker) {
        ContactPickerDialog(
            contacts = uiState.deviceContacts,
            hasContactsPermission = uiState.hasContactsPermission,
            isLoading = uiState.isLoadingContacts,
            onRequestPermission = onRequestContactsPermission,
            onSelectContact = { contact ->
                phoneInput = contact.rawPhone
                nameInput = contact.displayName
                showContactPicker = false
            },
            onDismiss = { showContactPicker = false },
        )
    }
}
