package com.example.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOutUser
import com.example.background.GuardianSmsSender
import com.example.background.NotificationHelper
import com.example.ui.components.AccountSheet
import com.example.ui.components.ThreatDetailSheet
import com.example.ui.screens.FamilyGuardianScreen
import com.example.ui.screens.ManualScanScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.screens.ThreatLogScreen
import com.example.ui.theme.TrinetraThemeExtras

private data class NavTabItem(
    val destination: TrinetraDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavTabItem(
        destination = TrinetraDestination.SHIELD,
        labelRes = R.string.nav_shield,
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_shield"
    ),
    NavTabItem(
        destination = TrinetraDestination.LOG,
        labelRes = R.string.nav_log,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_log"
    ),
    NavTabItem(
        destination = TrinetraDestination.SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Filled.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_tab_scan"
    )
)

@Composable
fun TrinetraApp(
    viewModel: MainViewModel,
    userDisplayName: String,
    userEmail: String,
    pendingAlertId: Long,
    onAlertConsumed: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val dashboard by viewModel.dashboardState.collectAsStateWithLifecycle()
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val selectedAlert by viewModel.selectedAlert.collectAsStateWithLifecycle()
    val manualScanState by viewModel.manualScanState.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val activeUtteranceText by viewModel.activeUtteranceText.collectAsStateWithLifecycle()
    val voiceStatusMessage by viewModel.voiceStatusMessage.collectAsStateWithLifecycle()
    val isTestingAlert by viewModel.isTestingAlert.collectAsStateWithLifecycle()
    val isScanningImage by viewModel.isScanningImage.collectAsStateWithLifecycle()
    val imageScanError by viewModel.imageScanError.collectAsStateWithLifecycle()
    val guardianConfig by viewModel.guardianConfig.collectAsStateWithLifecycle()
    val sendSmsGranted by viewModel.sendSmsGranted.collectAsStateWithLifecycle()
    val guardianNotice by viewModel.guardianNotice.collectAsStateWithLifecycle()
    val captureStatus by viewModel.captureStatus.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val welcomeEmailNotice by viewModel.welcomeEmailNotice.collectAsStateWithLifecycle()

    var showAccountSheet by remember { mutableStateOf(false) }
    val userInitial = remember(userDisplayName, userEmail) {
        userDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: userEmail.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: "T"
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(welcomeEmailNotice) {
        val message = welcomeEmailNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Long
        )
        viewModel.clearWelcomeEmailNotice()
    }

    LaunchedEffect(guardianNotice) {
        val notice = guardianNotice ?: return@LaunchedEffect
        val actionLabel = if (!notice.fallbackPhone.isNullOrBlank() && !notice.fallbackBody.isNullOrBlank()) {
            "Open SMS"
        } else {
            null
        }
        val result = snackbarHostState.showSnackbar(
            message = notice.message,
            actionLabel = actionLabel,
            duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed &&
            !notice.fallbackPhone.isNullOrBlank() &&
            !notice.fallbackBody.isNullOrBlank()
        ) {
            GuardianSmsSender.openPrefilledSmsApp(
                context = context,
                fullPhoneNumber = notice.fallbackPhone,
                message = notice.fallbackBody
            )
        }
        viewModel.clearGuardianNotice()
    }

    // Refresh permissions whenever returning from Android settings dialogs
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle deep link tap from heads-up scam notification
    LaunchedEffect(pendingAlertId) {
        if (pendingAlertId > 0L) {
            viewModel.openAlertById(pendingAlertId)
            onAlertConsumed()
        }
    }

    // Back button returns from secondary tabs to Shield home
    BackHandler(enabled = destination != TrinetraDestination.SHIELD) {
        viewModel.navigateTo(TrinetraDestination.SHIELD)
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val sendSmsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.scanScreenshotUri(uri)
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.scanCapturedBitmap(bitmap)
        }
    }

    val noCameraMessage = stringResource(R.string.error_no_camera_app)
    val launchScreenshotPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }
    val launchCameraCapture = {
        try {
            cameraPreviewLauncher.launch()
        } catch (_: ActivityNotFoundException) {
            viewModel.setImageScanError(noCameraMessage)
        } catch (_: SecurityException) {
            viewModel.setImageScanError(noCameraMessage)
        }
    }

    val subtleGlow = TrinetraThemeExtras.colors.glowTeal.copy(alpha = 0.08f)
    val bgBase = MaterialTheme.colorScheme.background

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(subtleGlow, bgBase, bgBase)
                )
            )
    ) {
        val isExpanded = maxWidth >= 600.dp

        val screenContent: @Composable (Modifier) -> Unit = { contentModifier ->
            when (destination) {
                TrinetraDestination.SHIELD -> ShieldScreen(
                    state = dashboard,
                    captureStatus = captureStatus,
                    isTestingAlert = isTestingAlert,
                    isScanningImage = isScanningImage,
                    isGuardianActive = guardianConfig.isReadyForAlerts && sendSmsGranted,
                    userInitial = userInitial,
                    imageScanError = imageScanError,
                    onToggleShield = viewModel::toggleShield,
                    onTestAlertSound = viewModel::toggleTestAlertSound,
                    onOpenGuardian = { viewModel.navigateTo(TrinetraDestination.GUARDIAN) },
                    onOpenAccount = { showAccountSheet = true },
                    onUploadScreenshot = launchScreenshotPicker,
                    onCapturePhoto = launchCameraCapture,
                    onDismissImageError = viewModel::clearImageScanError,
                    onRequestSmsPermission = {
                        smsPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.READ_SMS
                            )
                        )
                    },
                    onOpenNotificationAccess = {
                        NotificationHelper.openNotificationListenerSettings(context)
                    },
                    onRequestPostNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenThreat = { viewModel.selectAlert(it) },
                    onViewAllLogs = { viewModel.navigateTo(TrinetraDestination.LOG) },
                    modifier = contentModifier
                )

                TrinetraDestination.LOG -> ThreatLogScreen(
                    state = dashboard,
                    onFilterSelected = viewModel::setFilter,
                    onThreatClick = { viewModel.selectAlert(it) },
                    onClearAll = viewModel::clearAllLogs,
                    onGoToManualScan = { viewModel.navigateTo(TrinetraDestination.SCAN) },
                    modifier = contentModifier
                )

                TrinetraDestination.SCAN -> ManualScanScreen(
                    scanState = manualScanState,
                    isScanningImage = isScanningImage,
                    imageScanError = imageScanError,
                    isSpeaking = isSpeaking,
                    activeUtteranceText = activeUtteranceText,
                    voiceStatusMessage = voiceStatusMessage,
                    onAnalyze = { sender, body -> viewModel.runManualScan(sender, body) },
                    onUploadScreenshot = launchScreenshotPicker,
                    onCapturePhoto = launchCameraCapture,
                    onDismissImageError = viewModel::clearImageScanError,
                    onReset = viewModel::resetManualScan,
                    onSpeakTelugu = viewModel::toggleSpeakTelugu,
                    onReport1930 = { NotificationHelper.dialCyberCrime1930(context) },
                    modifier = contentModifier
                )

                TrinetraDestination.GUARDIAN -> FamilyGuardianScreen(
                    config = guardianConfig,
                    sendSmsGranted = sendSmsGranted,
                    lastFallbackPhone = guardianNotice?.fallbackPhone,
                    lastFallbackBody = guardianNotice?.fallbackBody,
                    onBack = { viewModel.navigateTo(TrinetraDestination.SHIELD) },
                    onToggleEnabled = viewModel::setGuardianEnabled,
                    onSaveConfig = viewModel::saveGuardianConfig,
                    onRequestSendSmsPermission = {
                        sendSmsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                    },
                    onSendTestAlert = viewModel::sendTestGuardianAlert,
                    onOpenFallbackSms = { phone, body ->
                        GuardianSmsSender.openPrefilledSmsApp(context, phone, body)
                    },
                    modifier = contentModifier
                )
            }
        }

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NAV_ITEMS.forEach { item ->
                        val selected = destination == item.destination
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(item.destination) },
                            icon = {
                                NavIconWithOptionalBadge(
                                    item = item,
                                    selected = selected,
                                    blockedCount = dashboard.threatsBlocked
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    screenContent(Modifier.fillMaxSize())
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = bgBase.copy(alpha = 0f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (destination != TrinetraDestination.GUARDIAN) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = destination == item.destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        NavIconWithOptionalBadge(
                                            item = item,
                                            selected = selected,
                                            blockedCount = dashboard.threatsBlocked
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                screenContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }

    if (showAccountSheet) {
        AccountSheet(
            displayName = userDisplayName,
            email = userEmail,
            syncStatus = cloudSyncStatus,
            onSyncNow = { viewModel.syncAllToCloud() },
            onSignOut = {
                showAccountSheet = false
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onBeforeSignOut = { viewModel.prepareForSignOut() }
                )
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    selectedAlert?.let { alert ->
        ThreatDetailSheet(
            record = alert,
            isSpeaking = isSpeaking,
            activeUtteranceText = activeUtteranceText,
            voiceStatusMessage = voiceStatusMessage,
            onSpeakTelugu = viewModel::toggleSpeakTelugu,
            onReport1930 = { NotificationHelper.dialCyberCrime1930(context) },
            onDismissAlert = { viewModel.dismissAlert(alert) },
            onDelete = { viewModel.deleteThreat(alert.id) },
            onClose = { viewModel.selectAlert(null) }
        )
    }
}

@Composable
private fun NavIconWithOptionalBadge(
    item: NavTabItem,
    selected: Boolean,
    blockedCount: Int
) {
    val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
    if (item.destination == TrinetraDestination.LOG && blockedCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = TrinetraThemeExtras.colors.highRisk,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(if (blockedCount > 99) "99+" else blockedCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = stringResource(item.labelRes)
            )
        }
    } else {
        Icon(
            imageVector = iconVector,
            contentDescription = stringResource(item.labelRes)
        )
    }
}
