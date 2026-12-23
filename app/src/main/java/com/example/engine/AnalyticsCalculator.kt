package com.example.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

object AnalyticsCalculator {
    fun closedTrades(trades: List<JournalTrade>): List<JournalTrade> {
        return trades.filter { !it.status.equals("OPEN", ignoreCase = true) && it.rResult.isFinite() }
    }

    fun compute(trades: List<JournalTrade>): AnalyticsSummary {
        val cl = closedTrades(trades)
        val wins = cl.filter { it.rResult > 0.0 }
        val losses = cl.filter { it.rResult <= 0.0 }

        val wr = if (cl.isNotEmpty()) wins.size.toDouble() / cl.size else 0.0
        val aw = if (wins.isNotEmpty()) wins.sumOf { it.rResult } / wins.size else 0.0
        val al = if (losses.isNotEmpty()) abs(losses.sumOf { it.rResult } / losses.size) else 0.0
        val exp = wr * aw - (1.0 - wr) * al
        val gp = wins.sumOf { it.rResult }
        val gl = abs(losses.sumOf { it.rResult })
        val pf = when {
            gl > 0.0 -> gp / gl
            gp > 0.0 -> 99.0
            else -> 0.0
        }
        val be = if (aw + al > 0.0) al / (aw + al) else 0.0

        val seq = cl.sortedBy { it.timeMs }
        var cum = 0.0
        var peak = 0.0
        var mdd = 0.0
        val pts = mutableListOf(0.0)
        val labels = mutableListOf("Start")
        for (j in seq) {
            cum += j.rResult
            peak = max(peak, cum)
            mdd = max(mdd, peak - cum)
            pts.add(cum)
            labels.add(FormatUtils.tsStr(j.timeMs))
        }

        val bySetup = cl.groupBy { it.setup }.entries.map { (k, v) ->
            val w = v.count { it.rResult > 0.0 }
            val e = v.sumOf { it.rResult } / v.size
            BreakdownRow(k, v.size, w.toDouble() / v.size * 100.0, e)
        }.sortedByDescending { it.count }

        val byEmotion = cl.groupBy { it.emotion }.entries.map { (k, v) ->
            val w = v.count { it.rResult > 0.0 }
            val e = v.sumOf { it.rResult } / v.size
            BreakdownRow(k, v.size, w.toDouble() / v.size * 100.0, e)
        }.sortedByDescending { it.count }

        val byDiscipline = listOf(
            "Ikut" to cl.filter { it.followed },
            "Langgar" to cl.filter { !it.followed }
        ).map { (k, v) ->
            if (v.isEmpty()) BreakdownRow(k, 0, 0.0, 0.0)
            else {
                val w = v.count { it.rResult > 0.0 }
                val e = v.sumOf { it.rResult } / v.size
                BreakdownRow(k, v.size, w.toDouble() / v.size * 100.0, e)
            }
        }

        return AnalyticsSummary(
            totalClosed = cl.size,
            winRate = wr * 100.0,
            breakevenRate = be * 100.0,
            expectancyR = exp,
            profitFactor = pf,
            maxDrawdownR = mdd,
            avgWinR = aw,
            avgLossR = al,
            equityPoints = pts,
            equityLabels = labels,
            bySetup = bySetup,
            byEmotion = byEmotion,
            byDiscipline = byDiscipline
        )
    }

    fun runMonteCarlo(trades: List<JournalTrade>, runs: Int = 1000, tradesPerRun: Int = 100): MonteCarloResult? {
        val cl = closedTrades(trades)
        if (cl.size < 20) return null
        val rs = cl.map { it.rResult }.toDoubleArray()
        val rnd = Mulberry32(7)
        val finals = DoubleArray(runs)
        var dd20Count = 0
        for (k in 0 until runs) {
            var cum = 0.0
            var peak = 0.0
            var mdd = 0.0
            for (i in 0 until tradesPerRun) {
                val idx = floor(rnd.nextDouble() * rs.size).toInt().coerceIn(0, rs.size - 1)
                cum += rs[idx]
                if (cum > peak) peak = cum
                val dd = peak - cum
                if (dd > mdd) mdd = dd
            }
            finals[k] = cum
            if (mdd >= 20.0) dd20Count++
        }
        finals.sort()
        fun pct(q: Double): Double = finals[floor(q * (runs - 1)).toInt().coerceIn(0, runs - 1)]
        return MonteCarloResult(
            medianR = pct(0.5),
            p5R = pct(0.05),
            p95R = pct(0.95),
            probDd20Pct = dd20Count.toDouble() / runs * 100.0,
            sampleSize = cl.size
        )
    }

    fun generateSeedTrades(symbol: MarketSymbol): List<JournalTrade> {
        val rnd = Mulberry32(99)
        val setups = listOf("OCS", "SW", "EXT", "RE")
        val emotions = listOf("Tenang", "FOMO", "Ragu", "Balas Dendam")
        val tfs = listOf("M1", "M5", "M15", "H1")
        val list = mutableListOf<JournalTrade>()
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
                JournalTrade(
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

    fun buildCsv(trades: List<JournalTrade>): String {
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
}
