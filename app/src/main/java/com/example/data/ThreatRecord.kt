package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ai.ScamVerdict
import org.json.JSONArray

enum class ThreatSource(val label: String) {
    SMS("SMS"),
    WHATSAPP("WhatsApp"),
    MANUAL("Manual Scan"),
    SCREENSHOT("Screenshot"),
    CAMERA("Photo Scan");

    companion object {
        fun fromName(raw: String): ThreatSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

@Entity(tableName = "threat_records")
data class ThreatRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val source: String,
    val sender: String,
    val messageText: String,
    val riskScore: Int,
    val verdict: String,
    val scamCategory: String,
    val flaggedPhrasesJson: String,
    val explanationTelugu: String,
    val explanationEnglish: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isDismissed: Boolean = false
) {
    val threatSource: ThreatSource
        get() = ThreatSource.fromName(source)

    val scamVerdict: ScamVerdict
        get() = ScamVerdict.fromLabel(verdict)

    val flaggedPhrases: List<String>
        get() = try {
            val array = JSONArray(flaggedPhrasesJson)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }

    companion object {
        fun encodePhrases(phrases: List<String>): String {
            val array = JSONArray()
            phrases.forEach { array.put(it) }
            return array.toString()
        }
    }
}
