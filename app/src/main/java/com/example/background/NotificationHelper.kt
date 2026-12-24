package com.example.background

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.ScamAnalysisResult
import com.example.ai.ScamVerdict

object NotificationHelper {
    const val CHANNEL_ID_ALERTS = "trinetra_scam_alerts"
    const val CHANNEL_ID_HIGH_RISK_ALARM = "trinetra_high_risk_alarm"
    const val EXTRA_ALERT_ID = "extra_trinetra_alert_id"
    const val HIGH_RISK_SCORE_THRESHOLD = 70

    fun isHighRiskAlarm(result: ScamAnalysisResult): Boolean =
        result.verdict == ScamVerdict.HIGH_RISK && result.riskScore >= HIGH_RISK_SCORE_THRESHOLD

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            // Standard channel for Suspicious messages (normal notification chime)
            val suspiciousChannel = NotificationChannel(
                CHANNEL_ID_ALERTS,
                context.getString(R.string.notif_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_alerts_desc)
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(suspiciousChannel)

            // Dedicated alarm channel for High Risk Scam (risk_score >= 70)
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val alarmAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val highRiskChannel = NotificationChannel(
                CHANNEL_ID_HIGH_RISK_ALARM,
                context.getString(R.string.notif_channel_high_risk),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_high_risk_desc)
                setSound(alarmUri, alarmAudioAttrs)
                enableVibration(true)
                vibrationPattern = UrgentAlertPlayer.ALARM_VIBRATION_PATTERN
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            manager.createNotificationChannel(highRiskChannel)
        }
    }

    fun showThreatAlertNotification(
        context: Context,
        recordId: Long,
        sender: String,
        sourceLabel: String,
        result: ScamAnalysisResult
    ) {
        if (result.verdict == ScamVerdict.SAFE) return

        createNotificationChannels(context)

        val isHighRisk = isHighRiskAlarm(result)

        // Fire distinct STREAM_ALARM dual-beep + strong vibration strictly for High Risk Scam (>= 70)
        val sirenPlayed = if (isHighRisk) {
            UrgentAlertPlayer.playHighRiskAlert(context)
        } else {
            false
        }

        // Silently alert Family Guardian contact on High Risk Scam even if notifications are muted
        if (isHighRisk) {
            GuardianSmsSender.sendAutoAlertIfEnabled(
                context = context,
                scamCategory = result.scamCategory,
                riskScore = result.riskScore
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALERT_ID, recordId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            recordId.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val severityPrefix = if (isHighRisk) {
            "High Risk Scam"
        } else {
            "Suspicious Message"
        }

        val title = "$severityPrefix • ${result.riskScore}/100"
        val triggers = if (result.flaggedPhrases.isNotEmpty()) {
            "Triggers: ${result.flaggedPhrases.take(4).joinToString(", ")}"
        } else {
            "Sender: $sender"
        }

        val summaryLine = "${result.scamCategory} via $sourceLabel"
        val expandedBody = buildString {
            append(summaryLine)
            append("\n")
            append(triggers)
            if (result.explanationTelugu.isNotBlank()) {
                append("\n\n")
                append(result.explanationTelugu)
            }
        }

        val accentColor = if (isHighRisk) 0xFFEF4444.toInt() else 0xFFF59E0B.toInt()
        val channelId = if (isHighRisk) CHANNEL_ID_HIGH_RISK_ALARM else CHANNEL_ID_ALERTS

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText("$summaryLine — $triggers")
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setPriority(if (isHighRisk) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isHighRisk) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(accentColor)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (isHighRisk) {
            if (sirenPlayed) {
                // Avoid muddy overlap with the sharp STREAM_ALARM ToneGenerator pattern
                builder.setSilent(true)
            } else {
                builder.setVibrate(UrgentAlertPlayer.ALARM_VIBRATION_PATTERN)
            }
        } else {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        NotificationManagerCompat.from(context).notify(recordId.toInt(), builder.build())
    }

    fun hasSmsPermissions(context: Context): Boolean {
        val receiveGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val readGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return receiveGranted && readGranted
    }

    fun hasPostNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isNotificationServiceEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val target = ComponentName(context, ChatNotificationListenerService::class.java)
        val names = flat.split(":")
        return names.any { entry ->
            !TextUtils.isEmpty(entry) && ComponentName.unflattenFromString(entry) == target
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun dialCyberCrime1930(context: Context) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
