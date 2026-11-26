package com.example.service

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReplyStyleCategory
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage

enum class BubbleMode {
    COLLAPSED_CIRCLE,
    FOLDED_TAB,
    EXPANDED_BALLOON,
}

data class FloatingBubbleUiState(
    val mode: BubbleMode = BubbleMode.COLLAPSED_CIRCLE,
    val incomingMessage: IncomingChatMessage? = null,
    val orderedGroups: List<CategorizedReplyGroup> = emptyList(),
    val selectedCategory: ReplyStyleCategory? = null,
    val detectedDialect: String? = null,
    val messageAnalysis: String? = null,
    val feedbackBanner: String? = null,
    val isGeneratingAi: Boolean = false,
    val aiErrorMessage: String? = null,
)

@Composable
fun FloatingBubbleOverlayRoot(
    uiState: FloatingBubbleUiState,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onFoldToggle: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onSelectCategory: (ReplyStyleCategory) -> Unit,
    onGenerateAiForCategory: (ReplyStyleCategory) -> Unit,
    onPickReply: (category: ReplyStyleCategory, replyText: String, tryDirectDispatch: Boolean) -> Unit,
    onOpenInChatApp: (replyText: String) -> Unit,
) {
    when (uiState.mode) {
        BubbleMode.COLLAPSED_CIRCLE -> {
            CollapsedFloatingButton(
                hasIncomingMessage = uiState.incomingMessage != null,
                onClick = onExpand,
                onFold = onFoldToggle,
                onDragDelta = onDragDelta,
            )
        }
        BubbleMode.FOLDED_TAB -> {
            FoldedEdgeTab(
                hasIncomingMessage = uiState.incomingMessage != null,
                onUnfold = onFoldToggle,
                onDragDelta = onDragDelta,
            )
        }
        BubbleMode.EXPANDED_BALLOON -> {
            ExpandedReplyBalloon(
                uiState = uiState,
                onCollapse = onCollapse,
                onFold = onFoldToggle,
                onSelectCategory = onSelectCategory,
                onGenerateAiForCategory = onGenerateAiForCategory,
                onPickReply = onPickReply,
                onOpenInChatApp = onOpenInChatApp,
            )
        }
    }
}

@Composable
private fun CollapsedFloatingButton(
    hasIncomingMessage: Boolean,
    onClick: () -> Unit,
    onFold: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .padding(4.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            },
    ) {
        Box(contentAlignment = Alignment.TopStart) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                            ),
                        ),
                    )
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onClick)
                    .testTag("floating_bubble_circle_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "فتح بالونة ردود لَبِق",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }

            if (hasIncomingMessage) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }

        // مقبض طيّ سريع للزر بجانب لوحة المفاتيح
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onFold)
                .testTag("floating_bubble_fold_chip"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shadowElevation = 4.dp,
        ) {
            Text(
                text = "طي",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun FoldedEdgeTab(
    hasIncomingMessage: Boolean,
    onUnfold: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
) {
    Surface(
        modifier = Modifier
            .padding(2.dp)
            .size(width = 34.dp, height = 56.dp)
            .shadow(8.dp, RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp))
            .clip(RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
            .clickable(onClick = onUnfold)
            .testTag("floating_bubble_unfold_tab"),
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "إظهار زر لَبِق العائم",
                tint = if (hasIncomingMessage) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedReplyBalloon(
    uiState: FloatingBubbleUiState,
    onCollapse: () -> Unit,
    onFold: () -> Unit,
    onSelectCategory: (ReplyStyleCategory) -> Unit,
    onGenerateAiForCategory: (ReplyStyleCategory) -> Unit,
    onPickReply: (ReplyStyleCategory, String, Boolean) -> Unit,
    onOpenInChatApp: (String) -> Unit,
) {
    val activeCategory = uiState.selectedCategory
        ?: uiState.orderedGroups.firstOrNull()?.category
        ?: ReplyStyleCategory.WISE_COMPOSED
    val activeGroup = uiState.orderedGroups.firstOrNull { it.category == activeCategory }
        ?: uiState.orderedGroups.firstOrNull()
    var lastCopiedReply by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 368.dp)
            .heightIn(max = 470.dp)
            .padding(8.dp)
            .shadow(16.dp, RoundedCornerShape(24.dp))
            .testTag("floating_reply_balloon"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // رأس البالونة: المرسل + أزرار الطي والإغلاق
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                            ),
                        ),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.incomingMessage?.let {
                            "الرد على ${it.displayName} • ${it.appNameAr}"
                        } ?: "اقتراحات لَبِق السريعة",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    uiState.incomingMessage?.let { msg ->
                        Text(
                            text = "«${msg.messageBody}»",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onFold,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("balloon_fold_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                        contentDescription = "طي الزر",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }

                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("balloon_collapse_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "تصغير البالونة",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            // رسالة التأكيد الفورية عند النسخ أو الإرسال
            AnimatedVisibility(
                visible = !uiState.feedbackBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.feedbackBanner.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // شريط توليد الردود الذكية بـ Gemini + رسائل الحالة والأخطاء
            if (uiState.incomingMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "التصنيفات (الأكثر اختياراً في الأعلى):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onGenerateAiForCategory(activeCategory) },
                        enabled = !uiState.isGeneratingAi,
                        modifier = Modifier.testTag("balloon_generate_ai_button"),
                    ) {
                        if (uiState.isGeneratingAi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("جاري التوليد...", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "توليد عبر Gemini",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("صياغة بـ Gemini", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !uiState.aiErrorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.aiErrorMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = !uiState.detectedDialect.isNullOrBlank() || !uiState.messageAnalysis.isNullOrBlank(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("balloon_ai_analysis_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!uiState.detectedDialect.isNullOrBlank()) {
                            Text(
                                text = "تحليل Gemini • اللهجة: ${uiState.detectedDialect}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!uiState.messageAnalysis.isNullOrBlank()) {
                            Text(
                                text = uiState.messageAnalysis,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // شبكة التصنيفات الستة الملوّنة مرتبة تلقائياً حسب تفضيل الشخص
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.incomingMessage == null) {
                    Text(
                        text = "التصنيفات (الأكثر اختياراً في الأعلى):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    uiState.orderedGroups.forEach { group ->
                        val cat = group.category
                        val isSelected = cat == activeCategory
                        val accentColor = Color(cat.colorHex)
                        val tintBg = Color(cat.containerColorHex)

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectCategory(cat) }
                                .testTag("category_chip_${cat.name}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accentColor else tintBg,
                            border = BorderStroke(1.dp, accentColor.copy(alpha = if (isSelected) 1f else 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color.White else accentColor),
                                )
                                Text(
                                    text = if (group.usageCount > 0) {
                                        "${cat.displayNameAr} (${group.usageCount})"
                                    } else {
                                        cat.displayNameAr
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else accentColor,
                                )
                            }
                        }
                    }
                }
            }

            // قائمة الردود المقترحة للتصنيف المختار
            val accentColor = Color(activeCategory.colorHex)
            val cardTint = Color(activeCategory.containerColorHex)
            val canDirectReply = uiState.incomingMessage?.canDirectReplyViaNotification == true

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(activeGroup?.replies.orEmpty()) { replyText ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                lastCopiedReply = replyText
                                onPickReply(activeCategory, replyText, false)
                            }
                            .testTag("reply_suggestion_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = cardTint.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = replyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "نسخ الرد",
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (lastCopiedReply == replyText) {
                                            "تم النسخ للحافظة"
                                        } else {
                                            "اضغط للنسخ والإدراج"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                if (canDirectReply) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPickReply(activeCategory, replyText, true) }
                                            .testTag("direct_reply_send_button"),
                                        color = accentColor,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "إرسال مباشر",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "إرسال",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                } else if (uiState.incomingMessage?.normalizedPhone?.any { it.isDigit() } == true) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onPickReply(activeCategory, replyText, false)
                                                onOpenInChatApp(replyText)
                                            }
                                            .testTag("open_chat_prefill_button"),
                                        color = accentColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "إدراج في المحادثة",
                                                tint = accentColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "إدراج",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accentColor,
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
