package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ThreatDao {
    @Query("SELECT * FROM threat_records ORDER BY timestamp DESC")
    fun getAllThreats(): Flow<List<ThreatRecord>>

    @Query("SELECT * FROM threat_records ORDER BY timestamp DESC")
    suspend fun getAllThreatsSnapshot(): List<ThreatRecord>

    @Query(
        "SELECT COUNT(*) FROM threat_records WHERE source = :source AND sender = :sender AND messageText = :messageText AND timestamp = :timestamp"
    )
    suspend fun countMatching(
        source: String,
        sender: String,
        messageText: String,
        timestamp: Long
    ): Int

    @Query("SELECT COUNT(*) FROM threat_records")
    fun getTotalScannedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM threat_records WHERE verdict != 'Safe'")
    fun getBlockedThreatsCount(): Flow<Int>

    @Query("SELECT * FROM threat_records WHERE id = :id LIMIT 1")
    suspend fun getThreatById(id: Long): ThreatRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThreat(record: ThreatRecord): Long

    @Query("UPDATE threat_records SET isDismissed = 1 WHERE id = :id")
    suspend fun markDismissed(id: Long)

    @Query("DELETE FROM threat_records WHERE id = :id")
    suspend fun deleteThreatById(id: Long)

    @Query("DELETE FROM threat_records")
    suspend fun clearAll()
}
