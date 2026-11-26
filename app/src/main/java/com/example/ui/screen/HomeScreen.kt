package com.example.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.IncomingMessageWithSuggestions
import com.example.data.local.entity.SuggestedReplyLogEntity
import com.example.data.model.ReplyStyleCategory
import com.example.ui.components.LabiqEmptyStateCard
import com.example.ui.components.LabiqSectionHeader
import com.example.ui.components.LabiqStatusPill
import com.example.ui.components.MessageHistoryItemCard
import com.example.ui.components.formatArabicDateTime
import com.example.ui.components.shortAr
import com.example.ui.state.LabiqPermissionsState
import com.example.ui.theme.LabiqEmeraldDeep
import com.example.ui.theme.LabiqGoldSoft
import com.example.ui.theme.LabiqSage
import com.example.ui.theme.LabiqSuccess
import com.example.ui.viewmodel.HomeAiAnalysisState
import com.example.ui.viewmodel.HomeUiState

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onToggleMasterSwitch: (Boolean) -> Unit,
    onActivateNotificationListener: () -> Unit,
    onActivateOverlayPermission: () -> Unit,
    onActivateSmsPermission: () -> Unit,
    onActivateContactsPermission: () -> Unit,
    onActivatePostNotificationsPermission: () -> Unit,
    onActivateExactAlarmPermission: () -> Unit,
    onActivateBatteryOptimization: () -> Unit,
    onSenderInputChanged: (String) -> Unit = {},
    onMessageInputChanged: (String) -> Unit = {},
    onAnalyzeWithGemini: () -> Unit = {},
    onLoadLatestIncoming: () -> Unit = {},
    onSelectAiCategory: (ReplyStyleCategory) -> Unit = {},
    onPickAiReply: (ReplyStyleCategory, String) -> Unit = { _, _ -> },
    onHistorySearchChanged: (String) -> Unit = {},
    onReopenSavedIncoming: (IncomingMessageWithSuggestions) -> Unit = {},
    onPickSavedSuggestion: (IncomingMessageWithSuggestions, SuggestedReplyLogEntity) -> Unit = { _, _ -> },
    onDeleteSavedIncoming: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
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
                MasterControlHeroCard(
                    masterEnabled = uiState.masterEnabled,
                    isBubbleRunning = uiState.isBubbleRunning,
                    activeAutoReplyCount = uiState.activeAutoReplyCount,
                    activeNudgeCount = uiState.activeNudgeCount,
                    onToggleMasterSwitch = onToggleMasterSwitch,
                )
            }

            item {
                GeminiIncomingAnalyzerCard(
                    uiState = uiState,
                    onSenderInputChanged = onSenderInputChanged,
                    onMessageInputChanged = onMessageInputChanged,
                    onAnalyzeWithGemini = onAnalyzeWithGemini,
                    onLoadLatestIncoming = onLoadLatestIncoming,
                    onSelectAiCategory = onSelectAiCategory,
                    onPickAiReply = onPickAiReply,
                )
            }

            uiState.latestIncoming?.let { incoming ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.MarkChatUnread,
                                        contentDescription = "آخر رسالة واردة",
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "آخر محادثة مرصودة: ${incoming.displayName} (${incoming.platform.shortAr()})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = incoming.messageBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            item {
                PermissionsWizardCard(
                    permissions = uiState.permissions,
                    onActivateNotificationListener = onActivateNotificationListener,
                    onActivateOverlayPermission = onActivateOverlayPermission,
                    onActivateSmsPermission = onActivateSmsPermission,
                    onActivateContactsPermission = onActivateContactsPermission,
                    onActivatePostNotificationsPermission = onActivatePostNotificationsPermission,
                    onActivateExactAlarmPermission = onActivateExactAlarmPermission,
                    onActivateBatteryOptimization = onActivateBatteryOptimization,
                )
            }

            item {
                LabiqSectionHeader(
                    title = "سجل الرسائل الواردة والردود المقترحة",
                    subtitle = "محفوظة محلياً في Room للرجوع إليها واستعراض مقترحاتها لاحقاً",
                    icon = Icons.Filled.Forum,
                )
            }

            item {
                OutlinedTextField(
                    value = uiState.historySearchQuery,
                    onValueChange = onHistorySearchChanged,
                    label = { Text("ابحث في الرسائل الواردة") },
                    placeholder = { Text("ابحث باسم المرسل أو نص الرسالة...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "بحث في سجل الوارد",
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_incoming_history_search"),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            if (uiState.savedIncomingHistory.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.Forum,
                        title = "لا توجد رسائل واردة محفوظة بعد",
                        description = "كل رسالة ترد عبر الإشعارات أو SMS أو تُحلل عبر Gemini ستُحفظ هنا مع ردودها المقترحة للرجوع إليها في أي وقت.",
                    )
                }
            } else {
                items(
                    items = uiState.savedIncomingHistory,
                    key = { "incoming_${it.incomingMessage.id}" },
                ) { item ->
                    SavedIncomingHistoryCard(
                        item = item,
                        onReopen = { onReopenSavedIncoming(item) },
                        onPickSuggestion = { suggestion -> onPickSavedSuggestion(item, suggestion) },
                        onDelete = { onDeleteSavedIncoming(item.incomingMessage.id) },
                    )
                }
            }

            item {
                LabiqSectionHeader(
                    title = "ملخص آخر الردود والرسائل",
                    subtitle = "أحدث الرسائل المرسلة عبر الرد الآلي، البالونة، ونبض الود",
                    icon = Icons.Filled.History,
                )
            }

            if (uiState.recentMessages.isEmpty()) {
                item {
                    LabiqEmptyStateCard(
                        icon = Icons.Filled.ChatBubble,
                        title = "لم تُرسل ردود بعد",
                        description = "فعّل المفتاح الشامل في الأعلى أو أضف قاعدة رد آلي أو نبض ود ليظهر سجل الرسائل هنا.",
                    )
                }
            } else {
                items(
                    items = uiState.recentMessages,
                    key = { it.id },
                ) { entry ->
                    MessageHistoryItemCard(entry = entry)
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedIncomingHistoryCard(
    item: IncomingMessageWithSuggestions,
    onReopen: () -> Unit,
    onPickSuggestion: (SuggestedReplyLogEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val log = item.incomingMessage
    val suggestions = item.orderedSuggestions
    var expanded by remember(log.id) { mutableStateOf(false) }
    val formattedDate = remember(log.receivedAt) { formatArabicDateTime(log.receivedAt) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_incoming_card_${log.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.senderName.ifBlank { log.normalizedPhone.ifBlank { "مرسل غير معروف" } },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${log.appNameAr.ifBlank { log.platform.shortAr() }} • $formattedDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!log.detectedDialect.isNullOrBlank()) {
                        LabiqStatusPill(
                            label = log.detectedDialect,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_incoming_log_${log.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف الرسالة من السجل",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = log.messageBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp),
                )
            }

            if (!log.messageAnalysis.isNullOrBlank()) {
                Text(
                    text = "التحليل: ${log.messageAnalysis}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { expanded = !expanded },
                    enabled = suggestions.isNotEmpty(),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(
                        text = when {
                            suggestions.isEmpty() -> "لا توجد ردود محفوظة بعد"
                            expanded -> "إخفاء الردود (${suggestions.size})"
                            else -> "عرض الردود المحفوظة (${suggestions.size})"
                        },
                    )
                }

                FilledTonalButton(
                    onClick = onReopen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reopen_incoming_log_${log.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = "استعراض في المحلل",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استعراض")
                }
            }

            if (expanded && suggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.forEach { suggestion ->
                        val accent = Color(suggestion.category.colorHex)
                        val tint = Color(suggestion.category.containerColorHex)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("لَبِق", suggestion.replyText))
                                    onPickSuggestion(suggestion)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = tint.copy(alpha = 0.65f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = accent.copy(alpha = if (suggestion.isSelected) 0.9f else 0.35f),
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = suggestion.category.displayNameAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (suggestion.isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "رد مختار سابقاً",
                                                tint = LabiqSuccess,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "تم اختياره",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LabiqSuccess,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "نسخ الرد المحفوظ",
                                                tint = accent,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = suggestion.replyText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeminiIncomingAnalyzerCard(
    uiState: HomeUiState,
    onSenderInputChanged: (String) -> Unit,
    onMessageInputChanged: (String) -> Unit,
    onAnalyzeWithGemini: () -> Unit,
    onLoadLatestIncoming: () -> Unit,
    onSelectAiCategory: (ReplyStyleCategory) -> Unit,
    onPickAiReply: (ReplyStyleCategory, String) -> Unit,
) {
    val context = LocalContext.current
    var lastCopiedReply by remember { mutableStateOf<String?>(null) }
    val isLoading = uiState.aiAnalysisState is HomeAiAnalysisState.Loading

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_gemini_analyzer_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Psychology,
                                contentDescription = "تحليل الرسائل بـ Gemini",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "محلل لَبِق الذكي (Gemini)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "تحليل اللهجة والسياق واقتراح ردود عربية عالية اللباقة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (uiState.latestIncoming != null) {
                    TextButton(
                        onClick = onLoadLatestIncoming,
                        enabled = !isLoading,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_ai_load_latest_btn"),
                    ) {
                        Text("استيراد الواردة")
                    }
                }
            }

            OutlinedTextField(
                value = uiState.incomingSenderInput,
                onValueChange = onSenderInputChanged,
                label = { Text("اسم المرسل (اختياري)") },
                placeholder = { Text("مثال: أبو محمد، أو زميل العمل") },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_sender_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = uiState.incomingMessageInput,
                onValueChange = onMessageInputChanged,
                label = { Text("نص الرسالة الواردة") },
                placeholder = { Text("ألصق الرسالة هنا لتحليلها واقتراح ٦ أساليب رد لبقة...") },
                minLines = 2,
                maxLines = 4,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_message_input"),
                shape = RoundedCornerShape(14.dp),
            )

            Button(
                onClick = onAnalyzeWithGemini,
                enabled = !isLoading && uiState.incomingMessageInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("home_ai_analyze_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "تحليل واقتراح ردود",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isLoading) "جاري التحليل عبر Gemini..." else "تحليل واقتراح ردود ذكية",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            when (val state = uiState.aiAnalysisState) {
                HomeAiAnalysisState.Idle -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "عند استقبال رسالة جديدة عبر الإشعارات أو SMS، أو عند لصق رسالة هنا، يقوم Gemini بتحليلها واقتراح ردود مصنفة بلباقة عربية عالية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                HomeAiAnalysisState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_loading"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                        Text(
                            text = "يتم الآن قراءة السياق واللهجة وصياغة الردود اللبقة...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                is HomeAiAnalysisState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_error_box"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "خطأ في التحليل",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedButton(
                                onClick = onAnalyzeWithGemini,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("إعادة المحاولة")
                            }
                        }
                    }
                }

                is HomeAiAnalysisState.Success -> {
                    val activeCategory = uiState.selectedReplyCategory
                        ?.takeIf { cat -> state.orderedGroups.any { it.category == cat } }
                        ?: state.orderedGroups.first().category
                    val activeGroup = state.orderedGroups.firstOrNull { it.category == activeCategory }
                        ?: state.orderedGroups.first()

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_analysis_summary"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "التحليل الدلالي للمرسِل: ${state.senderName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                LabiqStatusPill(
                                    label = "اللهجة: ${state.detectedDialect}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (state.messageAnalysis.isNotBlank()) {
                                Text(
                                    text = state.messageAnalysis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.orderedGroups.forEach { group ->
                            val category = group.category
                            val isSelected = category == activeCategory
                            val accent = Color(category.colorHex)
                            val tint = Color(category.containerColorHex)

                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectAiCategory(category) }
                                    .testTag("home_ai_category_${category.name}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) accent else tint,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = accent.copy(alpha = if (isSelected) 1f else 0.45f),
                                ),
                            ) {
                                Text(
                                    text = category.displayNameAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    val activeAccent = Color(activeCategory.colorHex)
                    val activeTint = Color(activeCategory.containerColorHex)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeGroup.replies.forEach { reply ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("لَبِق", reply))
                                        lastCopiedReply = reply
                                        onPickAiReply(activeCategory, reply)
                                    }
                                    .testTag("home_ai_reply_card"),
                                shape = RoundedCornerShape(16.dp),
                                color = activeTint.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = reply,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "نسخ الرد المقترح",
                                            tint = activeAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        if (lastCopiedReply == reply) {
                                            Text(
                                                text = "نُسخ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = activeAccent,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterControlHeroCard(
    masterEnabled: Boolean,
    isBubbleRunning: Boolean,
    activeAutoReplyCount: Int,
    activeNudgeCount: Int,
    onToggleMasterSwitch: (Boolean) -> Unit,
) {
    val gradient = Brush.linearGradient(
        colors = listOf(LabiqEmeraldDeep, LabiqSage),
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "لَبِق — مساعد الرد الذكي",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (masterEnabled) {
                                "البالونة الذكية والرد الآلي يعملان معاً في الخلفية"
                            } else {
                                "التشغيل الشامل متوقف مؤقتاً — فعّله للبدء"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = onToggleMasterSwitch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("master_switch_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = LabiqEmeraldDeep,
                            checkedTrackColor = LabiqGoldSoft,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroMetricChip(
                        icon = Icons.Filled.PowerSettingsNew,
                        text = if (isBubbleRunning) "البالونة: نشطة" else "البالونة: متوقفة",
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricChip(
                        icon = Icons.Filled.AutoAwesome,
                        text = "رد آلي: $activeAutoReplyCount",
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricChip(
                        icon = Icons.Filled.Favorite,
                        text = "نبض الود: $activeNudgeCount",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = LabiqGoldSoft,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PermissionsWizardCard(
    permissions: LabiqPermissionsState,
    onActivateNotificationListener: () -> Unit,
    onActivateOverlayPermission: () -> Unit,
    onActivateSmsPermission: () -> Unit,
    onActivateContactsPermission: () -> Unit,
    onActivatePostNotificationsPermission: () -> Unit,
    onActivateExactAlarmPermission: () -> Unit,
    onActivateBatteryOptimization: () -> Unit,
) {
    val progress = permissions.grantedCount.toFloat() / permissions.totalCount.toFloat()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permissions_wizard_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "معالج الأذونات",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "معالج الأذونات الأساسي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LabiqStatusPill(
                    label = "${permissions.grantedCount} من ${permissions.totalCount}",
                    containerColor = if (permissions.grantedCount == permissions.totalCount) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (permissions.grantedCount == permissions.totalCount) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Spacer(modifier = Modifier.height(12.dp))

            PermissionRowItem(
                icon = Icons.Filled.NotificationsActive,
                title = "قراءة إشعارات الدردشة",
                subtitle = "التقاط رسائل واتساب والتطبيقات دون حفظها سحابياً",
                granted = permissions.notificationListener,
                actionLabel = "تفعيل",
                testTag = "perm_notification_listener_btn",
                onActivate = onActivateNotificationListener,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.Layers,
                title = "الظهور فوق التطبيقات",
                subtitle = "عرض الزر والبالونة العائمة بجانب الكيبورد",
                granted = permissions.overlayWindow,
                actionLabel = "تفعيل",
                testTag = "perm_overlay_btn",
                onActivate = onActivateOverlayPermission,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.Sms,
                title = "رسائل SMS (استقبال وإرسال)",
                subtitle = "قراءة وإرسال الرد الآلي ورسائل نبض الود",
                granted = permissions.smsBothGranted,
                actionLabel = "تفعيل",
                testTag = "perm_sms_btn",
                onActivate = onActivateSmsPermission,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.Contacts,
                title = "جهات الاتصال",
                subtitle = "مطابقة الأسماء والأرقام بدقة في القواعد",
                granted = permissions.readContacts,
                actionLabel = "تفعيل",
                testTag = "perm_contacts_btn",
                onActivate = onActivateContactsPermission,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.NotificationsActive,
                title = "إشعارات التنبيه والمعاينة",
                subtitle = "إشعارات الطوارئ ومعاينة الردود قبل الإرسال",
                granted = permissions.postNotifications,
                actionLabel = "تفعيل",
                testTag = "perm_post_notifications_btn",
                onActivate = onActivatePostNotificationsPermission,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.Alarm,
                title = "المنبهات الدقيقة",
                subtitle = "إرسال مواعيد نبض الود في وقتها المحدد",
                granted = permissions.exactAlarm,
                actionLabel = "تفعيل",
                testTag = "perm_exact_alarm_btn",
                onActivate = onActivateExactAlarmPermission,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            PermissionRowItem(
                icon = Icons.Filled.BatteryChargingFull,
                title = "استثناء تحسين البطارية",
                subtitle = "ضمان استمرار عمل البالونة ونبض الود في الخلفية",
                granted = permissions.batteryOptimizationIgnored,
                actionLabel = "استثناء",
                testTag = "perm_battery_opt_btn",
                onActivate = onActivateBatteryOptimization,
            )
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onActivate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = if (granted) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (granted) LabiqSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            LabiqStatusPill(
                label = "مفعّل",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                icon = Icons.Filled.CheckCircle,
            )
        } else {
            FilledTonalButton(
                onClick = onActivate,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Text(actionLabel)
            }
        }
    }
}
