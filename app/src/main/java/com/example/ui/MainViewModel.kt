package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ImageUtils
import com.example.ai.ScamAnalyzer
import com.example.ai.ScamVerdict
import com.example.auth.WelcomeEmailResult
import com.example.auth.WelcomeEmailSender
import com.example.background.GuardianSendResult
import com.example.background.GuardianSmsSender
import com.example.background.NotificationHelper
import com.example.background.UrgentAlertPlayer
import com.example.data.CaptureStatus
import com.example.data.CaptureStatusTracker
import com.example.data.GuardianConfig
import com.example.data.GuardianPreferences
import com.example.data.ShieldPreferences
import com.example.data.ThreatRecord
import com.example.data.ThreatRepository
import com.example.data.ThreatSource
import com.example.data.cloud.CloudSyncRepository
import com.example.tts.TeluguVoiceHelper
import com.example.ui.components.CloudSyncStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThreatFilter(val label: String) {
    ALL("All"),
    HIGH_RISK("High Risk"),
    SUSPICIOUS("Suspicious"),
    SAFE("Safe")
}

enum class TrinetraDestination(val route: String) {
    SHIELD("shield"),
    LOG("threat_log"),
    SCAN("manual_scan"),
    GUARDIAN("family_guardian")
}

data class GuardianUiNotice(
    val message: String,
    val fallbackPhone: String? = null,
    val fallbackBody: String? = null
)

sealed interface ManualScanState {
    data object Idle : ManualScanState
    data object Scanning : ManualScanState
    data class Result(val record: ThreatRecord) : ManualScanState
    data class Error(val message: String) : ManualScanState
}

data class PermissionStatus(
    val smsGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val postNotificationsGranted: Boolean = false
)

data class ShieldDashboardState(
    val isShieldActive: Boolean = true,
    val messagesScanned: Int = 0,
    val threatsBlocked: Int = 0,
    val allThreats: List<ThreatRecord> = emptyList(),
    val filteredThreats: List<ThreatRecord> = emptyList(),
    val activeFilter: ThreatFilter = ThreatFilter.ALL,
    val permissions: PermissionStatus = PermissionStatus()
)

class MainViewModel(
    private val app: Application,
    private val currentUserId: String,
    private val cloudRepository: CloudSyncRepository,
    initialUser: FirebaseUser? = null
) : ViewModel() {
    private val repository = ThreatRepository.from(app)
    private val voiceHelper = TeluguVoiceHelper(app)

    private val _isShieldActive = MutableStateFlow(ShieldPreferences.isShieldActive(app))
    private val _activeFilter = MutableStateFlow(ThreatFilter.ALL)
    private val _permissions = MutableStateFlow(readPermissions())

    private val _selectedAlert = MutableStateFlow<ThreatRecord?>(null)
    val selectedAlert: StateFlow<ThreatRecord?> = _selectedAlert.asStateFlow()

    private val _currentDestination = MutableStateFlow(TrinetraDestination.SHIELD)
    val currentDestination: StateFlow<TrinetraDestination> = _currentDestination.asStateFlow()

    private val _manualScanState = MutableStateFlow<ManualScanState>(ManualScanState.Idle)
    val manualScanState: StateFlow<ManualScanState> = _manualScanState.asStateFlow()

    private val _isScanningImage = MutableStateFlow(false)
    val isScanningImage: StateFlow<Boolean> = _isScanningImage.asStateFlow()

    private val _imageScanError = MutableStateFlow<String?>(null)
    val imageScanError: StateFlow<String?> = _imageScanError.asStateFlow()

    private val _guardianConfig = MutableStateFlow(GuardianPreferences.loadConfig(app))
    val guardianConfig: StateFlow<GuardianConfig> = _guardianConfig.asStateFlow()

    private val _sendSmsGranted = MutableStateFlow(GuardianSmsSender.hasSendSmsPermission(app))
    val sendSmsGranted: StateFlow<Boolean> = _sendSmsGranted.asStateFlow()

    private val _guardianNotice = MutableStateFlow<GuardianUiNotice?>(null)
    val guardianNotice: StateFlow<GuardianUiNotice?> = _guardianNotice.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Idle)
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private val _welcomeEmailNotice = MutableStateFlow<String?>(null)
    val welcomeEmailNotice: StateFlow<String?> = _welcomeEmailNotice.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = voiceHelper.isSpeaking
    val activeUtteranceText: StateFlow<String?> = voiceHelper.activeUtteranceText
    val voiceStatusMessage: StateFlow<String?> = voiceHelper.voiceStatusMessage
    val isTestingAlert: StateFlow<Boolean> = UrgentAlertPlayer.isPlaying
    val captureStatus: StateFlow<CaptureStatus> = CaptureStatusTracker.status

    private var guardianSyncJob: Job? = null
    private var threatsSyncJob: Job? = null
    private var sessionActive = false

    init {
        CaptureStatusTracker.refreshFromPrefs(app)
        if (currentUserId.isNotBlank()) {
            ensureSessionStarted(initialUser)
        }
    }

    /**
     * Runs once per active sign-in session (safe across rotations, and re-runs cleanly if the user
     * signs out and signs back in with the same UID while MainActivity stays alive).
     */
    fun ensureSessionStarted(user: FirebaseUser?) {
        if (currentUserId.isBlank() || sessionActive) return
        sessionActive = true
        startCloudSync(user ?: Firebase.auth.currentUser)
    }

    fun clearWelcomeEmailNotice() {
        _welcomeEmailNotice.value = null
    }

    private fun startCloudSync(user: FirebaseUser?) {
        _cloudSyncStatus.value = CloudSyncStatus.Syncing

        if (user != null) {
            viewModelScope.launch {
                val profileResult = cloudRepository.upsertUserProfile(user, _isShieldActive.value)
                profileResult
                    .onSuccess { needsWelcomeEmail ->
                        val email = user.email?.trim().orEmpty()
                        if (needsWelcomeEmail && email.isNotEmpty()) {
                            try {
                                when (
                                    val result = WelcomeEmailSender.sendWelcomeEmail(
                                        toEmail = email,
                                        toName = user.displayName
                                    )
                                ) {
                                    WelcomeEmailResult.Sent -> {
                                        val markResult = cloudRepository.markWelcomeEmailSent(user.uid)
                                        if (markResult.isSuccess) {
                                            _welcomeEmailNotice.value = "Welcome email sent!"
                                        } else {
                                            val err = markResult.exceptionOrNull()?.localizedMessage ?: "Firestore update failed"
                                            _welcomeEmailNotice.value = "Welcome email sent, but flag update failed: $err"
                                        }
                                    }
                                    is WelcomeEmailResult.SkippedMissingConfig -> {
                                        _welcomeEmailNotice.value =
                                            "EmailJS failed: missing ${result.missingKeys.joinToString(", ")} in Secrets panel"
                                    }
                                    WelcomeEmailResult.SkippedEmptyEmail -> {
                                        _welcomeEmailNotice.value = "EmailJS failed: Google account has no email"
                                    }
                                    is WelcomeEmailResult.Failed -> {
                                        _welcomeEmailNotice.value = "EmailJS failed: ${result.reason}"
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val reason = e.localizedMessage ?: e::class.java.simpleName
                                Log.w(TAG, "Welcome email flow skipped safely: $reason", e)
                                _welcomeEmailNotice.value = "EmailJS failed: $reason"
                            }
                        }
                    }
                    .onFailure { error ->
                        val msg = error.localizedMessage ?: "Profile sync failed"
                        _cloudSyncStatus.value = CloudSyncStatus.Error(msg)
                        _welcomeEmailNotice.value = "Profile check failed: $msg"
                    }
            }
        }

        guardianSyncJob?.cancel()
        guardianSyncJob = viewModelScope.launch {
            cloudRepository.observeGuardianSettings(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing guardian settings", rootError)
                    _cloudSyncStatus.value = CloudSyncStatus.Error(
                        rootError.localizedMessage ?: "Unable to sync Family Guardian settings"
                    )
                }
                .collect { cloudSettings ->
                    if (cloudSettings != null) {
                        val mapped = cloudSettings.toLocalConfig()
                        if (mapped != _guardianConfig.value) {
                            GuardianPreferences.saveConfig(app, mapped)
                            _guardianConfig.value = mapped
                        }
                    }
                    if (_cloudSyncStatus.value !is CloudSyncStatus.Error) {
                        _cloudSyncStatus.value = CloudSyncStatus.Synced
                    }
                }
        }

        threatsSyncJob?.cancel()
        threatsSyncJob = viewModelScope.launch {
            cloudRepository.observeThreats(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing synced threats", rootError)
                    _cloudSyncStatus.value = CloudSyncStatus.Error(
                        rootError.localizedMessage ?: "Unable to sync Threat Log"
                    )
                }
                .collect { cloudThreats ->
                    withContext(Dispatchers.IO) {
                        cloudThreats.forEach { cloudRecord ->
                            repository.insertIfMissingFromCloud(cloudRecord.toLocalThreatRecord())
                        }
                    }
                    if (_cloudSyncStatus.value !is CloudSyncStatus.Error) {
                        _cloudSyncStatus.value = CloudSyncStatus.Synced
                    }
                }
        }
    }

    fun syncAllToCloud() {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            _cloudSyncStatus.value = CloudSyncStatus.Syncing
            val guardianRes = cloudRepository.saveGuardianSettings(currentUserId, _guardianConfig.value)
            val shieldRes = cloudRepository.updateShieldActive(currentUserId, _isShieldActive.value)
            var lastError: Throwable? = guardianRes.exceptionOrNull() ?: shieldRes.exceptionOrNull()

            val localThreats = withContext(Dispatchers.IO) { repository.getAllSnapshot() }
            for (record in localThreats) {
                val res = cloudRepository.uploadThreatRecord(currentUserId, record)
                if (res.isFailure && lastError == null) {
                    lastError = res.exceptionOrNull()
                }
            }

            _cloudSyncStatus.value = if (lastError != null) {
                CloudSyncStatus.Error(lastError.localizedMessage ?: "Sync incomplete")
            } else {
                CloudSyncStatus.Synced
            }
        }
    }

    fun prepareForSignOut() {
        sessionActive = false
        guardianSyncJob?.cancel()
        threatsSyncJob?.cancel()
        guardianSyncJob = null
        threatsSyncJob = null
        _welcomeEmailNotice.value = null
        UrgentAlertPlayer.stop()
        voiceHelper.stop()
    }

    val dashboardState: StateFlow<ShieldDashboardState> = combine(
        _isShieldActive,
        repository.allThreats,
        _activeFilter,
        _permissions
    ) { active, threats, filter, perms ->
        val blockedCount = threats.count { it.scamVerdict != ScamVerdict.SAFE }
        val filtered = when (filter) {
            ThreatFilter.ALL -> threats
            ThreatFilter.HIGH_RISK -> threats.filter { it.scamVerdict == ScamVerdict.HIGH_RISK }
            ThreatFilter.SUSPICIOUS -> threats.filter { it.scamVerdict == ScamVerdict.SUSPICIOUS }
            ThreatFilter.SAFE -> threats.filter { it.scamVerdict == ScamVerdict.SAFE }
        }
        ShieldDashboardState(
            isShieldActive = active,
            messagesScanned = threats.size,
            threatsBlocked = blockedCount,
            allThreats = threats,
            filteredThreats = filtered,
            activeFilter = filter,
            permissions = perms
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShieldDashboardState(
            isShieldActive = _isShieldActive.value,
            permissions = _permissions.value
        )
    )

    private fun readPermissions(): PermissionStatus {
        return PermissionStatus(
            smsGranted = NotificationHelper.hasSmsPermissions(app),
            notificationAccessGranted = NotificationHelper.isNotificationServiceEnabled(app),
            postNotificationsGranted = NotificationHelper.hasPostNotificationsPermission(app)
        )
    }

    fun refreshPermissions() {
        _permissions.value = readPermissions()
        _sendSmsGranted.value = GuardianSmsSender.hasSendSmsPermission(app)
        CaptureStatusTracker.refreshFromPrefs(app)
    }

    fun toggleShield() {
        val next = !_isShieldActive.value
        ShieldPreferences.setShieldActive(app, next)
        _isShieldActive.value = next
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepository.updateShieldActive(currentUserId, next)
            }
        }
    }

    fun navigateTo(destination: TrinetraDestination) {
        _currentDestination.value = destination
    }

    fun setFilter(filter: ThreatFilter) {
        _activeFilter.value = filter
    }

    fun selectAlert(record: ThreatRecord?) {
        _selectedAlert.value = record
        if (record == null) {
            voiceHelper.stop()
            voiceHelper.clearStatusMessage()
            UrgentAlertPlayer.stop()
        }
    }

    fun openAlertById(id: Long) {
        if (id <= 0L) return
        viewModelScope.launch {
            val record = repository.getById(id)
            if (record != null) {
                _currentDestination.value = TrinetraDestination.LOG
                _selectedAlert.value = record
            }
        }
    }

    fun dismissAlert(record: ThreatRecord) {
        viewModelScope.launch {
            repository.markDismissed(record.id)
            if (currentUserId.isNotBlank()) {
                cloudRepository.markThreatDismissed(currentUserId, record)
            }
            selectAlert(null)
        }
    }

    fun deleteThreat(id: Long) {
        viewModelScope.launch {
            val existing = repository.getById(id)
            repository.deleteById(id)
            if (existing != null && currentUserId.isNotBlank()) {
                cloudRepository.deleteThreat(currentUserId, existing)
            }
            if (_selectedAlert.value?.id == id) {
                selectAlert(null)
            }
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAll()
            if (currentUserId.isNotBlank()) {
                cloudRepository.clearAllThreats(currentUserId)
            }
            selectAlert(null)
        }
    }

    fun runManualScan(sender: String, messageText: String, source: ThreatSource = ThreatSource.MANUAL) {
        val cleanText = messageText.trim()
        if (cleanText.isEmpty()) {
            _manualScanState.value = ManualScanState.Error("Please paste or enter a message to analyze.")
            return
        }

        viewModelScope.launch {
            _manualScanState.value = ManualScanState.Scanning
            try {
                val result = ScamAnalyzer.analyze(
                    sender = sender.ifBlank { "Manual Check" },
                    messageText = cleanText,
                    sourceLabel = source.label
                )
                val id = repository.recordAnalysis(
                    source = source,
                    sender = sender.ifBlank { "Manual Check" },
                    messageText = cleanText,
                    result = result
                )
                val saved = ThreatRecord(
                    id = id,
                    source = source.name,
                    sender = sender.ifBlank { "Manual Check" },
                    messageText = cleanText,
                    riskScore = result.riskScore,
                    verdict = result.verdict.label,
                    scamCategory = result.scamCategory,
                    flaggedPhrasesJson = ThreatRecord.encodePhrases(result.flaggedPhrases),
                    explanationTelugu = result.explanationTelugu,
                    explanationEnglish = result.explanationEnglish,
                    timestamp = System.currentTimeMillis(),
                    isDismissed = false
                )
                _manualScanState.value = ManualScanState.Result(saved)
                if (currentUserId.isNotBlank()) {
                    viewModelScope.launch {
                        cloudRepository.uploadThreatRecord(currentUserId, saved)
                    }
                }
                if (NotificationHelper.isHighRiskAlarm(result)) {
                    UrgentAlertPlayer.playHighRiskAlert(app)
                    triggerGuardianAlertWithNotice(result.scamCategory, result.riskScore)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Manual scan timed out", e)
                _manualScanState.value = ManualScanState.Error(
                    "Scan timed out. Check your internet connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Manual scan failed", e)
                _manualScanState.value = ManualScanState.Error(
                    e.localizedMessage ?: "Analysis failed. Please try again."
                )
            }
        }
    }

    fun scanScreenshotUri(uri: Uri) {
        viewModelScope.launch {
            _isScanningImage.value = true
            _imageScanError.value = null
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    ImageUtils.decodeScaledBitmap(app, uri)
                }
                analyzeAndPresentImage(bitmap, ThreatSource.SCREENSHOT)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Screenshot scan timed out", e)
                _imageScanError.value = "Image scan timed out. Check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screenshot scan failed", e)
                _imageScanError.value = e.localizedMessage ?: "Could not scan the selected image."
            } finally {
                _isScanningImage.value = false
            }
        }
    }

    fun scanCapturedBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _isScanningImage.value = true
            _imageScanError.value = null
            try {
                analyzeAndPresentImage(bitmap, ThreatSource.CAMERA)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Camera photo scan timed out", e)
                _imageScanError.value = "Photo scan timed out. Check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Camera photo scan failed", e)
                _imageScanError.value = e.localizedMessage ?: "Could not scan the captured photo."
            } finally {
                _isScanningImage.value = false
            }
        }
    }

    private suspend fun analyzeAndPresentImage(bitmap: Bitmap, source: ThreatSource) {
        val result = ScamAnalyzer.analyzeImage(
            bitmap = bitmap,
            sourceLabel = source.label
        )
        val extracted = result.extractedText.ifBlank {
            "Scanned ${source.label.lowercase()} (no readable text detected)"
        }
        val senderLabel = if (source == ThreatSource.SCREENSHOT) {
            "Uploaded Screenshot"
        } else {
            "Captured Photo"
        }
        val id = repository.recordAnalysis(
            source = source,
            sender = senderLabel,
            messageText = extracted,
            result = result
        )
        val saved = ThreatRecord(
            id = id,
            source = source.name,
            sender = senderLabel,
            messageText = extracted,
            riskScore = result.riskScore,
            verdict = result.verdict.label,
            scamCategory = result.scamCategory,
            flaggedPhrasesJson = ThreatRecord.encodePhrases(result.flaggedPhrases),
            explanationTelugu = result.explanationTelugu,
            explanationEnglish = result.explanationEnglish,
            timestamp = System.currentTimeMillis(),
            isDismissed = false
        )
        _selectedAlert.value = saved
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepository.uploadThreatRecord(currentUserId, saved)
            }
        }
        if (NotificationHelper.isHighRiskAlarm(result)) {
            UrgentAlertPlayer.playHighRiskAlert(app)
            triggerGuardianAlertWithNotice(result.scamCategory, result.riskScore)
        }
    }

    fun setImageScanError(message: String) {
        _imageScanError.value = message
    }

    fun clearImageScanError() {
        _imageScanError.value = null
    }

    fun resetManualScan() {
        _manualScanState.value = ManualScanState.Idle
        _imageScanError.value = null
        voiceHelper.stop()
        voiceHelper.clearStatusMessage()
    }

    fun toggleSpeakTelugu(text: String) {
        if (voiceHelper.isSpeaking.value && voiceHelper.activeUtteranceText.value == text.trim()) {
            voiceHelper.stop()
        } else {
            voiceHelper.speakTelugu(text)
        }
    }

    fun toggleTestAlertSound() {
        if (UrgentAlertPlayer.isPlaying.value) {
            UrgentAlertPlayer.stop()
        } else {
            UrgentAlertPlayer.playHighRiskAlert(app)
        }
    }

    fun setGuardianEnabled(enabled: Boolean) {
        GuardianPreferences.setEnabled(app, enabled)
        val updated = GuardianPreferences.loadConfig(app)
        _guardianConfig.value = updated
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepository.saveGuardianSettings(currentUserId, updated)
            }
        }
    }

    fun saveGuardianConfig(userName: String, phoneDigits: String) {
        val current = _guardianConfig.value
        val updated = current.copy(
            userName = userName.trim(),
            phoneDigits10 = phoneDigits.filter { it.isDigit() }.take(10)
        )
        GuardianPreferences.saveConfig(app, updated)
        val saved = GuardianPreferences.loadConfig(app)
        _guardianConfig.value = saved
        _guardianNotice.value = GuardianUiNotice("Family Guardian contact saved.")
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepository.saveGuardianSettings(currentUserId, saved)
            }
        }
    }

    fun sendTestGuardianAlert() {
        val config = _guardianConfig.value
        if (!config.hasValidPhone) {
            _guardianNotice.value = GuardianUiNotice("Enter a valid 10-digit trusted contact number first.")
            return
        }
        val body = GuardianSmsSender.buildTestMessage(config.displayUserName)
        handleGuardianSendResult(
            result = GuardianSmsSender.sendSms(app, config.fullPhoneNumber, body),
            successMessage = "Test Guardian SMS sent to ${config.fullPhoneNumber}."
        )
    }

    private fun triggerGuardianAlertWithNotice(scamCategory: String, riskScore: Int) {
        val result = GuardianSmsSender.sendAutoAlertIfEnabled(
            context = app,
            scamCategory = scamCategory,
            riskScore = riskScore
        )
        if (result != GuardianSendResult.Skipped) {
            val phone = _guardianConfig.value.fullPhoneNumber
            handleGuardianSendResult(
                result = result,
                successMessage = "Guardian alert sent to $phone."
            )
        }
    }

    private fun handleGuardianSendResult(result: GuardianSendResult, successMessage: String) {
        when (result) {
            GuardianSendResult.Sent -> {
                _guardianNotice.value = GuardianUiNotice(successMessage)
            }
            GuardianSendResult.Skipped -> Unit
            is GuardianSendResult.PermissionDenied -> {
                _guardianNotice.value = GuardianUiNotice(
                    message = "SEND_SMS permission not granted. Send via your SMS app instead.",
                    fallbackPhone = result.phone,
                    fallbackBody = result.message
                )
            }
            is GuardianSendResult.Failed -> {
                _guardianNotice.value = GuardianUiNotice(
                    message = "Auto SMS failed: ${result.reason}",
                    fallbackPhone = result.phone,
                    fallbackBody = result.message
                )
            }
        }
    }

    fun clearGuardianNotice() {
        _guardianNotice.value = null
    }

    fun stopSpeaking() {
        voiceHelper.stop()
    }

    override fun onCleared() {
        UrgentAlertPlayer.stop()
        voiceHelper.shutdown()
        super.onCleared()
    }

    companion object {
        private const val TAG = "MainViewModel"
    }
}
