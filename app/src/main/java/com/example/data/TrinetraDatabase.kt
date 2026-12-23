package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ThreatRecord::class], version = 1, exportSchema = false)
abstract class TrinetraDatabase : RoomDatabase() {
    abstract fun threatDao(): ThreatDao

    companion object {
        @Volatile
        private var INSTANCE: TrinetraDatabase? = null

        fun getInstance(context: Context): TrinetraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrinetraDatabase::class.java,
                    "trinetra_threats.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
