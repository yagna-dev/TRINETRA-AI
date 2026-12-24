package com.example.data.cloud

import androidx.annotation.Keep
import com.example.data.GuardianConfig
import com.example.data.ThreatRecord
import com.example.data.ThreatSource
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val shieldActive: Boolean = true,
    val welcomeEmailSent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudGuardianSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val enabled: Boolean = false,
    val userName: String = "",
    val phoneDigits10: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalConfig(): GuardianConfig = GuardianConfig(
        enabled = enabled,
        userName = userName,
        phoneDigits10 = phoneDigits10.filter { it.isDigit() }.take(10)
    )
}

@Keep
@IgnoreExtraProperties
data class CloudThreatRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val source: String = ThreatSource.MANUAL.name,
    val sender: String = "",
    val messageText: String = "",
    val riskScore: Long = 0L,
    val verdict: String = "Safe",
    val scamCategory: String = "Safe",
    val flaggedPhrases: List<String> = emptyList(),
    val explanationTelugu: String = "",
    val explanationEnglish: String = "",
    val dismissed: Boolean = false,
    val occurredAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalThreatRecord(): ThreatRecord = ThreatRecord(
        id = 0L,
        source = ThreatSource.fromName(source).name,
        sender = sender,
        messageText = messageText,
        riskScore = riskScore.toInt().coerceIn(0, 100),
        verdict = verdict,
        scamCategory = scamCategory,
        flaggedPhrasesJson = ThreatRecord.encodePhrases(flaggedPhrases),
        explanationTelugu = explanationTelugu,
        explanationEnglish = explanationEnglish,
        timestamp = if (occurredAt > 0L) occurredAt else (createdAt?.toDate()?.time ?: System.currentTimeMillis()),
        isDismissed = dismissed
    )
}

fun computeThreatDocId(record: ThreatRecord): String {
    val raw = "${record.source}|${record.sender.trim()}|${record.messageText.trim()}|${record.timestamp}"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    val hex = digest.take(16).joinToString("") { "%02x".format(it) }
    return "t_$hex"
}
