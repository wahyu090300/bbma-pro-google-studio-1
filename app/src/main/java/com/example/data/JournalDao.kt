package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_trades ORDER BY displayOrder ASC, timeMs DESC")
    fun observeAllTrades(): Flow<List<JournalTradeEntity>>

    @Query("SELECT COUNT(*) FROM journal_trades")
    suspend fun getTradeCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrade(trade: JournalTradeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrades(trades: List<JournalTradeEntity>)

    @Update
    suspend fun updateTrade(trade: JournalTradeEntity)

    @Query("DELETE FROM journal_trades WHERE id IN (:ids)")
    suspend fun deleteTradesByIds(ids: List<String>)

    @Query("DELETE FROM journal_trades WHERE src = 'seed'")
    suspend fun deleteSeedTrades()

    @Query("UPDATE journal_trades SET followed = 1 WHERE id IN (:ids)")
    suspend fun markFollowedByIds(ids: List<String>)

    @Query("SELECT * FROM saved_views ORDER BY id DESC")
    fun observeSavedViews(): Flow<List<SavedViewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedView(view: SavedViewEntity)

    @Query("DELETE FROM saved_views WHERE id = :id")
    suspend fun deleteSavedView(id: Int)
}
