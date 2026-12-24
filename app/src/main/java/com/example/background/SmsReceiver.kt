package com.example.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.data.CaptureStatusTracker
import com.example.data.ShieldPreferences
import com.example.data.ThreatSource

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val appContext = context.applicationContext

        if (!ShieldPreferences.isShieldActive(appContext)) {
            Log.d(TAG, "Auto-Protect Shield is paused; skipping incoming SMS.")
            CaptureStatusTracker.recordEvent(
                context = appContext,
                source = ThreatSource.SMS.label,
                sender = "SMS",
                statusText = "Skipped (Protection Paused)"
            )
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) {
            Log.w(TAG, "SMS_RECEIVED contained no PDU messages.")
            return
        }

        val sender = messages.firstOrNull { !it.displayOriginatingAddress.isNullOrBlank() }
            ?.displayOriginatingAddress?.trim()
            ?: messages.firstOrNull { !it.originatingAddress.isNullOrBlank() }
                ?.originatingAddress?.trim()
            ?: "Unknown SMS"

        // Combine all multi-part SMS PDUs into the full message body
        val bodyBuilder = StringBuilder()
        for (msg in messages) {
            val part = msg.displayMessageBody ?: msg.messageBody ?: ""
            bodyBuilder.append(part)
        }
        val fullBody = bodyBuilder.toString().trim()

        if (fullBody.isBlank()) return

        if (CaptureStatusTracker.isDuplicateAndMark(sender, fullBody)) {
            Log.d(TAG, "Skipping duplicate SMS within 5s from $sender")
            return
        }

        val timestamp = System.currentTimeMillis()
        CaptureStatusTracker.recordEvent(
            context = appContext,
            source = ThreatSource.SMS.label,
            sender = sender,
            statusText = "Intercepted (${messages.size} part${if (messages.size == 1) "" else "s"}) • Queued for scan…"
        )

        // Immediately hand off to WorkManager so onReceive() finishes well under 50ms.
        ScamScanWorker.enqueue(
            context = appContext,
            source = ThreatSource.SMS,
            sourceLabel = ThreatSource.SMS.label,
            sender = sender,
            messageBody = fullBody,
            timestamp = timestamp
        )
        Log.d(TAG, "Queued SMS from $sender (${messages.size} parts) for WorkManager analysis.")
    }

    companion object {
        private const val TAG = "TrinetraSmsReceiver"
    }
}
