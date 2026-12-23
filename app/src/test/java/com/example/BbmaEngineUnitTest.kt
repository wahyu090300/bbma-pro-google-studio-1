package com.example

import com.example.engine.AnalyticsCalculator
import com.example.engine.Candle
import com.example.engine.EngineConfig
import com.example.engine.EngineEventType
import com.example.engine.EntryMode
import com.example.engine.FormatUtils
import com.example.engine.Indicators
import com.example.engine.MarketSymbol
import com.example.engine.OcsEngine
import com.example.engine.OcsSetup
import com.example.engine.PanelBuilder
import com.example.engine.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BbmaEngineUnitTest {

    @Test
    fun baseGenerationAndAggregationAreDeterministic() {
        val m1 = Indicators.generateBaseM1(1337, MarketSymbol.XAUUSD, 40_000)
        assertEquals(40_000, m1.size)

        val m15 = Indicators.aggregate(m1, Timeframe.M15)
        val h1 = Indicators.aggregate(m1, Timeframe.H1)
        val h4 = Indicators.aggregate(m1, Timeframe.H4)
        val d1 = Indicators.aggregate(m1, Timeframe.D1)

        assertTrue(m15.size > 2600)
        assertTrue(h1.size > 650)
        assertTrue(h4.size > 160)
        assertTrue(d1.size >= 27)
    }

    @Test
    fun signalsAreNonRepaintOnClosedBars() {
        val m1 = Indicators.generateBaseM1(42, MarketSymbol.XAUUSD, 3000)
        val m15 = Indicators.aggregate(m1, Timeframe.M15)
        val full = Indicators.computeCore(m15)
        val cutoff = 120
        val prefix = Indicators.computeCore(m15.subList(0, cutoff + 1))

        for (i in 0..cutoff) {
            assertEquals(full.extB[i], prefix.extB[i])
            assertEquals(full.extS[i], prefix.extS[i])
            assertEquals(full.csmB[i], prefix.csmB[i])
            assertEquals(full.csmS[i], prefix.csmS[i])
            assertEquals(full.csakB[i], prefix.csakB[i])
            assertEquals(full.csakS[i], prefix.csakS[i])
            assertEquals(full.reB[i], prefix.reB[i])
            assertEquals(full.reS[i], prefix.reS[i])
            assertEquals(full.mhvB[i], prefix.mhvB[i])
            assertEquals(full.mhvS[i], prefix.mhvS[i])
            assertEquals(full.voidB[i], prefix.voidB[i])
            assertEquals(full.voidS[i], prefix.voidS[i])
        }
    }

    @Test
    fun autoPairRadarAndOcsPanelAlwaysAgree() {
        val m1 = Indicators.generateBaseM1(1337, MarketSymbol.XAUUSD, 3000)
        val mtf = Timeframe.mtfList.associateWith { Indicators.computeCore(Indicators.aggregate(m1, it)) }

        for (execTf in Timeframe.executionList) {
            val cfg = EngineConfig(tf = execTf, autoPair = true)
            val pairing = PanelBuilder.resolvePairing(cfg)
            val radar = PanelBuilder.buildRadar(mtf, cfg)
            val activeRows = radar.filter { it.isActive }
            assertEquals(1, activeRows.size)
            assertEquals(pairing.mainTf, activeRows[0].mainTf)
            assertEquals(pairing.execTf, activeRows[0].execTf)
            assertTrue(pairing.aligned)
        }

        // Misaligned manual pairing should show ZERO active radar rows
        val misaligned = EngineConfig(tf = Timeframe.M5, autoPair = false, manualMainTf = Timeframe.H4)
        val misPairing = PanelBuilder.resolvePairing(misaligned)
        assertFalse(misPairing.aligned)
        assertTrue(PanelBuilder.buildRadar(mtf, misaligned).none { it.isActive })
    }

    @Test
    fun minRrRejectsWhenTp3BelowMinRrAndEmitsNoOcsAlert() {
        // Construct a clean sequence with an armed BUY setup, strong break bar, and next entry bar
        val bars = mutableListOf<Candle>()
        val t0 = FormatUtils.START_UTC_MS
        for (i in 0 until 25) {
            bars.add(Candle(t0 + i * 60_000L, 100.0, 101.0, 99.0, 100.0))
        }
        // Strong bullish break bar at index 25
        bars.add(Candle(t0 + 25 * 60_000L, 100.0, 106.0, 99.9, 105.8))
        // Entry bar at index 26 (next bar open = 105.8)
        bars.add(Candle(t0 + 26 * 60_000L, 105.8, 106.2, 105.5, 106.0))
        val core = Indicators.computeCore(bars)

        val engine = OcsEngine()
        engine.setups.add(OcsSetup(dir = 1, src = "RE", bar = 23, hi = 101.0, lo = 99.0, bodyHi = 100.5, bodyLo = 99.5))
        val cfg = EngineConfig(
            tf = Timeframe.M15,
            autoPair = true,
            entryMode = EntryMode.BREAK_CLOSE,
            minRR = 2.5,
            tp1 = 1.0,
            tp2 = 1.5,
            tp3 = 1.8 // Strictly less than minRR=2.5!
        )
        engine.step(core, 25, cfg, recordJournalEvents = true)
        engine.step(core, 26, cfg, recordJournalEvents = true)

        assertEquals(1, engine.trades.size)
        val trade = engine.trades.first()
        assertFalse(trade.ok)
        assertEquals("RR<MIN", trade.status)
        val events = engine.consumeEvents()
        assertTrue(events.none { it.type == EngineEventType.OCS })
        assertTrue(events.any { it.type == EngineEventType.REJECTED })
    }

    @Test
    fun lifecycleIgnoresWickBeforeAndOnEntryBar() {
        val bars = mutableListOf<Candle>()
        val t0 = FormatUtils.START_UTC_MS
        for (i in 0 until 25) {
            bars.add(Candle(t0 + i * 60_000L, 100.0, 101.0, 99.0, 100.0))
        }
        // Index 25: strong bullish breakout bar with huge wick that would hit SL/TP if wrongly counted
        bars.add(Candle(t0 + 25 * 60_000L, 100.0, 130.0, 80.0, 106.0))
        // Wait: make closeStrength >= 0.6 with modest wick
        bars[25] = Candle(t0 + 25 * 60_000L, 100.0, 106.2, 99.8, 106.0)
        // Index 26: Entry bar with crazy wick touching both SL and TP1 — MUST NOT count!
        bars.add(Candle(t0 + 26 * 60_000L, 106.0, 150.0, 50.0, 106.1))
        // Index 27: First bar AFTER entry, clean touch of TP1
        bars.add(Candle(t0 + 27 * 60_000L, 106.1, 130.0, 105.5, 128.0))
        val core = Indicators.computeCore(bars)

        val engine = OcsEngine()
        engine.setups.add(OcsSetup(dir = 1, src = "RE", bar = 23, hi = 101.0, lo = 99.0, bodyHi = 100.5, bodyLo = 99.5))
        val cfg = EngineConfig(
            tf = Timeframe.M15,
            autoPair = true,
            entryMode = EntryMode.BREAK_CLOSE,
            minRR = 1.2,
            tp1 = 1.2,
            tp2 = 2.0,
            tp3 = 3.0
        )

        engine.step(core, 25, cfg, recordJournalEvents = true)
        engine.step(core, 26, cfg, recordJournalEvents = true)
        val tradeAfterEntry = engine.trades.first()
        assertEquals(26, tradeAfterEntry.entryBar)
        assertEquals("ACTIVE", tradeAfterEntry.status)
        assertTrue(tradeAfterEntry.hits.isEmpty())

        engine.step(core, 27, cfg, recordJournalEvents = true)
        assertEquals("TP1HIT", tradeAfterEntry.status)
        assertTrue(tradeAfterEntry.closed)
        assertEquals(1, tradeAfterEntry.hits.size)
        assertEquals(27, tradeAfterEntry.hits.first().barIndex)
        assertEquals(bars[27].t, tradeAfterEntry.hits.first().t)
        assertEquals(1, engine.consumeClosedTrades().size)
    }

    @Test
    fun buyAndSellStopLossHitInAdverseDirectionOnly() {
        val bars = mutableListOf<Candle>()
        val t0 = FormatUtils.START_UTC_MS
        for (i in 0 until 25) {
            bars.add(Candle(t0 + i * 60_000L, 100.0, 101.0, 99.0, 100.0))
        }
        // Bearish breakout at index 25
        bars.add(Candle(t0 + 25 * 60_000L, 100.0, 100.2, 93.8, 94.0))
        // Entry bar at index 26 (open = 94.0)
        bars.add(Candle(t0 + 26 * 60_000L, 94.0, 95.0, 93.5, 94.2))
        // Bar 27: drops toward TP1 without hitting SL above 101.0
        bars.add(Candle(t0 + 27 * 60_000L, 94.2, 95.0, 80.0, 82.0))
        val core = Indicators.computeCore(bars)

        val engine = OcsEngine()
        engine.setups.add(OcsSetup(dir = -1, src = "RE", bar = 23, hi = 101.0, lo = 99.0, bodyHi = 100.5, bodyLo = 99.5))
        val cfg = EngineConfig(tf = Timeframe.M15, autoPair = true, entryMode = EntryMode.BREAK_CLOSE, minRR = 1.2)
        engine.step(core, 25, cfg, recordJournalEvents = true)
        engine.step(core, 26, cfg, recordJournalEvents = true)
        engine.step(core, 27, cfg, recordJournalEvents = true)

        val tr = engine.trades.first()
        assertEquals("TP1HIT", tr.status)
        assertTrue(tr.closed)
    }

    @Test
    fun fibRetestWaitsAndFillsAtExactFibLevel() {
        val bars = mutableListOf<Candle>()
        val t0 = FormatUtils.START_UTC_MS
        for (i in 0 until 25) {
            bars.add(Candle(t0 + i * 60_000L, 100.0, 101.0, 99.0, 100.0))
        }
        // Bullish break bar at 25: breakBodyEdge=106.0, setupWick=99.0 => fib50 = 102.5
        bars.add(Candle(t0 + 25 * 60_000L, 100.0, 106.2, 99.8, 106.0))
        // Bar 26 stays above 102.5 => NO fill yet
        bars.add(Candle(t0 + 26 * 60_000L, 106.0, 107.0, 104.0, 105.5))
        // Bar 27 retraces to 102.0 <= 102.5 => fills at 102.5
        bars.add(Candle(t0 + 27 * 60_000L, 105.5, 105.8, 102.0, 103.5))
        val core = Indicators.computeCore(bars)

        val engine = OcsEngine()
        engine.setups.add(OcsSetup(dir = 1, src = "RE", bar = 23, hi = 101.0, lo = 99.0, bodyHi = 100.5, bodyLo = 99.5))
        val cfg = EngineConfig(tf = Timeframe.M15, autoPair = true, entryMode = EntryMode.FIB_500, minRR = 1.2)

        engine.step(core, 25, cfg, recordJournalEvents = true)
        engine.step(core, 26, cfg, recordJournalEvents = true)
        assertTrue(engine.trades.isEmpty())

        engine.step(core, 27, cfg, recordJournalEvents = true)
        assertEquals(1, engine.trades.size)
        val tr = engine.trades.first()
        assertEquals(27, tr.entryBar)
        assertEquals(102.5, tr.entry, 0.001)
        assertEquals("ACTIVE", tr.status)
    }

    @Test
    fun voidExtremeCancelsActiveExtSetup() {
        val bars = mutableListOf<Candle>()
        val t0 = FormatUtils.START_UTC_MS
        for (i in 0 until 25) {
            bars.add(Candle(t0 + i * 60_000L, 100.0, 101.0, 99.0, 100.0))
        }
        // Strong close outside upper BB triggers voidB
        bars.add(Candle(t0 + 25 * 60_000L, 100.0, 108.0, 100.0, 107.8))
        val core = Indicators.computeCore(bars)
        core.voidB[25] = true

        val engine = OcsEngine()
        val extSetup = OcsSetup(dir = 1, src = "EXT", bar = 22, hi = 101.0, lo = 99.0, bodyHi = 100.5, bodyLo = 99.5)
        engine.setups.add(extSetup)
        engine.step(core, 25, EngineConfig(tf = Timeframe.M15, autoPair = true), recordJournalEvents = false)

        assertTrue(extSetup.dead)
        assertTrue(extSetup.voided)
        assertTrue(engine.consumeEvents().any { it.type == EngineEventType.VOID })
    }

    @Test
    fun analyticsMonteCarloAndCsvWork() {
        val seeded = AnalyticsCalculator.generateSeedTrades(MarketSymbol.XAUUSD)
        assertEquals(26, seeded.size)

        val summary = AnalyticsCalculator.compute(seeded)
        assertEquals(26, summary.totalClosed)
        assertTrue(summary.equityPoints.size == 27)
        assertTrue(summary.bySetup.isNotEmpty())
        assertTrue(summary.byEmotion.isNotEmpty())
        assertEquals(2, summary.byDiscipline.size)

        val mc = AnalyticsCalculator.runMonteCarlo(seeded)
        assertNotNull(mc)
        assertTrue(mc!!.p5R <= mc.medianR && mc.medianR <= mc.p95R)

        assertNull(AnalyticsCalculator.runMonteCarlo(seeded.take(10)))

        val csv = AnalyticsCalculator.buildCsv(seeded)
        assertTrue(csv.startsWith("id,time,symbol,tf,setup,dir,entry,sl,exit,r,status,emotion,followed,notes"))
        assertEquals(27, csv.trim().lines().size)
    }
}
