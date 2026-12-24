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
        result: ScamAnalysisResult,
        timestamp: Long = System.currentTimeMillis()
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
            timestamp = timestamp,
            isDismissed = false
        )
        return dao.insertThreat(record)
    }

    suspend fun getById(id: Long): ThreatRecord? = dao.getThreatById(id)

    suspend fun getAllSnapshot(): List<ThreatRecord> = dao.getAllThreatsSnapshot()

    suspend fun insertIfMissingFromCloud(record: ThreatRecord): Boolean {
        val existing = dao.countMatching(
            source = record.source,
            sender = record.sender,
            messageText = record.messageText,
            timestamp = record.timestamp
        )
        if (existing > 0) return false
        dao.insertThreat(record.copy(id = 0L))
        return true
    }

    suspend fun markDismissed(id: Long) = dao.markDismissed(id)

    suspend fun deleteById(id: Long) = dao.deleteThreatById(id)

    suspend fun clearAll() = dao.clearAll()

    companion object {
        fun from(context: Context): ThreatRepository =
            ThreatRepository(TrinetraDatabase.getInstance(context).threatDao())
    }
}
