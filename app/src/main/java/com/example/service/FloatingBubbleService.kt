package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.LabiqApplication
import com.example.R
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.ReplyStyleCategory
import com.example.ai.AiEngineResponse
import com.example.messaging.CategorizedReplyGroup
import com.example.messaging.IncomingChatMessage
import com.example.ui.theme.LabiqTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * خدمة الزر والبالونة العائمة فوق التطبيقات (WindowManager):
 * - تعرض زراً عائماً دائرياً بجانب الكيبورد قابل للسحب والطي.
 * - عند الضغط عليه تنبثق بالونة الردود المصنفة بالألوان الستة، مرتبة تلقائياً
 *   حسب سجل ContactPreferenceEntity للشخص.
 * - عند اختيار رد، يُنسخ للحافظة وتُحاول الخدمة إدراجه/إرساله وتحديث عدّاد التفضيل.
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayLifecycleOwner: OverlayLifecycleOwner
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val uiStateFlow = MutableStateFlow(FloatingBubbleUiState())

    private var savedCircleX: Int = 24
    private var savedCircleY: Int = 620
    private var lastAnalyzedMessageId: String? = null
    private var cachedSmartReplyForMessage: Pair<String, AiEngineResponse.SmartReplySuccess>? = null
    private var autoAnalysisJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val displayMetrics = resources.displayMetrics
        savedCircleX = (displayMetrics.widthPixels - (76 * displayMetrics.density).toInt()).coerceAtLeast(16)
        savedCircleY = (displayMetrics.heightPixels * 0.45f).toInt()

        overlayLifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
        attachOverlayView()
        observeIncomingMessageAndPreferences()
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildForegroundNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_EXPAND -> setMode(BubbleMode.EXPANDED_BALLOON)
            ACTION_COLLAPSE -> setMode(BubbleMode.COLLAPSED_CIRCLE)
        }

        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        serviceScope.cancel()
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        if (::overlayLifecycleOwner.isInitialized) {
            overlayLifecycleOwner.onDestroy()
        }
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayView() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            // استخدام LEFT صراحةً لمنع عكس إحداثيات السحب في واجهات RTL
            gravity = Gravity.TOP or Gravity.LEFT
            x = savedCircleX
            y = savedCircleY
        }
        layoutParams = params

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(overlayLifecycleOwner)
            setViewTreeViewModelStoreOwner(overlayLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(overlayLifecycleOwner)

            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE &&
                    uiStateFlow.value.mode == BubbleMode.EXPANDED_BALLOON
                ) {
                    setMode(BubbleMode.COLLAPSED_CIRCLE)
                }
                false
            }

            setContent {
                LabiqTheme {
                    val state by uiStateFlow.collectAsState()
                    FloatingBubbleOverlayRoot(
                        uiState = state,
                        onExpand = { setMode(BubbleMode.EXPANDED_BALLOON) },
                        onCollapse = { setMode(BubbleMode.COLLAPSED_CIRCLE) },
                        onFoldToggle = {
                            val next = when (state.mode) {
                                BubbleMode.FOLDED_TAB -> BubbleMode.COLLAPSED_CIRCLE
                                BubbleMode.COLLAPSED_CIRCLE -> BubbleMode.FOLDED_TAB
                                BubbleMode.EXPANDED_BALLOON -> BubbleMode.FOLDED_TAB
                            }
                            setMode(next)
                        },
                        onDragDelta = ::handleDragDelta,
                        onSelectCategory = { category ->
                            uiStateFlow.update { it.copy(selectedCategory = category, aiErrorMessage = null) }
                        },
                        onGenerateAiForCategory = ::generateAiRepliesForCategory,
                        onPickReply = ::handleReplySelection,
                        onOpenInChatApp = ::openInChatApp,
                    )
                }
            }
        }

        overlayView = composeView
        windowManager.addView(composeView, params)
    }

    private fun generateAiRepliesForCategory(category: ReplyStyleCategory) {
        val incoming = uiStateFlow.value.incomingMessage ?: return
        val app = applicationContext as LabiqApplication

        serviceScope.launch {
            uiStateFlow.update { it.copy(isGeneratingAi = true, aiErrorMessage = null) }
            val recent = if (incoming.normalizedPhone.isNotBlank()) {
                app.repository.getLastThreeMessagesSync(incoming.normalizedPhone).map { it.messageBody }
            } else {
                emptyList()
            }

            when (val result = app.aiEngine.generateContextualReplies(
                incomingMessage = incoming.messageBody,
                senderName = incoming.displayName,
                styleCategory = category,
                recentSentMessages = recent,
            )) {
                is com.example.ai.LabiqAiResult.Success -> {
                    uiStateFlow.update { current ->
                        val updatedGroups = current.orderedGroups.map { group ->
                            if (group.category == category) group.copy(replies = result.replies) else group
                        }
                        current.copy(
                            orderedGroups = updatedGroups,
                            selectedCategory = category,
                            isGeneratingAi = false,
                            feedbackBanner = result.contextSummary.takeIf { it.isNotBlank() }
                                ?.let { "تم توليد ردود Gemini ($it)" }
                                ?: "تم توليد ردود سياقية جديدة عبر Gemini",
                        )
                    }
                }
                is com.example.ai.LabiqAiResult.Error -> {
                    uiStateFlow.update {
                        it.copy(
                            isGeneratingAi = false,
                            aiErrorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun observeIncomingMessageAndPreferences() {
        val app = applicationContext as LabiqApplication

        serviceScope.launch {
            app.incomingMessageStore.latestMessage.collectLatest { incoming ->
                val contactKey = incoming?.normalizedPhone?.takeIf { it.isNotBlank() } ?: GENERAL_CONTACT_KEY
                app.repository.observeContactPreference(contactKey).collectLatest { pref ->
                    val recentSent = if (incoming != null && incoming.normalizedPhone.isNotBlank()) {
                        app.repository.getLastThreeMessagesSync(incoming.normalizedPhone).map { it.messageBody }
                    } else {
                        emptyList()
                    }
                    val fallbackGroups = app.smartReplyGenerator.generateCategorizedReplies(
                        incomingMessage = incoming,
                        preference = pref,
                        recentSentMessages = recentSent,
                    )

                    val cachedForCurrent = incoming?.let { msg ->
                        cachedSmartReplyForMessage?.takeIf { it.first == msg.id }?.second
                    }
                    val mergedGroups = if (cachedForCurrent != null) {
                        mergeGeminiRepliesIntoGroups(fallbackGroups, cachedForCurrent.repliesByCategory)
                    } else {
                        fallbackGroups
                    }

                    uiStateFlow.update { current ->
                        val activeCat = current.selectedCategory
                            ?.takeIf { cat -> mergedGroups.any { it.category == cat } }
                            ?: mergedGroups.firstOrNull()?.category
                        current.copy(
                            incomingMessage = incoming,
                            orderedGroups = mergedGroups,
                            selectedCategory = activeCat,
                            detectedDialect = cachedForCurrent?.detectedDialect
                                ?: if (incoming == null) null else current.detectedDialect,
                            messageAnalysis = cachedForCurrent?.messageAnalysis?.takeIf { it.isNotBlank() }
                                ?: if (incoming == null) null else current.messageAnalysis,
                        )
                    }

                    if (incoming != null && incoming.id != lastAnalyzedMessageId) {
                        lastAnalyzedMessageId = incoming.id
                        cachedSmartReplyForMessage = null
                        triggerGeminiIncomingAnalysis(
                            incoming = incoming,
                            recentSent = recentSent,
                            orderedCategoryNames = fallbackGroups.map { it.category.displayNameAr },
                        )
                    }
                }
            }
        }
    }

    private fun triggerGeminiIncomingAnalysis(
        incoming: IncomingChatMessage,
        recentSent: List<String>,
        orderedCategoryNames: List<String>,
    ) {
        val app = applicationContext as LabiqApplication
        autoAnalysisJob?.cancel()
        autoAnalysisJob = serviceScope.launch {
            uiStateFlow.update {
                it.copy(
                    isGeneratingAi = true,
                    aiErrorMessage = null,
                    detectedDialect = null,
                    messageAnalysis = null,
                )
            }

            val settings = app.settingsRepository.currentSettings()
            when (
                val response = app.advancedAiEngine.generateSmartReplies(
                    incomingMessage = incoming.messageBody,
                    senderName = incoming.displayName,
                    recentSentMessages = recentSent,
                    preferredDialect = settings.defaultDialect,
                    orderedCategoryNames = orderedCategoryNames,
                )
            ) {
                is AiEngineResponse.SmartReplySuccess -> {
                    cachedSmartReplyForMessage = incoming.id to response
                    val updatedGroups = mergeGeminiRepliesIntoGroups(
                        baseGroups = uiStateFlow.value.orderedGroups,
                        repliesByCategory = response.repliesByCategory,
                    )
                    uiStateFlow.update { current ->
                        if (current.incomingMessage?.id != incoming.id) return@update current
                        current.copy(
                            orderedGroups = mergeGeminiRepliesIntoGroups(
                                baseGroups = current.orderedGroups,
                                repliesByCategory = response.repliesByCategory,
                            ),
                            detectedDialect = response.detectedDialect,
                            messageAnalysis = response.messageAnalysis.takeIf { it.isNotBlank() },
                            isGeneratingAi = false,
                            aiErrorMessage = null,
                        )
                    }
                    app.repository.saveIncomingAnalysisAndSuggestions(
                        externalMessageId = incoming.id,
                        senderName = incoming.displayName,
                        normalizedPhone = incoming.normalizedPhone,
                        appNameAr = incoming.appNameAr,
                        platform = incoming.platform,
                        messageBody = incoming.messageBody,
                        receivedAt = incoming.receivedAt,
                        detectedDialect = response.detectedDialect,
                        messageAnalysis = response.messageAnalysis,
                        isAiAnalyzed = true,
                        groupedReplies = updatedGroups,
                    )
                }
                is AiEngineResponse.Error -> {
                    uiStateFlow.update { current ->
                        if (current.incomingMessage?.id != incoming.id) return@update current
                        current.copy(
                            isGeneratingAi = false,
                            aiErrorMessage = response.message,
                        )
                    }
                }
                else -> {
                    uiStateFlow.update { it.copy(isGeneratingAi = false) }
                }
            }
        }
    }

    private fun mergeGeminiRepliesIntoGroups(
        baseGroups: List<CategorizedReplyGroup>,
        repliesByCategory: Map<String, List<String>>,
    ): List<CategorizedReplyGroup> {
        return baseGroups.map { group ->
            val aiReplies = repliesByCategory[group.category.displayNameAr]
            if (!aiReplies.isNullOrEmpty()) {
                group.copy(replies = aiReplies)
            } else {
                group
            }
        }
    }

    private fun setMode(newMode: BubbleMode) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = resources.displayMetrics

        when (newMode) {
            BubbleMode.COLLAPSED_CIRCLE -> {
                params.width = WindowManager.LayoutParams.WRAP_CONTENT
                params.height = WindowManager.LayoutParams.WRAP_CONTENT
                params.x = savedCircleX.coerceIn(0, (metrics.widthPixels - 140).coerceAtLeast(0))
                params.y = savedCircleY
            }
            BubbleMode.FOLDED_TAB -> {
                params.width = WindowManager.LayoutParams.WRAP_CONTENT
                params.height = WindowManager.LayoutParams.WRAP_CONTENT
                params.x = 0
                params.y = savedCircleY
            }
            BubbleMode.EXPANDED_BALLOON -> {
                params.width = WindowManager.LayoutParams.WRAP_CONTENT
                params.height = WindowManager.LayoutParams.WRAP_CONTENT
                params.x = (metrics.widthPixels / 2 - (170 * metrics.density).toInt()).coerceAtLeast(12)
                params.y = (metrics.heightPixels * 0.16f).toInt()
            }
        }

        uiStateFlow.update { it.copy(mode = newMode) }
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun handleDragDelta(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = resources.displayMetrics

        val maxX = (metrics.widthPixels - view.width).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)

        params.x = (params.x + dx.toInt()).coerceIn(0, maxX)
        params.y = (params.y + dy.toInt()).coerceIn(0, maxY)

        if (uiStateFlow.value.mode == BubbleMode.COLLAPSED_CIRCLE) {
            savedCircleX = params.x
            savedCircleY = params.y
        } else if (uiStateFlow.value.mode == BubbleMode.FOLDED_TAB) {
            savedCircleY = params.y
        }

        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun handleReplySelection(
        category: ReplyStyleCategory,
        replyText: String,
        tryDirectDispatch: Boolean,
    ) {
        // 1. نسخ الرد تلقائياً إلى الحافظة
        copyToClipboard(replyText)

        val app = applicationContext as LabiqApplication
        val incoming = uiStateFlow.value.incomingMessage
        val contactKey = incoming?.normalizedPhone?.takeIf { it.isNotBlank() } ?: GENERAL_CONTACT_KEY
        val displayName = incoming?.displayName?.takeIf { it.isNotBlank() } ?: "جهات الاتصال العامة"

        // 2. محاولة الإدراج/الإرسال المباشر عبر RemoteInput إن طُلب وتوفر
        val sentDirectly = if (tryDirectDispatch && incoming != null) {
            app.autoReplyEngine.sendViaRemoteInput(incoming, replyText)
        } else {
            false
        }

        // 3. تحديث عدّاد التفضيل لهذا الشخص ليرتفع التصنيف إلى السطور الأولى، وتسجيل الرسالة لتفادي التكرار
        serviceScope.launch {
            if (app.repository.getContactPreference(contactKey) == null) {
                app.repository.upsertContactPreference(
                    ContactPreferenceEntity(
                        normalizedPhone = contactKey,
                        displayName = displayName,
                        preferredTone = category.mappedTone,
                    )
                )
            }
            app.repository.recordCategorySelection(
                normalizedPhone = contactKey,
                displayName = displayName,
                category = category.displayNameAr,
                preferredTone = category.mappedTone,
            )

            app.repository.logSentMessage(
                MessageHistoryEntity(
                    normalizedPhone = contactKey,
                    contactName = displayName,
                    messageBody = replyText,
                    platform = incoming?.platform ?: MessagingPlatform.BOTH,
                    sourceType = MessageSourceType.MANUAL_SUGGESTION,
                    tone = category.mappedTone,
                    category = category.displayNameAr,
                )
            )
            app.repository.markSuggestedReplySelected(
                externalMessageId = incoming?.id,
                replyText = replyText,
            )

            val feedback = if (sentDirectly) {
                "تم الإرسال المباشر والنسخ للحافظة وتحديث تفضيلات $displayName"
            } else {
                "تم النسخ للحافظة (جاهز للصق) وتحديث تفضيلات $displayName"
            }
            uiStateFlow.update { it.copy(feedbackBanner = feedback, selectedCategory = category) }
            delay(2_800)
            uiStateFlow.update { current ->
                if (current.feedbackBanner == feedback) current.copy(feedbackBanner = null) else current
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("لَبِق", text))
        Toast.makeText(this, "تم نسخ الرد للحافظة", Toast.LENGTH_SHORT).show()
    }

    private fun openInChatApp(replyText: String) {
        val incoming: IncomingChatMessage = uiStateFlow.value.incomingMessage ?: return
        val digitsOnly = incoming.normalizedPhone.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return

        val intent = if (incoming.platform == MessagingPlatform.SMS) {
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${incoming.normalizedPhone}")).apply {
                putExtra("sms_body", replyText)
            }
        } else {
            val encodedText = Uri.encode(replyText)
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digitsOnly?text=$encodedText"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            startActivity(intent)
            setMode(BubbleMode.COLLAPSED_CIRCLE)
        }
    }

    private fun buildForegroundNotification(): Notification {
        return NotificationCompat.Builder(this, LabiqApplication.CHANNEL_SERVICE_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.foreground_bubble_title))
            .setContentText(getString(R.string.foreground_bubble_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val GENERAL_CONTACT_KEY = "_general_"

        const val ACTION_START = "com.example.action.START_BUBBLE"
        const val ACTION_STOP = "com.example.action.STOP_BUBBLE"
        const val ACTION_EXPAND = "com.example.action.EXPAND_BUBBLE"
        const val ACTION_COLLAPSE = "com.example.action.COLLAPSE_BUBBLE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }
}
