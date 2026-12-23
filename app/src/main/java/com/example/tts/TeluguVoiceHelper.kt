package com.example.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class TeluguVoiceHelper(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isTeluguAvailable = false
    private var pendingText: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeUtteranceText = MutableStateFlow<String?>(null)
    val activeUtteranceText: StateFlow<String?> = _activeUtteranceText.asStateFlow()

    private val _voiceStatusMessage = MutableStateFlow<String?>(null)
    val voiceStatusMessage: StateFlow<String?> = _voiceStatusMessage.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "TTS initialization failed with status $status")
            isReady = false
            return
        }

        val engine = tts ?: return
        val teluguLocale = Locale.forLanguageTag("te-IN")
        val langResult = engine.setLanguage(teluguLocale)
        isTeluguAvailable = langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED
        engine.setSpeechRate(0.95f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _activeUtteranceText.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _activeUtteranceText.value = null
            }
        })
        isReady = true

        pendingText?.let { queued ->
            pendingText = null
            speakTelugu(queued)
        }
    }

    fun speakTelugu(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        _voiceStatusMessage.value = null
        if (!isReady) {
            pendingText = clean
            return
        }

        val engine = tts ?: return
        if (!isTeluguAvailable) {
            val teluguLocale = Locale.forLanguageTag("te-IN")
            val retry = engine.setLanguage(teluguLocale)
            isTeluguAvailable = retry != TextToSpeech.LANG_MISSING_DATA &&
                retry != TextToSpeech.LANG_NOT_SUPPORTED
        }

        if (!isTeluguAvailable) {
            _voiceStatusMessage.value = appContext.getString(R.string.error_no_telugu_tts)
        }

        val utteranceId = UUID.randomUUID().toString()
        _activeUtteranceText.value = clean
        _isSpeaking.value = true
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        pendingText = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _activeUtteranceText.value = null
    }

    fun clearStatusMessage() {
        _voiceStatusMessage.value = null
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isReady = false
    }

    companion object {
        private const val TAG = "TeluguVoiceHelper"
    }
}
