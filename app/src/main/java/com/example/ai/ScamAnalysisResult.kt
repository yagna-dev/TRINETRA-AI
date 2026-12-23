package com.example.ai

enum class ScamVerdict(val label: String) {
    SAFE("Safe"),
    SUSPICIOUS("Suspicious"),
    HIGH_RISK("High Risk Scam");

    companion object {
        fun fromLabel(raw: String): ScamVerdict = when {
            raw.contains("high", ignoreCase = true) || raw.contains("scam", ignoreCase = true) -> HIGH_RISK
            raw.contains("suspicious", ignoreCase = true) -> SUSPICIOUS
            else -> SAFE
        }
    }
}

data class ScamAnalysisResult(
    val riskScore: Int,
    val verdict: ScamVerdict,
    val scamCategory: String,
    val flaggedPhrases: List<String>,
    val explanationTelugu: String,
    val explanationEnglish: String,
    val extractedText: String = ""
)
