package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "journal_trades")
data class JournalTradeEntity(
    @PrimaryKey val id: String,
    val timeMs: Long,
    val symbol: String,
    val tf: String,
    val setup: String,
    val dir: String,
    val entry: Double,
    val sl: Double,
    val exitPrice: Double,
    val rResult: Double,
    val status: String,
    val emotion: String,
    val followed: Boolean,
    val notes: String,
    val src: String,
    val displayOrder: Int = 0
)

@Entity(tableName = "saved_views")
data class SavedViewEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val query: String,
    val setupFilter: String,
    val dirFilter: String,
    val statusFilter: String,
    val followFilter: String,
    val sortKey: String,
    val sortDir: Int
)
