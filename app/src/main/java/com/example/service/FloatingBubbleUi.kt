package com.example.service

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BubbleVisibilityMode
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyStyleCategory
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage
import com.example.messaging.ReplyRefinementStyle
import com.example.messaging.SupportedChatApps

enum class BubbleMode {
    STEALTH_HIDDEN,
    COLLAPSED_CIRCLE,
    FOLDED_TAB,
    EXPANDED_BALLOON,
}

data class FloatingBubbleUiState(
    val mode: BubbleMode = BubbleMode.COLLAPSED_CIRCLE,
    val visibilityMode: BubbleVisibilityMode = BubbleVisibilityMode.AUTO_HIDE_TRIPLE_TAP,
    val tripleTapWakeEnabled: Boolean = true,
    val isGhostTransparent: Boolean = false,
    val incomingMessage: IncomingChatMessage? = null,
    val orderedGroups: List<CategorizedReplyGroup> = emptyList(),
    val selectedCategory: ReplyStyleCategory? = null,
    val activeRefinement: ReplyRefinementStyle? = null,
    val targetWhatsAppPackage: String = SupportedChatApps.PACKAGE_WHATSAPP_OFFICIAL,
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
    onStealthHide: () -> Unit,
    onFoldToggle: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onSelectCategory: (ReplyStyleCategory) -> Unit,
    onRefineStyle: (ReplyStyleCategory, ReplyRefinementStyle) -> Unit,
    onGenerateAiForCategory: (ReplyStyleCategory) -> Unit,
    onPickReply: (category: ReplyStyleCategory, replyText: String, tryDirectDispatch: Boolean) -> Unit,
    onToggleWhatsAppAccount: () -> Unit,
    onOpenInChatApp: (replyText: String) -> Unit,
    onInlineEditFocusChange: (Boolean) -> Unit,
) {
    when (uiState.mode) {
        BubbleMode.STEALTH_HIDDEN -> {
            // نقطة ارتكاز خفية بقياس 1dp لالتقاط إيماءة الـ 3 ضغطات دون إعاقة الشاشة إطلاقاً
            Box(
                modifier = Modifier
                    .size(1.dp)
                    .testTag("floating_bubble_stealth_anchor"),
            )
        }
        BubbleMode.COLLAPSED_CIRCLE -> {
            CollapsedFloatingButton(
                hasIncomingMessage = uiState.incomingMessage != null,
                isGhostTransparent = uiState.isGhostTransparent,
                onClick = onExpand,
                onHide = onStealthHide,
                onDragDelta = onDragDelta,
            )
        }
        BubbleMode.FOLDED_TAB -> {
            FoldedEdgeTab(
                hasIncomingMessage = uiState.incomingMessage != null,
                isGhostTransparent = uiState.isGhostTransparent,
                onUnfold = onFoldToggle,
                onDragDelta = onDragDelta,
            )
        }
        BubbleMode.EXPANDED_BALLOON -> {
            ExpandedReplyBalloon(
                uiState = uiState,
                onCollapse = onCollapse,
                onStealthHide = onStealthHide,
                onFold = onFoldToggle,
                onSelectCategory = onSelectCategory,
                onRefineStyle = onRefineStyle,
                onGenerateAiForCategory = onGenerateAiForCategory,
                onPickReply = onPickReply,
                onToggleWhatsAppAccount = onToggleWhatsAppAccount,
                onOpenInChatApp = onOpenInChatApp,
                onInlineEditFocusChange = onInlineEditFocusChange,
            )
        }
    }
}

@Composable
private fun CollapsedFloatingButton(
    hasIncomingMessage: Boolean,
    isGhostTransparent: Boolean,
    onClick: () -> Unit,
    onHide: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isGhostTransparent) 0.16f else 1f,
        animationSpec = tween(durationMillis = 420),
        label = "bubble_ghost_alpha",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .alpha(animatedAlpha)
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
                    .size(54.dp)
                    .shadow(if (isGhostTransparent) 2.dp else 10.dp, CircleShape)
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
                    modifier = Modifier.size(25.dp),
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

        AnimatedVisibility(visible = !isGhostTransparent) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onHide)
                    .testTag("floating_bubble_fold_chip"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = "إخفاء",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun FoldedEdgeTab(
    hasIncomingMessage: Boolean,
    isGhostTransparent: Boolean,
    onUnfold: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isGhostTransparent) 0.16f else 0.92f,
        animationSpec = tween(durationMillis = 380),
        label = "tab_ghost_alpha",
    )

    Surface(
        modifier = Modifier
            .alpha(animatedAlpha)
            .padding(2.dp)
            .size(width = 34.dp, height = 56.dp)
            .shadow(6.dp, RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp))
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
    onStealthHide: () -> Unit,
    onFold: () -> Unit,
    onSelectCategory: (ReplyStyleCategory) -> Unit,
    onRefineStyle: (ReplyStyleCategory, ReplyRefinementStyle) -> Unit,
    onGenerateAiForCategory: (ReplyStyleCategory) -> Unit,
    onPickReply: (ReplyStyleCategory, String, Boolean) -> Unit,
    onToggleWhatsAppAccount: () -> Unit,
    onOpenInChatApp: (String) -> Unit,
    onInlineEditFocusChange: (Boolean) -> Unit,
) {
    val activeCategory = uiState.selectedCategory
        ?: uiState.orderedGroups.firstOrNull()?.category
        ?: ReplyStyleCategory.WISE_COMPOSED
    val activeGroup = uiState.orderedGroups.firstOrNull { it.category == activeCategory }
        ?: uiState.orderedGroups.firstOrNull()

    var lastCopiedReply by remember { mutableStateOf<String?>(null) }
    var editingOriginalReply by remember { mutableStateOf<String?>(null) }
    var editedDraftText by remember { mutableStateOf("") }

    val startInlineEdit: (String) -> Unit = { original ->
        editingOriginalReply = original
        editedDraftText = original
        onInlineEditFocusChange(true)
    }
    val cancelInlineEdit: () -> Unit = {
        editingOriginalReply = null
        editedDraftText = ""
        onInlineEditFocusChange(false)
    }

    val incoming = uiState.incomingMessage
    val isWhatsAppContext = incoming == null ||
        incoming.platform.isWhatsAppFamily ||
        incoming.platform == MessagingPlatform.BOTH
    val whatsAppTargetLabel = SupportedChatApps.whatsAppLabel(uiState.targetWhatsAppPackage)

    Surface(
        modifier = Modifier
            .widthIn(min = 310.dp, max = 374.dp)
            .heightIn(max = 520.dp)
            .padding(8.dp)
            .shadow(16.dp, RoundedCornerShape(24.dp))
            .testTag("floating_reply_balloon"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // رأس البالونة: المرسل + أزرار الإخفاء والطي والتصغير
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
                        text = incoming?.let {
                            "الرد على ${it.displayName} • ${it.appNameAr}"
                        } ?: "مساعد لَبِق الذكي",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = incoming?.let { "«${it.messageBody}»" }
                            ?: "اضغط ٣ مرات في أي مكان لإظهار البالونة بسرعة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = {
                        cancelInlineEdit()
                        onStealthHide()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("balloon_stealth_hide_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = "إخفاء البالونة (٣ ضغطات للإظهار)",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }

                IconButton(
                    onClick = {
                        cancelInlineEdit()
                        onFold()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("balloon_fold_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                        contentDescription = "طي الزر",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }

                IconButton(
                    onClick = {
                        cancelInlineEdit()
                        onCollapse()
                    },
                    modifier = Modifier
                        .size(44.dp)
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

            // محول حساب واتساب (الرسمي ⇄ للأعمال) + زر Gemini الفوري
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isWhatsAppContext) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleWhatsAppAccount)
                            .testTag("balloon_whatsapp_account_toggle"),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "تبديل حساب واتساب",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = whatsAppTargetLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "التصنيفات المرتبة لك:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (incoming != null) {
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
                            Text("يصيغ...", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "توليد عبر Gemini",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تجديد ذكي", style = MaterialTheme.typography.labelMedium)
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

            // بطاقة الفهم الذكي للسياق واللهجة
            AnimatedVisibility(
                visible = !uiState.detectedDialect.isNullOrBlank() || !uiState.messageAnalysis.isNullOrBlank(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("balloon_ai_analysis_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!uiState.detectedDialect.isNullOrBlank()) {
                            Text(
                                text = "نبض المحادثة • اللهجة: ${uiState.detectedDialect}",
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

            // التصنيفات الستة الملوّنة
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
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
                            .heightIn(min = 36.dp)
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

            // شريط الاستراتيجية المحببة: تعديل نبرة الرد بلمسة واحدة (أقصر / أدفأ / تغيير الصياغة)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReplyRefinementStyle.entries.forEach { style ->
                    val isSelected = uiState.activeRefinement == style
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onRefineStyle(activeCategory, style) }
                            .testTag("refine_style_${style.name}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        Text(
                            text = style.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // محرر الرد السريع داخل البالونة إذا اختار المستخدم التعديل قبل الإرسال
            AnimatedVisibility(visible = editingOriginalReply != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = editedDraftText,
                            onValueChange = { editedDraftText = it },
                            label = { Text("عدّل الرد كما تحب") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("balloon_inline_edit_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = cancelInlineEdit) {
                                Text("إلغاء")
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val finalReply = editedDraftText.trim()
                                        if (finalReply.isNotEmpty()) {
                                            lastCopiedReply = finalReply
                                            val canDirect = incoming?.canDirectReplyViaNotification == true
                                            onPickReply(activeCategory, finalReply, canDirect)
                                            if (!canDirect) {
                                                onOpenInChatApp(finalReply)
                                            }
                                        }
                                        cancelInlineEdit()
                                    }
                                    .testTag("balloon_inline_send_button"),
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "اعتماد وإرسال",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "اعتماد ونسخ",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // قائمة الردود البشرية المقترحة مع تمييز الخيار الأنسب في الأعلى
            val accentColor = Color(activeCategory.colorHex)
            val cardTint = Color(activeCategory.containerColorHex)
            val canDirectReply = incoming?.canDirectReplyViaNotification == true

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(activeGroup?.replies.orEmpty()) { index, replyText ->
                    val isTopPick = index == 0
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
                        color = if (isTopPick) cardTint else cardTint.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (isTopPick) 1.5.dp else 1.dp,
                            color = accentColor.copy(alpha = if (isTopPick) 0.72f else 0.35f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isTopPick) {
                                Text(
                                    text = "★ الأنسب الآن لشخصيتك",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                            }

                            Text(
                                text = replyText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isTopPick) FontWeight.Medium else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (lastCopiedReply == replyText) {
                                            "تم النسخ"
                                        } else {
                                            "نسخ"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { startInlineEdit(replyText) }
                                        .testTag("edit_reply_button_$index"),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "تعديل الرد",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "تعديل",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (canDirectReply) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPickReply(activeCategory, replyText, true) }
                                            .testTag("direct_reply_send_button"),
                                        color = accentColor,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                                } else if (incoming?.normalizedPhone?.any { it.isDigit() } == true) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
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
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "فتح في التطبيق",
                                                tint = accentColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "فتح",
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

            if (uiState.tripleTapWakeEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إيماءة سريعة: اضغط ٣ مرات في أي مكان لإظهار البالونة عند إخفائها",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
