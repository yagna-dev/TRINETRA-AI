package com.example.background

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.ai.ScamAnalysisResult
import com.example.ai.ScamAnalyzer
import com.example.ai.ScamVerdict
import com.example.data.CaptureStatusTracker
import com.example.data.ShieldPreferences
import com.example.data.ThreatRecord
import com.example.data.ThreatRepository
import com.example.data.ThreatSource
import com.example.data.cloud.CloudSyncRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit

class ScamScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val sender = inputData.getString(KEY_SENDER)?.trim().orEmpty().ifEmpty { "Unknown Sender" }
        val messageBody = inputData.getString(KEY_MESSAGE_BODY)?.trim().orEmpty()
        val sourceName = inputData.getString(KEY_SOURCE_NAME) ?: ThreatSource.SMS.name
        val source = ThreatSource.fromName(sourceName)
        val sourceLabel = inputData.getString(KEY_SOURCE_LABEL)?.trim().orEmpty().ifEmpty { source.label }
        val timestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        if (messageBody.isBlank()) {
            return@withContext Result.success()
        }

        if (!ShieldPreferences.isShieldActive(applicationContext)) {
            Log.d(TAG, "Auto-Protect Shield paused before worker ran; skipping $sourceLabel from $sender.")
            return@withContext Result.success()
        }

        CaptureStatusTracker.recordEvent(
            context = applicationContext,
            source = sourceLabel,
            sender = sender,
            statusText = "Analyzing…${if (runAttemptCount > 0) " (retry ${runAttemptCount})" else ""}"
        )

        try {
            val result = withTimeout(WORKER_ANALYSIS_TIMEOUT_MS) {
                ScamAnalyzer.analyze(
                    sender = sender,
                    messageText = messageBody,
                    sourceLabel = sourceLabel,
                    primaryTimeoutMs = WORKER_PRIMARY_TIMEOUT_MS,
                    fallbackTimeoutMs = WORKER_FALLBACK_TIMEOUT_MS
                )
            }

            val repo = ThreatRepository.from(applicationContext)
            val recordId = repo.recordAnalysis(
                source = source,
                sender = sender,
                messageText = messageBody,
                result = result,
                timestamp = timestamp
            )

            // Best-effort cloud backup when signed in; local Room log is already durable.
            val signedInUid = Firebase.auth.currentUser?.uid
            if (!signedInUid.isNullOrBlank()) {
                val syncedRecord = ThreatRecord(
                    id = recordId,
                    source = source.name,
                    sender = sender,
                    messageText = messageBody,
                    riskScore = result.riskScore,
                    verdict = result.verdict.label,
                    scamCategory = result.scamCategory,
                    flaggedPhrasesJson = ThreatRecord.encodePhrases(result.flaggedPhrases),
                    explanationTelugu = result.explanationTelugu,
                    explanationEnglish = result.explanationEnglish,
                    timestamp = timestamp,
                    isDismissed = false
                )
                CloudSyncRepository(applicationContext).uploadThreatRecord(signedInUid, syncedRecord)
            }

            if (result.verdict != ScamVerdict.SAFE) {
                NotificationHelper.showThreatAlertNotification(
                    context = applicationContext,
                    recordId = recordId,
                    sender = sender,
                    sourceLabel = sourceLabel,
                    result = result
                )
            }

            CaptureStatusTracker.recordEvent(
                context = applicationContext,
                source = sourceLabel,
                sender = sender,
                statusText = "Analyzed: ${result.verdict.label} (${result.riskScore}/100)"
            )
            Log.d(TAG, "$sourceLabel analyzed ($sender): ${result.verdict.label} (${result.riskScore})")
            Result.success()
        } catch (e: TimeoutCancellationException) {
            handleFailure(
                source = source,
                sourceLabel = sourceLabel,
                sender = sender,
                messageBody = messageBody,
                timestamp = timestamp,
                errorMessage = "Timed out after 15s",
                canRetry = true,
                cause = e
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val retryable = isRetryableError(e)
            val msg = e.localizedMessage?.take(140)?.ifBlank { null }
                ?: e::class.java.simpleName
            handleFailure(
                source = source,
                sourceLabel = sourceLabel,
                sender = sender,
                messageBody = messageBody,
                timestamp = timestamp,
                errorMessage = msg,
                canRetry = retryable,
                cause = e
            )
        }
    }

    private suspend fun handleFailure(
        source: ThreatSource,
        sourceLabel: String,
        sender: String,
        messageBody: String,
        timestamp: Long,
        errorMessage: String,
        canRetry: Boolean,
        cause: Exception
    ): Result {
        val willRetry = canRetry && runAttemptCount < MAX_RETRY_ATTEMPTS
        val statusText = if (willRetry) {
            "Scan delayed — retrying / error: $errorMessage"
        } else {
            "Scan delayed — error: $errorMessage"
        }

        Log.e(TAG, "$sourceLabel scan failed ($sender, attempt ${runAttemptCount + 1}): $statusText", cause)

        CaptureStatusTracker.recordEvent(
            context = applicationContext,
            source = sourceLabel,
            sender = sender,
            statusText = statusText
        )

        if (willRetry) {
            return Result.retry()
        }

        // Persist a fallback log entry so failed scans are never silently dropped.
        try {
            val fallbackResult = ScamAnalysisResult(
                riskScore = 0,
                verdict = ScamVerdict.SAFE,
                scamCategory = "Scan Delayed",
                flaggedPhrases = emptyList(),
                explanationTelugu = "ఈ సందేశాన్ని పరిశీలించడంలో ఆలస్యం జరిగింది. అనుమానాస్పద లింక్‌లను క్లిక్ చేయకుండా జాగ్రత్తగా ఉండండి మరియు అవసరమైతే మాన్యువల్‌గా స్కాన్ చేయండి.",
                explanationEnglish = statusText
            )
            ThreatRepository.from(applicationContext).recordAnalysis(
                source = source,
                sender = sender,
                messageText = messageBody,
                result = fallbackResult,
                timestamp = timestamp
            )
        } catch (dbError: Exception) {
            Log.e(TAG, "Failed to save fallback log entry for $sender", dbError)
        }

        return Result.failure()
    }

    private fun isRetryableError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val msg = e.message.orEmpty().lowercase()
        if (e is ServerException && ("app check" in msg || "400" in msg || "401" in msg || "403" in msg)) {
            return false
        }
        return true
    }

    companion object {
        private const val TAG = "TrinetraScanWorker"
        const val KEY_SENDER = "sender"
        const val KEY_MESSAGE_BODY = "message_body"
        const val KEY_SOURCE_NAME = "source_name"
        const val KEY_SOURCE_LABEL = "source_label"
        const val KEY_TIMESTAMP = "timestamp"

        private const val MAX_RETRY_ATTEMPTS = 2
        private const val MAX_WORK_DATA_TEXT_LENGTH = 4_000
        private const val WORKER_ANALYSIS_TIMEOUT_MS = 15_000L
        private const val WORKER_PRIMARY_TIMEOUT_MS = 8_000L
        private const val WORKER_FALLBACK_TIMEOUT_MS = 6_500L

        fun enqueue(
            context: Context,
            source: ThreatSource,
            sourceLabel: String,
            sender: String,
            messageBody: String,
            timestamp: Long = System.currentTimeMillis()
        ) {
            val safeBody = messageBody.trim().take(MAX_WORK_DATA_TEXT_LENGTH)
            val safeSender = sender.trim().take(200).ifEmpty { "Unknown Sender" }
            val input = workDataOf(
                KEY_SENDER to safeSender,
                KEY_MESSAGE_BODY to safeBody,
                KEY_SOURCE_NAME to source.name,
                KEY_SOURCE_LABEL to sourceLabel.trim().ifEmpty { source.label },
                KEY_TIMESTAMP to timestamp
            )

            val request = OneTimeWorkRequestBuilder<ScamScanWorker>()
                .setInputData(input)
                .setBackoffCriteria(
                    BackoffPolicy.LINEAR,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .addTag("trinetra_scam_scan")
                .build()

            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
