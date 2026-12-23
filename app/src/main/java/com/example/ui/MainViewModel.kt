package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ImageUtils
import com.example.ai.ScamAnalyzer
import com.example.ai.ScamVerdict
import com.example.background.NotificationHelper
import com.example.background.UrgentAlertPlayer
import com.example.data.ShieldPreferences
import com.example.data.ThreatRecord
import com.example.data.ThreatRepository
import com.example.data.ThreatSource
import com.example.tts.TeluguVoiceHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    SCAN("manual_scan")
}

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

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ThreatRepository.from(application)
    private val voiceHelper = TeluguVoiceHelper(application)

    private val _isShieldActive = MutableStateFlow(ShieldPreferences.isShieldActive(application))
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

    val isSpeaking: StateFlow<Boolean> = voiceHelper.isSpeaking
    val activeUtteranceText: StateFlow<String?> = voiceHelper.activeUtteranceText
    val voiceStatusMessage: StateFlow<String?> = voiceHelper.voiceStatusMessage
    val isTestingAlert: StateFlow<Boolean> = UrgentAlertPlayer.isPlaying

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
        val ctx = getApplication<Application>()
        return PermissionStatus(
            smsGranted = NotificationHelper.hasSmsPermissions(ctx),
            notificationAccessGranted = NotificationHelper.isNotificationServiceEnabled(ctx),
            postNotificationsGranted = NotificationHelper.hasPostNotificationsPermission(ctx)
        )
    }

    fun refreshPermissions() {
        _permissions.value = readPermissions()
    }

    fun toggleShield() {
        val next = !_isShieldActive.value
        ShieldPreferences.setShieldActive(getApplication(), next)
        _isShieldActive.value = next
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
            selectAlert(null)
        }
    }

    fun deleteThreat(id: Long) {
        viewModelScope.launch {
            repository.deleteById(id)
            if (_selectedAlert.value?.id == id) {
                selectAlert(null)
            }
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAll()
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
                if (NotificationHelper.isHighRiskAlarm(result)) {
                    UrgentAlertPlayer.playHighRiskAlert(getApplication())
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
                    ImageUtils.decodeScaledBitmap(getApplication(), uri)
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
        if (NotificationHelper.isHighRiskAlarm(result)) {
            UrgentAlertPlayer.playHighRiskAlert(getApplication())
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
            UrgentAlertPlayer.playHighRiskAlert(getApplication())
        }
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
