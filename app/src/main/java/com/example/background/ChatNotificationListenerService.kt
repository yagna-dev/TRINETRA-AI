package com.example.background

import android.app.Notification
import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.CaptureStatusTracker
import com.example.data.ShieldPreferences
import com.example.data.ThreatSource

class ChatNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        CaptureStatusTracker.setListenerConnected(applicationContext, true)
        Log.d(TAG, "NotificationListenerService connected.")
    }

    override fun onListenerDisconnected() {
        CaptureStatusTracker.setListenerConnected(applicationContext, false)
        Log.w(TAG, "NotificationListenerService disconnected; requesting rebind.")
        try {
            requestRebind(ComponentName(this, ChatNotificationListenerService::class.java))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to request NotificationListenerService rebind", e)
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val appContext = applicationContext

        if (!ShieldPreferences.isShieldActive(appContext)) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val pkg = sbn.packageName
        if (pkg !in MONITORED_PACKAGES) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val sender = extractSender(extras)
        val messageText = extractMessageText(extras)

        if (messageText.isBlank()) return
        if (isSystemNoiseMessage(messageText)) return

        val sourceLabel = when (pkg) {
            "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
            "org.telegram.messenger" -> "Telegram"
            "com.google.android.apps.messaging", "com.samsung.android.messaging" -> "SMS"
            else -> "Chat"
        }

        val finalSender = sender.ifEmpty { sourceLabel }

        // Strict 5-second "$sender|$messageBody" deduplication with per-call expiry eviction
        if (CaptureStatusTracker.isDuplicateAndMark(finalSender, messageText)) {
            Log.d(TAG, "Skipped duplicate $sourceLabel notification within 5s from $finalSender")
            return
        }

        val source = if (pkg.contains("whatsapp", ignoreCase = true)) {
            ThreatSource.WHATSAPP
        } else {
            ThreatSource.SMS
        }

        val timestamp = System.currentTimeMillis()
        CaptureStatusTracker.recordEvent(
            context = appContext,
            source = sourceLabel,
            sender = finalSender,
            statusText = "Intercepted • Queued for scan…"
        )

        ScamScanWorker.enqueue(
            context = appContext,
            source = source,
            sourceLabel = sourceLabel,
            sender = finalSender,
            messageBody = messageText,
            timestamp = timestamp
        )
        Log.d(TAG, "Queued $sourceLabel notification from $finalSender for WorkManager analysis.")
    }

    override fun onDestroy() {
        CaptureStatusTracker.setListenerConnected(applicationContext, false)
        super.onDestroy()
    }

    private fun extractSender(extras: Bundle): String {
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        return title.ifEmpty { convTitle }
    }

    private fun extractMessageText(extras: Bundle): String {
        // Read EXTRA_BIG_TEXT first so long messages are not truncated, falling back to EXTRA_TEXT
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        if (bigText.isNotEmpty()) return bigText

        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (normalText.isNotEmpty()) return normalText

        // Fallback for multi-line WhatsApp / MessagingStyle summaries
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!lines.isNullOrEmpty()) {
            val lastLine = lines.lastOrNull { !it.isNullOrBlank() }?.toString()?.trim().orEmpty()
            if (lastLine.isNotEmpty()) return lastLine
        }

        return ""
    }

    private fun isSystemNoiseMessage(text: String): Boolean {
        val lower = text.lowercase().trim()
        return lower == "checking for new messages" ||
            lower == "searching for new messages" ||
            SUMMARY_COUNT_REGEX.matches(lower) ||
            CHATS_SUMMARY_REGEX.containsMatchIn(lower) ||
            lower == "whatsapp web is currently active" ||
            lower.startsWith("backing up messages") ||
            lower.startsWith("missed voice call") ||
            lower.startsWith("missed video call")
    }

    companion object {
        private const val TAG = "TrinetraNotifListener"
        private val SUMMARY_COUNT_REGEX = Regex("^\\d+\\s+new\\s+messages?$")
        private val CHATS_SUMMARY_REGEX = Regex("\\b\\d+\\s+messages?\\s+from\\s+\\d+\\s+chats?\\b")

        private val MONITORED_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.facebook.orca",
            "com.instagram.android"
        )
    }
}
