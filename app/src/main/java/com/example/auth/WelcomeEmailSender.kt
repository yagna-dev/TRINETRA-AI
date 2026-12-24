package com.example.auth

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

sealed interface WelcomeEmailResult {
    data object Sent : WelcomeEmailResult
    data object SkippedEmptyEmail : WelcomeEmailResult
    data class SkippedMissingConfig(val missingKeys: List<String>) : WelcomeEmailResult
    data class Failed(val reason: String) : WelcomeEmailResult
}

object WelcomeEmailSender {
    private const val TAG = "WelcomeEmailSender"
    private const val EMAILJS_ENDPOINT = "https://api.emailjs.com/api/v1.0/email/send"
    private const val TIMEOUT_MS = 10_000

    private val PLACEHOLDER_VALUES = setOf(
        "YOUR_SERVICE_ID",
        "YOUR_TEMPLATE_ID",
        "YOUR_PUBLIC_KEY"
    )

    private fun isConfigured(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.isNotEmpty() && trimmed !in PLACEHOLDER_VALUES
    }

    /**
     * Sends a one-time welcome email via the EmailJS REST API on Dispatchers.IO.
     * Never throws; returns a structured result describing success or the exact failure reason.
     */
    suspend fun sendWelcomeEmail(
        toEmail: String,
        toName: String?
    ): WelcomeEmailResult = withContext(Dispatchers.IO) {
        val cleanEmail = toEmail.trim()
        if (cleanEmail.isEmpty()) {
            Log.w(TAG, "Skipping welcome email: user email is empty.")
            return@withContext WelcomeEmailResult.SkippedEmptyEmail
        }

        val serviceId = BuildConfig.EMAILJS_SERVICE_ID.trim()
        val templateId = BuildConfig.EMAILJS_TEMPLATE_ID.trim()
        val publicKey = BuildConfig.EMAILJS_PUBLIC_KEY.trim()

        val missingKeys = buildList {
            if (!isConfigured(serviceId)) add("EMAILJS_SERVICE_ID")
            if (!isConfigured(templateId)) add("EMAILJS_TEMPLATE_ID")
            if (!isConfigured(publicKey)) add("EMAILJS_PUBLIC_KEY")
        }
        if (missingKeys.isNotEmpty()) {
            val msg = "Missing/placeholder secrets: ${missingKeys.joinToString(", ")}"
            Log.w(TAG, "Skipping EmailJS welcome email: $msg")
            return@withContext WelcomeEmailResult.SkippedMissingConfig(missingKeys)
        }

        val recipientName = toName?.trim()?.ifEmpty { null } ?: "User"
        var connection: HttpURLConnection? = null
        try {
            val payload = JSONObject().apply {
                put("service_id", serviceId)
                put("template_id", templateId)
                put("user_id", publicKey)
                put(
                    "template_params",
                    JSONObject().apply {
                        put("to_email", cleanEmail)
                        put("to_name", recipientName)
                    }
                )
            }

            val url = URL(EMAILJS_ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Origin", "https://localhost")
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                Log.d(TAG, "Welcome email sent successfully via EmailJS (HTTP $responseCode).")
                WelcomeEmailResult.Sent
            } else {
                val errorBody = try {
                    connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }?.trim().orEmpty()
                Log.w(TAG, "EmailJS HTTP $responseCode response body: $errorBody")
                val reason = if (errorBody.isNotEmpty()) {
                    "HTTP $responseCode: ${errorBody.take(400)}"
                } else {
                    "HTTP $responseCode"
                }
                WelcomeEmailResult.Failed(reason)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = e.localizedMessage?.trim()?.take(180)?.ifEmpty { null }
                ?: e::class.java.simpleName
            Log.w(TAG, "EmailJS failed: $reason", e)
            WelcomeEmailResult.Failed(reason)
        } finally {
            connection?.disconnect()
        }
    }
}
