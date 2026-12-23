package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [JournalTradeEntity::class, SavedViewEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CockpitDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        @Volatile
        private var instance: CockpitDatabase? = null

        fun getInstance(context: Context): CockpitDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CockpitDatabase::class.java,
                    "bbma_cockpit.db"
                ).build().also { instance = it }
            }
        }
    }
}
