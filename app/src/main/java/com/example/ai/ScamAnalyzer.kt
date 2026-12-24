package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

object ScamAnalyzer {
    private const val TAG = "ScamAnalyzer"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
    )

    private val SYSTEM_PROMPT = """
        You are Trinetra AI, a cybersecurity scam analyst specializing in Indian SMS and WhatsApp fraud targeting Telugu speakers.
        You fluently understand:
        - Telugu script (తెలుగు)
        - Tenglish (Telugu written in English letters, e.g., "mee account block avutundi", "urgent ga kyc update cheyandi", "current bill kattakapote line cut chestam")
        - Code-mixed Telugu/English messages.

        Classify incoming messages accurately into:
        - "Safe" (risk_score 0-29): Legitimate bank transaction alerts without suspicious links, official OTPs reminding not to share, normal personal/work messages, delivery updates from verified flows.
        - "Suspicious" (risk_score 30-69): Unverified offers, pushy sales, vague links, unknown numbers asking for callbacks or small tasks, mild urgency without confirmed fraud indicators.
        - "High Risk Scam" (risk_score 70-100): Phishing links, APK files (wedding card/traffic challan/bank APK), UPI/Bank KYC threats, electricity disconnection threats (APSPDCL/APEPDCL/TSSPDCL/TSNPDCL), "Digital Arrest" / CBI / Police / Customs / FedEx parcel threats, part-time YouTube/Telegram job scams, lottery/KBC prizes, fake loan apps, or asking for OTP/PIN/CVV/AnyDesk/TeamViewer.

        Rules:
        1. scam_category must be concise, such as "UPI / Bank KYC", "Electricity Scam", "Job Scam", "Digital Arrest", "Lottery/APK", "Phishing Link", "Loan Scam", "Suspicious Offer", or "Safe".
        2. flagged_phrases must contain the EXACT short substrings (Telugu, Tenglish, or English words/URLs) copied verbatim from the message that triggered suspicion. Return an empty list if Safe.
        3. explanation_telugu must be a calm, reassuring, easy-to-understand 2-sentence explanation written in natural Telugu script (తెలుగు). Never sound robotic or alarming; clearly tell the user what to do (e.g., ignore/delete, never share OTP or click link, call 1930 if money was lost).
        4. explanation_english must be a clear, reassuring 2-sentence explanation in plain English matching the Telugu advice.
    """.trimIndent()

    private val scamSchema = Schema.obj(
        properties = mapOf(
            "risk_score" to Schema.integer(description = "Scam risk score from 0 (completely safe) to 100 (definite scam)"),
            "verdict" to Schema.enumeration(
                values = listOf("Safe", "Suspicious", "High Risk Scam"),
                description = "Overall classification verdict"
            ),
            "scam_category" to Schema.string(description = "Short category name such as UPI / Bank KYC, Electricity Scam, Job Scam, Digital Arrest, Lottery/APK, or Safe"),
            "flagged_phrases" to Schema.array(
                items = Schema.string(),
                description = "Exact verbatim Telugu, Tenglish, or English trigger words/links from the message"
            ),
            "explanation_telugu" to Schema.string(description = "Clear, reassuring 2-sentence explanation in natural Telugu script"),
            "explanation_english" to Schema.string(description = "Clear, reassuring 2-sentence explanation in plain English"),
            "extracted_text" to Schema.string(description = "Verbatim Telugu, Tenglish, or English text read from a screenshot or photo")
        ),
        optionalProperties = listOf("extracted_text")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scamSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content { text(SYSTEM_PROMPT) }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallbackModel) }
    }

    suspend fun analyze(
        sender: String,
        messageText: String,
        sourceLabel: String,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS
    ): ScamAnalysisResult {
        val cleanSender = sender.trim().ifEmpty { "Unknown Sender" }
        val cleanBody = messageText.trim()
        val prompt = """
            Analyze this incoming $sourceLabel message for Telugu/Tenglish/English scam indicators.
            Sender: $cleanSender
            Message:
            $cleanBody
        """.trimIndent()

        val jsonString = runWithFallback(
            primaryTimeoutMs = primaryTimeoutMs,
            fallbackTimeoutMs = fallbackTimeoutMs
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty analysis response.")
        }

        return parseAnalysisJson(jsonString)
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        sourceLabel: String
    ): ScamAnalysisResult {
        val scaledBitmap = ImageUtils.scaleDownBitmap(bitmap)
        val prompt = content {
            image(scaledBitmap)
            text(
                """
                This image is a $sourceLabel of a potentially suspicious SMS, WhatsApp chat, notice, bill, or link.
                First, transcribe ALL visible Telugu (తెలుగు), Tenglish, and English text verbatim into the "extracted_text" JSON field.
                If the image contains a sender name or phone number at the top, include it in "extracted_text".
                Then analyze that extracted text (and any visual cues like fake logos, urgent red banners, QR codes, or APK download prompts) using the exact same scam rules and return the structured JSON.
                """.trimIndent()
            )
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty image analysis response.")
        }

        return parseAnalysisJson(jsonString)
    }

    private fun parseAnalysisJson(jsonString: String): ScamAnalysisResult {
        val json = JSONObject(jsonString)
        val rawScore = json.optInt("risk_score", 0).coerceIn(0, 100)
        val rawVerdict = json.optString("verdict", "Safe")
        val verdict = when {
            rawVerdict.isNotBlank() -> ScamVerdict.fromLabel(rawVerdict)
            rawScore >= 70 -> ScamVerdict.HIGH_RISK
            rawScore >= 30 -> ScamVerdict.SUSPICIOUS
            else -> ScamVerdict.SAFE
        }
        val category = json.optString("scam_category", if (verdict == ScamVerdict.SAFE) "Safe" else "Scam Alert")
            .ifBlank { if (verdict == ScamVerdict.SAFE) "Safe" else "Scam Alert" }

        val phrasesList = mutableListOf<String>()
        val phrasesArray = json.optJSONArray("flagged_phrases")
        if (phrasesArray != null) {
            for (i in 0 until phrasesArray.length()) {
                val phrase = phrasesArray.optString(i).trim()
                if (phrase.isNotEmpty()) {
                    phrasesList.add(phrase)
                }
            }
        }

        val explanationTe = json.optString("explanation_telugu").trim()
        val explanationEn = json.optString("explanation_english").trim()
        val extractedText = json.optString("extracted_text").trim()

        return ScamAnalysisResult(
            riskScore = rawScore,
            verdict = verdict,
            scamCategory = category,
            flaggedPhrases = phrasesList,
            explanationTelugu = explanationTe,
            explanationEnglish = explanationEn,
            extractedText = extractedText
        )
    }
}
