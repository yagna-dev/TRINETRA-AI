package com.example.background

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.GuardianPreferences

sealed interface GuardianSendResult {
    data object Sent : GuardianSendResult
    data object Skipped : GuardianSendResult
    data class PermissionDenied(val phone: String, val message: String) : GuardianSendResult
    data class Failed(val reason: String, val phone: String, val message: String) : GuardianSendResult
}

object GuardianSmsSender {
    private const val TAG = "GuardianSmsSender"

    fun hasSendSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun buildAlertMessage(
        userName: String,
        scamCategory: String,
        riskScore: Int
    ): String {
        val cleanName = userName.trim().ifEmpty { "Your family member" }
        val cleanCategory = scamCategory.trim().ifEmpty { "Scam" }
        return "⚠️ Trinetra Alert: $cleanName just received a High-Risk $cleanCategory scam (Score: $riskScore/100). Please check in with them before they click any link."
    }

    fun buildTestMessage(userName: String): String {
        val cleanName = userName.trim().ifEmpty { "Your family member" }
        return "⚠️ Trinetra Alert (Test): Guardian Mode is active for $cleanName. You will get an alert if they receive a High-Risk scam (Score 70+)."
    }

    fun sendAutoAlertIfEnabled(
        context: Context,
        scamCategory: String,
        riskScore: Int
    ): GuardianSendResult {
        val config = GuardianPreferences.loadConfig(context)
        if (!config.isReadyForAlerts) {
            return GuardianSendResult.Skipped
        }
        val body = buildAlertMessage(
            userName = config.displayUserName,
            scamCategory = scamCategory,
            riskScore = riskScore
        )
        return sendSms(context, config.fullPhoneNumber, body)
    }

    fun sendSms(
        context: Context,
        fullPhoneNumber: String,
        message: String
    ): GuardianSendResult {
        val cleanPhone = fullPhoneNumber.trim()
        if (cleanPhone.isEmpty()) {
            return GuardianSendResult.Failed(
                reason = "Trusted contact phone number is missing.",
                phone = "",
                message = message
            )
        }

        if (!hasSendSmsPermission(context)) {
            Log.w(TAG, "SEND_SMS permission not granted; falling back to manual SMS prompt.")
            return GuardianSendResult.PermissionDenied(
                phone = cleanPhone,
                message = message
            )
        }

        return try {
            val smsManager = resolveSmsManager(context)
                ?: return GuardianSendResult.Failed(
                    reason = "SMS service unavailable on this device.",
                    phone = cleanPhone,
                    message = message
                )

            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(cleanPhone, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(cleanPhone, null, message, null, null)
            }
            Log.d(TAG, "Guardian SMS alert sent to $cleanPhone")
            GuardianSendResult.Sent
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException sending Guardian SMS", e)
            GuardianSendResult.PermissionDenied(cleanPhone, message)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send Guardian SMS", e)
            GuardianSendResult.Failed(
                reason = e.localizedMessage ?: "Could not send SMS automatically.",
                phone = cleanPhone,
                message = message
            )
        }
    }

    fun openPrefilledSmsApp(
        context: Context,
        fullPhoneNumber: String,
        message: String
    ): Boolean {
        return try {
            val uri = Uri.parse("smsto:${fullPhoneNumber.trim()}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "No SMS app found to handle ACTION_SENDTO", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Could not launch SMS app", e)
            false
        }
    }

    private fun resolveSmsManager(context: Context): SmsManager? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
    }
}
