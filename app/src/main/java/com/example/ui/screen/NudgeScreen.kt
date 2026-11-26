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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit
import com.example.ui.components.ContactPickerDialog
import com.example.ui.components.LabiqEmptyStateCard
import com.example.ui.components.LabiqSectionHeader
import com.example.ui.components.LabiqStatusPill
import com.example.ui.components.MessageHistoryItemCard
import com.example.ui.components.formatArabicDateTime
import com.example.ui.components.formatArabicTime
import com.example.ui.components.shortAr
import com.example.ui.viewmodel.NudgeUiState

@Composable
fun NudgeScreen(
    uiState: NudgeUiState,
    onSelectCategoryFilter: (RelationshipCategory?) -> Unit,
    onOpenContactPicker: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onAddNudgeRule: (
        rawPhone: String,
        contactName: String,
        category: RelationshipCategory,
        platform: MessagingPlatform,
        repeatInterval: Int,
        repeatUnit: RepeatUnit,
        scheduledHour: Int,
        scheduledMinute: Int,
        messageType: NudgeMessageType,
        customMessageText: String?,
        smartVariationEnabled: Boolean,
    ) -> Unit,
    onTogglePaused: (NudgeRuleEntity) -> Unit,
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
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "نبض الود (الأهل والأصدقاء والأحباب)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "جدول رسائل تواصل دافئة ومتنوعة تلقائياً مع احترام ساعات الهدوء ومنع تكرار آخر 3 رسائل.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("add_nudge_rule_btn"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "إضافة رسالة ود",
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("+ إضافة رسالة ود")
                        }
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryFilter == null,
                            onClick = { onSelectCategoryFilter(null) },
                            label = { Text("الكل (${uiState.rules.size})") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                    items(RelationshipCategory.entries) { category ->
                        val count = uiState.rules.count { it.relationshipCategory == category }
                        FilterChip(
                            selected = uiState.selectedCategoryFilter == category,
                            onClick = { onSelectCategoryFilter(category) },
                            label = { Text("${category.labelAr} ($count)") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }

            item {
                LabiqSectionHeader(
                    title = "الجداول النشطة (${uiState.filteredRules.size})",
                    subtitle = "يمكنك الإيقاف المؤقت لأي شخص في أي وقت",
                    icon = Icons.Filled.Favorite,
                )
            }

            if (uiState.filteredRules.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.Favorite,
                        title = "لا توجد رسائل ود مجدولة",
                        description = "أضف أول رسالة ود للأهل أو الأصدقاء أو الأحباب لتبقى على تواصل دائم بأسلوب دافئ.",
                    )
                }
            } else {
                items(
                    items = uiState.filteredRules,
                    key = { it.id },
                ) { rule ->
                    NudgeRuleCard(
                        rule = rule,
                        onTogglePaused = { onTogglePaused(rule) },
                        onDelete = { onDeleteRule(rule.id) },
                    )
                }
            }

            item {
                LabiqSectionHeader(
                    title = "سجل إشعارات ورسائل نبض الود",
                    subtitle = "الرسائل والتنبيهات الصادرة مؤخراً",
                    icon = Icons.Filled.History,
                )
            }

            if (uiState.sentNudges.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "لا يوجد سجل لنبض الود بعد",
                        description = "سيظهر هنا سجل رسائل الود المرسلة وتواريخها فور حلول موعدها.",
                    )
                }
            } else {
                items(
                    items = uiState.sentNudges.take(15),
                    key = { "nudge_log_${it.id}" },
                ) { entry ->
                    MessageHistoryItemCard(entry = entry)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddDialog) {
        AddNudgeRuleDialog(
            uiState = uiState,
            onOpenContactPicker = onOpenContactPicker,
            onRequestContactsPermission = onRequestContactsPermission,
            onSave = { phone, name, category, platform, interval, unit, hour, minute, msgType, customText, smartVar ->
                onAddNudgeRule(
                    phone,
                    name,
                    category,
                    platform,
                    interval,
                    unit,
                    hour,
                    minute,
                    msgType,
                    customText,
                    smartVar,
                )
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NudgeRuleCard(
    rule: NudgeRuleEntity,
    onTogglePaused: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nudge_rule_card_${rule.id}"),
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
                        text = rule.contactName,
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
                    OutlinedButton(
                        onClick = onTogglePaused,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nudge_pause_btn_${rule.id}"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = if (rule.isPaused) {
                                Icons.Filled.PlayCircleOutline
                            } else {
                                Icons.Filled.PauseCircleOutline
                            },
                            contentDescription = if (rule.isPaused) "استئناف" else "إيقاف مؤقت",
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (rule.isPaused) "استئناف" else "إيقاف مؤقت")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nudge_delete_btn_${rule.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف الجدول",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LabiqStatusPill(
                    label = rule.relationshipCategory.labelAr,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                LabiqStatusPill(
                    label = rule.messageType.labelAr,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                LabiqStatusPill(
                    label = "كل ${rule.repeatInterval} ${rule.repeatUnit.labelAr} • ${formatArabicTime(rule.scheduledHour, rule.scheduledMinute)}",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Filled.Schedule,
                )
                LabiqStatusPill(
                    label = rule.platform.shortAr(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (rule.smartVariationEnabled) {
                    LabiqStatusPill(
                        label = "تنويع ذكي",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = Icons.Filled.AutoAwesome,
                    )
                }
            }

            if (!rule.customMessageText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "النص المخصص: «${rule.customMessageText}»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (rule.isPaused) {
                    "الحالة: متوقف مؤقتاً"
                } else {
                    "الموعد القادم: ${formatArabicDateTime(rule.nextTriggerAt)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddNudgeRuleDialog(
    uiState: NudgeUiState,
    onOpenContactPicker: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onSave: (
        phone: String,
        name: String,
        category: RelationshipCategory,
        platform: MessagingPlatform,
        repeatInterval: Int,
        repeatUnit: RepeatUnit,
        scheduledHour: Int,
        scheduledMinute: Int,
        messageType: NudgeMessageType,
        customText: String?,
        smartVariation: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var phoneInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(RelationshipCategory.FAMILY) }
    var selectedPlatform by remember { mutableStateOf(MessagingPlatform.WHATSAPP) }
    var repeatIntervalText by remember { mutableStateOf("1") }
    var selectedRepeatUnit by remember { mutableStateOf(RepeatUnit.WEEKS) }
    var scheduledHour by remember { mutableIntStateOf(9) }
    var scheduledMinute by remember { mutableIntStateOf(0) }
    var selectedMessageType by remember { mutableStateOf(NudgeMessageType.CHECK_IN) }
    var customMessageInput by remember { mutableStateOf("") }
    var smartVariation by remember { mutableStateOf(true) }
    var showContactPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "إضافة رسالة ود",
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
                        .testTag("pick_contact_nudge_btn"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Contacts, contentDescription = "اختر شخصاً")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اختيار من جهات الاتصال")
                }

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("رقم الهاتف") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nudge_phone_input"),
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("الاسم") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nudge_name_input"),
                )

                Text("الفئة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelationshipCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelAr) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("المنصة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MessagingPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = selectedPlatform == platform,
                            onClick = { selectedPlatform = platform },
                            label = { Text(platform.shortAr()) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("التكرار:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = repeatIntervalText,
                        onValueChange = { value -> repeatIntervalText = value.filter { it.isDigit() } },
                        label = { Text("كل") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(80.dp),
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RepeatUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = selectedRepeatUnit == unit,
                                onClick = { selectedRepeatUnit = unit },
                                label = { Text(unit.labelAr) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                Text("الوقت المفضل (${formatArabicTime(scheduledHour, scheduledMinute)}):", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { scheduledHour = (scheduledHour + 1) % 24 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الساعة: ${scheduledHour.toString().padStart(2, '0')}")
                    }
                    OutlinedButton(
                        onClick = { scheduledMinute = (scheduledMinute + 15) % 60 },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("الدقيقة: ${scheduledMinute.toString().padStart(2, '0')}")
                    }
                }

                Text("نوع الرسالة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NudgeMessageType.primaryChoices.forEach { msgType ->
                        FilterChip(
                            selected = selectedMessageType == msgType,
                            onClick = { selectedMessageType = msgType },
                            label = { Text(msgType.labelAr) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (selectedMessageType == NudgeMessageType.CUSTOM) {
                    OutlinedTextField(
                        value = customMessageInput,
                        onValueChange = { customMessageInput = it },
                        label = { Text("النص المخصص") },
                        placeholder = { Text("اكتب رسالتك أو الفكرة الأساسية هنا...") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nudge_custom_text_input"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "التنويع الذكي",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "إعادة الصياغة بأسلوب دافئ متجدد لتجنب التكرار",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = smartVariation,
                        onCheckedChange = { smartVariation = it },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nudge_smart_variation_switch"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val interval = repeatIntervalText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    onSave(
                        phoneInput,
                        nameInput,
                        selectedCategory,
                        selectedPlatform,
                        interval,
                        selectedRepeatUnit,
                        scheduledHour,
                        scheduledMinute,
                        selectedMessageType,
                        customMessageInput,
                        smartVariation,
                    )
                },
                enabled = phoneInput.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_nudge_rule_btn"),
            ) {
                Text("حفظ وجدولة")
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
