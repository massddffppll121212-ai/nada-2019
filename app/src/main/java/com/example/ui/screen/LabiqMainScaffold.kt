package com.example.ui.screen

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.LabiqDestination
import com.example.ui.state.LabiqPermissionsHelper
import com.example.ui.viewmodel.AutoReplyViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.NudgeViewModel
import com.example.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabiqMainScaffold(
    homeViewModel: HomeViewModel = viewModel(),
    autoReplyViewModel: AutoReplyViewModel = viewModel(),
    nudgeViewModel: NudgeViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDestination by rememberSaveable { mutableStateOf(LabiqDestination.HOME) }

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val autoReplyState by autoReplyViewModel.uiState.collectAsStateWithLifecycle()
    val nudgeState by nudgeViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    // دعم زر الرجوع من الشاشات الفرعية للعودة إلى الشاشة الرئيسية
    BackHandler(enabled = currentDestination != LabiqDestination.HOME) {
        currentDestination = LabiqDestination.HOME
    }

    // تحديث حالة الأذونات عند العودة من إعدادات النظام
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeViewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val smsPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        homeViewModel.refreshPermissions()
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        homeViewModel.refreshPermissions()
        if (granted) {
            autoReplyViewModel.loadDeviceContacts()
            nudgeViewModel.loadDeviceContacts()
        }
    }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        homeViewModel.refreshPermissions()
    }

    LaunchedEffect(homeState.bannerMessage) {
        homeState.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            homeViewModel.clearBanner()
        }
    }
    LaunchedEffect(autoReplyState.feedbackMessage) {
        autoReplyState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            autoReplyViewModel.clearFeedback()
        }
    }
    LaunchedEffect(nudgeState.feedbackMessage) {
        nudgeState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            nudgeViewModel.clearFeedback()
        }
    }
    LaunchedEffect(settingsState.feedbackMessage) {
        settingsState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            settingsViewModel.clearFeedback()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.labbaq_app_icon_1795730407929),
                                contentDescription = "Labbaq Logo",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = if (currentDestination == LabiqDestination.HOME) {
                                    "لَبِق"
                                } else {
                                    currentDestination.titleAr
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        LabiqDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.titleAr,
                                    )
                                },
                                label = { Text(destination.titleAr) },
                                modifier = Modifier.testTag(destination.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        LabiqDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.titleAr,
                                    )
                                },
                                label = { Text(destination.titleAr) },
                                modifier = Modifier.testTag(destination.testTag),
                            )
                        }
                    }
                }

                when (currentDestination) {
                    LabiqDestination.HOME -> HomeScreen(
                        uiState = homeState,
                        onToggleMasterSwitch = { enable ->
                            homeViewModel.toggleMasterSwitch(enable)
                        },
                        onActivateNotificationListener = {
                            LabiqPermissionsHelper.openNotificationListenerSettings(context)
                        },
                        onActivateOverlayPermission = {
                            LabiqPermissionsHelper.openOverlaySettings(context)
                        },
                        onActivateSmsPermission = {
                            smsPermissionsLauncher.launch(
                                arrayOf(
                                    Manifest.permission.SEND_SMS,
                                    Manifest.permission.RECEIVE_SMS,
                                )
                            )
                        },
                        onActivateContactsPermission = {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onActivatePostNotificationsPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onActivateExactAlarmPermission = {
                            LabiqPermissionsHelper.openExactAlarmSettings(context)
                        },
                        onActivateBatteryOptimization = {
                            LabiqPermissionsHelper.openBatteryOptimizationSettings(context)
                        },
                        onSenderInputChanged = homeViewModel::updateIncomingSenderInput,
                        onMessageInputChanged = homeViewModel::updateIncomingMessageInput,
                        onAnalyzeWithGemini = homeViewModel::analyzeCurrentInputWithGemini,
                        onLoadLatestIncoming = homeViewModel::loadLatestIncomingAndAnalyze,
                        onSelectAiCategory = homeViewModel::selectAiReplyCategory,
                        onPickAiReply = homeViewModel::recordHomeReplyPicked,
                        onHistorySearchChanged = homeViewModel::updateHistorySearchQuery,
                        onReopenSavedIncoming = homeViewModel::reopenSavedIncomingLog,
                        onPickSavedSuggestion = homeViewModel::pickSavedSuggestedReply,
                        onDeleteSavedIncoming = homeViewModel::deleteSavedIncomingLog,
                        modifier = Modifier.weight(1f),
                    )

                    LabiqDestination.AUTO_REPLY -> AutoReplyScreen(
                        uiState = autoReplyState,
                        onOpenContactPicker = { autoReplyViewModel.loadDeviceContacts() },
                        onRequestContactsPermission = {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onAddRule = autoReplyViewModel::addRule,
                        onToggleRule = autoReplyViewModel::toggleRuleEnabled,
                        onDeleteRule = autoReplyViewModel::deleteRule,
                        modifier = Modifier.weight(1f),
                    )

                    LabiqDestination.NUDGE -> NudgeScreen(
                        uiState = nudgeState,
                        onSelectCategoryFilter = nudgeViewModel::setCategoryFilter,
                        onOpenContactPicker = { nudgeViewModel.loadDeviceContacts() },
                        onRequestContactsPermission = {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onAddNudgeRule = nudgeViewModel::addNudgeRule,
                        onTogglePaused = nudgeViewModel::togglePaused,
                        onDeleteRule = nudgeViewModel::deleteRule,
                        modifier = Modifier.weight(1f),
                    )

                    LabiqDestination.SETTINGS -> SettingsScreen(
                        uiState = settingsState,
                        onSelectDialect = settingsViewModel::setDefaultDialect,
                        onSelectBubbleMode = settingsViewModel::setBubbleVisibilityMode,
                        onToggleTripleTapWake = settingsViewModel::setTripleTapWakeEnabled,
                        onToggleQuietHours = settingsViewModel::setQuietHoursEnabled,
                        onUpdateQuietHoursRange = settingsViewModel::updateQuietHoursRange,
                        onToggleEmergencyShield = settingsViewModel::setEmergencyShieldEnabled,
                        onUpdateContactTone = settingsViewModel::updateContactPreferredTone,
                        onResetContactPreference = settingsViewModel::resetContactPreference,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
