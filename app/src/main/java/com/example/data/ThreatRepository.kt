package com.example.data

import android.content.Context
import com.example.ai.ScamAnalysisResult
import kotlinx.coroutines.flow.Flow

class ThreatRepository(private val dao: ThreatDao) {
    val allThreats: Flow<List<ThreatRecord>> = dao.getAllThreats()
    val totalScannedCount: Flow<Int> = dao.getTotalScannedCount()
    val blockedThreatsCount: Flow<Int> = dao.getBlockedThreatsCount()

    suspend fun recordAnalysis(
        source: ThreatSource,
        sender: String,
        messageText: String,
        result: ScamAnalysisResult
    ): Long {
        val record = ThreatRecord(
            source = source.name,
            sender = sender.trim().ifEmpty { "Unknown Sender" },
            messageText = messageText.trim(),
            riskScore = result.riskScore,
            verdict = result.verdict.label,
            scamCategory = result.scamCategory,
            flaggedPhrasesJson = ThreatRecord.encodePhrases(result.flaggedPhrases),
            explanationTelugu = result.explanationTelugu,
            explanationEnglish = result.explanationEnglish,
            timestamp = System.currentTimeMillis(),
            isDismissed = false
        )
        return dao.insertThreat(record)
    }

    suspend fun getById(id: Long): ThreatRecord? = dao.getThreatById(id)

    suspend fun markDismissed(id: Long) = dao.markDismissed(id)

    suspend fun deleteById(id: Long) = dao.deleteThreatById(id)

    suspend fun clearAll() = dao.clearAll()

    companion object {
        fun from(context: Context): ThreatRepository =
            ThreatRepository(TrinetraDatabase.getInstance(context).threatDao())
    }
}
