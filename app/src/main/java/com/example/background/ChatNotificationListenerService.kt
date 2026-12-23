package com.example.background

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.ai.ScamAnalyzer
import com.example.ai.ScamVerdict
import com.example.data.ShieldPreferences
import com.example.data.ThreatRepository
import com.example.data.ThreatSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ChatNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentMessageHashes = ConcurrentHashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!ShieldPreferences.isShieldActive(applicationContext)) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val packageName = sbn.packageName
        if (packageName !in MONITORED_PACKAGES) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val messageText = bigText.ifEmpty { normalText }

        if (messageText.isBlank()) return
        if (isSystemNoiseMessage(messageText)) return

        val dedupeKey = "$packageName|$sender|$messageText"
        val now = System.currentTimeMillis()
        val previous = recentMessageHashes.put(dedupeKey, now)
        if (previous != null && (now - previous) < DEDUPE_WINDOW_MS) {
            return
        }
        pruneOldEntries(now)

        val source = if (packageName.contains("whatsapp", ignoreCase = true)) {
            ThreatSource.WHATSAPP
        } else {
            ThreatSource.SMS
        }

        val sourceLabel = when (packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
            "org.telegram.messenger" -> "Telegram"
            "com.google.android.apps.messaging", "com.samsung.android.messaging" -> "SMS"
            else -> "Chat"
        }

        val finalSender = sender.ifEmpty { sourceLabel }
        val appContext = applicationContext

        serviceScope.launch {
            try {
                val result = ScamAnalyzer.analyze(
                    sender = finalSender,
                    messageText = messageText,
                    sourceLabel = sourceLabel
                )
                val repo = ThreatRepository.from(appContext)
                val recordId = repo.recordAnalysis(
                    source = source,
                    sender = finalSender,
                    messageText = messageText,
                    result = result
                )
                if (result.verdict != ScamVerdict.SAFE) {
                    NotificationHelper.showThreatAlertNotification(
                        context = appContext,
                        recordId = recordId,
                        sender = finalSender,
                        sourceLabel = sourceLabel,
                        result = result
                    )
                }
                Log.d(TAG, "$sourceLabel analyzed ($finalSender): ${result.verdict.label} (${result.riskScore})")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to analyze notification from $packageName", e)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isSystemNoiseMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower == "checking for new messages" ||
            lower.endsWith("new messages") ||
            lower == "whatsapp web is currently active" ||
            lower.startsWith("backing up messages") ||
            lower.startsWith("missed voice call") ||
            lower.startsWith("missed video call")
    }

    private fun pruneOldEntries(now: Long) {
        if (recentMessageHashes.size > 60) {
            recentMessageHashes.entries.removeIf { (_, ts) -> (now - ts) > DEDUPE_WINDOW_MS }
        }
    }

    companion object {
        private const val TAG = "TrinetraNotifListener"
        private const val DEDUPE_WINDOW_MS = 60_000L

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
