package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class CaptureStatus(
    val lastTimestamp: Long = 0L,
    val lastSource: String = "",
    val lastSender: String = "",
    val lastStatusText: String = "Waiting for incoming SMS or chat notifications",
    val isListenerConnected: Boolean = false
)

/**
 * Tracks background interception status and provides a shared 5-second in-memory
 * deduplication window for identical sender + message text across receivers/services.
 */
object CaptureStatusTracker {
    private const val PREFS_NAME = "trinetra_capture_status"
    private const val KEY_TIMESTAMP = "last_capture_ts"
    private const val KEY_SOURCE = "last_capture_source"
    private const val KEY_SENDER = "last_capture_sender"
    private const val KEY_STATUS = "last_capture_status"
    private const val KEY_LISTENER_CONNECTED = "listener_connected"

    const val DEDUPE_WINDOW_MS = 5_000L

    private val recentMessages = ConcurrentHashMap<String, Long>()
    private val _status = MutableStateFlow(CaptureStatus())
    val status: StateFlow<CaptureStatus> = _status.asStateFlow()

    /**
     * Returns true if the exact "$sender|$messageBody" was already seen within the last 5 seconds.
     * Expired entries are evicted on every check, and duplicates do not extend the TTL.
     */
    fun isDuplicateAndMark(sender: String, messageBody: String): Boolean {
        val key = "${sender.trim()}|${messageBody.trim()}"
        val now = System.currentTimeMillis()

        // Always evict expired entries so subsequent messages from the same sender are never blocked.
        recentMessages.entries.removeIf { (_, ts) -> (now - ts) >= DEDUPE_WINDOW_MS }

        val existing = recentMessages.putIfAbsent(key, now)
        return existing != null && (now - existing) < DEDUPE_WINDOW_MS
    }

    fun refreshFromPrefs(context: Context): CaptureStatus {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = CaptureStatus(
            lastTimestamp = prefs.getLong(KEY_TIMESTAMP, 0L),
            lastSource = prefs.getString(KEY_SOURCE, "").orEmpty(),
            lastSender = prefs.getString(KEY_SENDER, "").orEmpty(),
            lastStatusText = prefs.getString(
                KEY_STATUS,
                "Waiting for incoming SMS or chat notifications"
            ).orEmpty(),
            isListenerConnected = prefs.getBoolean(KEY_LISTENER_CONNECTED, false)
        )
        _status.value = loaded
        return loaded
    }

    fun recordEvent(
        context: Context,
        source: String,
        sender: String,
        statusText: String
    ) {
        val now = System.currentTimeMillis()
        val cleanSource = source.trim()
        val cleanSender = sender.trim().ifEmpty { "Unknown" }
        val cleanStatus = statusText.trim()

        val currentConnected = _status.value.isListenerConnected
        val updated = CaptureStatus(
            lastTimestamp = now,
            lastSource = cleanSource,
            lastSender = cleanSender,
            lastStatusText = cleanStatus,
            isListenerConnected = currentConnected
        )
        _status.value = updated

        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_TIMESTAMP, now)
            .putString(KEY_SOURCE, cleanSource)
            .putString(KEY_SENDER, cleanSender)
            .putString(KEY_STATUS, cleanStatus)
            .apply()
    }

    fun setListenerConnected(context: Context, connected: Boolean) {
        _status.value = _status.value.copy(isListenerConnected = connected)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LISTENER_CONNECTED, connected)
            .apply()
    }
}
