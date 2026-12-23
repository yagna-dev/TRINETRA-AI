package com.example.background

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Plays a distinct, urgent dual-beep alarm pattern on STREAM_ALARM along with a
 * strong vibration waveform for High Risk Scam alerts (risk_score >= 70).
 */
object UrgentAlertPlayer {
    private const val TAG = "UrgentAlertPlayer"
    private const val ALARM_VOLUME_PERCENT = 100
    private const val BURST_CYCLES = 3

    val ALARM_VIBRATION_PATTERN = longArrayOf(0L, 420L, 120L, 420L, 120L, 650L)
    private val ALARM_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0, 255, 0, 255)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val playbackGeneration = AtomicLong(0L)

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeVibrator: Vibrator? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /**
     * Triggers the urgent alarm tone and strong vibration pattern.
     * Returns true if playback was successfully initiated.
     */
    fun playHighRiskAlert(context: Context): Boolean {
        val appContext = context.applicationContext
        stop()

        val generation = playbackGeneration.incrementAndGet()
        val vibrator = resolveVibrator(appContext)
        activeVibrator = vibrator
        triggerStrongVibration(vibrator)

        return try {
            _isPlaying.value = true
            activeJob = scope.launch {
                var toneGenerator: ToneGenerator? = null
                try {
                    toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, ALARM_VOLUME_PERCENT)
                    repeat(BURST_CYCLES) { cycle ->
                        // Sharp emergency dual-beep cadence on STREAM_ALARM
                        toneGenerator.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 240)
                        delay(290L)
                        toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 220)
                        delay(if (cycle < BURST_CYCLES - 1) 360L else 260L)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to play ToneGenerator urgent alert", e)
                } finally {
                    try {
                        toneGenerator?.stopTone()
                        toneGenerator?.release()
                    } catch (_: Exception) {
                    }
                    if (playbackGeneration.get() == generation) {
                        _isPlaying.value = false
                        activeJob = null
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not start urgent alert playback", e)
            if (playbackGeneration.get() == generation) {
                _isPlaying.value = false
                activeJob = null
            }
            false
        }
    }

    fun stop() {
        playbackGeneration.incrementAndGet()
        val job = activeJob
        activeJob = null
        job?.cancel()

        try {
            activeVibrator?.cancel()
        } catch (_: Exception) {
        }
        activeVibrator = null
        _isPlaying.value = false
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve Vibrator service", e)
            null
        }
    }

    private fun triggerStrongVibration(vibrator: Vibrator?) {
        if (vibrator == null || !vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(
                    ALARM_VIBRATION_PATTERN,
                    ALARM_VIBRATION_AMPLITUDES,
                    -1
                )
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ALARM_VIBRATION_PATTERN, -1)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vibration failed", e)
        }
    }
}
