package com.example.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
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
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!ShieldPreferences.isShieldActive(context)) {
            Log.d(TAG, "Auto-Protect Shield is paused; skipping incoming SMS.")
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.firstOrNull()?.displayOriginatingAddress?.trim().orEmpty()
            .ifEmpty { "Unknown SMS" }
        val fullBody = buildString {
            messages.forEach { msg ->
                append(msg.displayMessageBody.orEmpty())
            }
        }.trim()

        if (fullBody.isBlank()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val result = ScamAnalyzer.analyze(
                    sender = sender,
                    messageText = fullBody,
                    sourceLabel = ThreatSource.SMS.label
                )
                val repo = ThreatRepository.from(appContext)
                val recordId = repo.recordAnalysis(
                    source = ThreatSource.SMS,
                    sender = sender,
                    messageText = fullBody,
                    result = result
                )
                if (result.verdict != ScamVerdict.SAFE) {
                    NotificationHelper.showThreatAlertNotification(
                        context = appContext,
                        recordId = recordId,
                        sender = sender,
                        sourceLabel = ThreatSource.SMS.label,
                        result = result
                    )
                }
                Log.d(TAG, "SMS analyzed ($sender): ${result.verdict.label} (${result.riskScore})")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to analyze incoming SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "TrinetraSmsReceiver"
    }
}
