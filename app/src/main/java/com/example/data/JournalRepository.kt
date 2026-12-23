package com.example.data

import com.example.engine.FormatUtils
import com.example.engine.MarketSymbol
import com.example.engine.Mulberry32
import kotlinx.coroutines.flow.Flow
import kotlin.math.floor

class JournalRepository(private val dao: JournalDao) {
    val trades: Flow<List<JournalTradeEntity>> = dao.observeAllTrades()
    val savedViews: Flow<List<SavedViewEntity>> = dao.observeSavedViews()

    suspend fun ensureSeeded(symbol: MarketSymbol) {
        if (dao.getTradeCount() == 0) {
            dao.insertTrades(generateSeedTrades(symbol))
        }
    }

    suspend fun reseedForSymbol(symbol: MarketSymbol) {
        dao.deleteSeedTrades()
        dao.insertTrades(generateSeedTrades(symbol))
    }

    suspend fun saveTrade(trade: JournalTradeEntity) {
        dao.insertTrade(trade)
    }

    suspend fun saveTrades(list: List<JournalTradeEntity>) {
        dao.insertTrades(list)
    }

    suspend fun deleteTrades(ids: List<String>) {
        if (ids.isNotEmpty()) dao.deleteTradesByIds(ids)
    }

    suspend fun markFollowed(ids: List<String>) {
        if (ids.isNotEmpty()) dao.markFollowedByIds(ids)
    }

    suspend fun saveView(view: SavedViewEntity) {
        dao.insertSavedView(view)
    }

    suspend fun deleteView(id: Int) {
        dao.deleteSavedView(id)
    }

    fun buildCsv(trades: List<JournalTradeEntity>): String {
        val sb = StringBuilder()
        sb.append("id,time,symbol,tf,setup,dir,entry,sl,exit,r,status,emotion,followed,notes\n")
        for (j in trades) {
            val safeNotes = j.notes.replace("\"", "\"\"")
            sb.append(
                listOf(
                    j.id,
                    FormatUtils.tsStr(j.timeMs),
                    j.symbol,
                    j.tf,
                    j.setup,
                    j.dir,
                    FormatUtils.num(j.entry),
                    FormatUtils.num(j.sl),
                    FormatUtils.num(j.exitPrice),
                    FormatUtils.num(j.rResult),
                    j.status,
                    j.emotion,
                    if (j.followed) "1" else "0",
                    "\"$safeNotes\""
                ).joinToString(",")
            )
            sb.append("\n")
        }
        return sb.toString()
    }

    companion object {
        fun generateSeedTrades(symbol: MarketSymbol): List<JournalTradeEntity> {
            val rnd = Mulberry32(99)
            val setups = listOf("OCS", "SW", "EXT", "RE")
            val emotions = listOf("Tenang", "FOMO", "Ragu", "Balas Dendam")
            val tfs = listOf("M1", "M5", "M15", "H1")
            val list = mutableListOf<JournalTradeEntity>()
            var t = FormatUtils.START_UTC_MS - 20L * 86_400_000L
            for (i in 0 until 26) {
                t += floor(rnd.nextDouble() * 3.0).toLong() * 3_600_000L + 1_800_000L
                val dir = if (rnd.nextDouble() < 0.5) "BUY" else "SELL"
                val setup = setups[floor(rnd.nextDouble() * 4.0).toInt().coerceIn(0, 3)]
                val entry = symbol.basePrice * (1.0 + (rnd.nextDouble() - 0.5) * 0.02)
                val risk = entry * 0.004 * (0.5 + rnd.nextDouble())
                val sl = if (dir == "BUY") entry - risk else entry + risk
                val win = rnd.nextDouble() < 0.46
                val r = if (win) {
                    1.2 + floor(rnd.nextDouble() * 3.0) * 0.8
                } else {
                    -(0.6 + rnd.nextDouble() * 0.5)
                }
                val exit = if (dir == "BUY") entry + r * risk else entry - r * risk
                val followed = rnd.nextDouble() < 0.7
                val tf = tfs[floor(rnd.nextDouble() * 4.0).toInt().coerceIn(0, 3)]
                val emo = emotions[floor(rnd.nextDouble() * 4.0).toInt().coerceIn(0, 3)]
                list.add(
                    JournalTradeEntity(
                        id = "J${1000 + i}",
                        timeMs = t,
                        symbol = symbol.code,
                        tf = tf,
                        setup = setup,
                        dir = dir,
                        entry = entry,
                        sl = sl,
                        exitPrice = exit,
                        rResult = r,
                        status = if (win) "WIN" else "LOSS",
                        emotion = emo,
                        followed = followed,
                        notes = if (win) "Setup bersih, ikut gate." else "Entry terlalu cepat / abaikan gate.",
                        src = "seed",
                        displayOrder = 100 + i
                    )
                )
            }
            return list
        }
    }
}
