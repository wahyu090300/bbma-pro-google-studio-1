package com.example.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class OcsEngine {
    val setups: MutableList<OcsSetup> = mutableListOf()
    val trades: MutableList<OcsTrade> = mutableListOf()
    val life: MutableList<OcsTrade> = mutableListOf()
    val events: MutableList<EngineEvent> = mutableListOf()
    val newlyClosed: MutableList<ClosedEngineTradeInfo> = mutableListOf()

    private var lastBuy = -99
    private var lastSell = -99
    private var seq = 100
    private var pending: PendingOrder? = null

    fun reset() {
        setups.clear()
        trades.clear()
        life.clear()
        events.clear()
        newlyClosed.clear()
        lastBuy = -99
        lastSell = -99
        seq = 100
        pending = null
    }

    fun computeFib(dir: Int, breakBodyEdge: Double, setupWick: Double): FibLevels {
        val f0 = breakBodyEdge
        val f100 = setupWick
        return FibLevels(
            fib0 = f0,
            fib382 = f0 + (f100 - f0) * 0.382,
            fib50 = f0 + (f100 - f0) * 0.500,
            fib618 = f0 + (f100 - f0) * 0.618,
            fib100 = f100
        )
    }

    private fun finalizeTrade(
        pend: PendingOrder,
        entryPrice: Double,
        entryBar: Int,
        entryTime: Long,
        config: EngineConfig
    ) {
        val risk = abs(entryPrice - pend.sl)
        val tp1 = entryPrice + pend.dir * risk * max(config.tp1, config.minRR)
        val tp2 = entryPrice + pend.dir * risk * config.tp2
        val tp3 = entryPrice + pend.dir * risk * config.tp3
        val rrBest = if (risk > 0.0) abs(tp3 - entryPrice) / risk else 0.0
        val ok = rrBest >= config.minRR
        val tr = OcsTrade(
            id = seq++,
            dir = pend.dir,
            entryBar = entryBar,
            entryTime = entryTime,
            entry = entryPrice,
            sl = pend.sl,
            tp1 = tp1,
            tp2 = tp2,
            tp3 = tp3,
            rrBest = rrBest,
            ok = ok,
            fib = pend.fib,
            entryMode = pend.entryMode,
            status = if (ok) "ACTIVE" else "RR<MIN",
            setupSrc = pend.src,
            expireBar = entryBar + 80,
            closed = !ok,
            journaled = !ok
        )
        trades.add(tr)
        life.add(0, tr)
        if (life.size > 12) life.removeAt(life.lastIndex)
        // Rejected RR trades NEVER emit sound/alert events
        if (ok) {
            events.add(EngineEvent(entryBar, EngineEventType.OCS, pend.dir))
        } else {
            events.add(EngineEvent(entryBar, EngineEventType.REJECTED, pend.dir))
        }
    }

    fun step(s: CoreSignals, i: Int, config: EngineConfig, recordJournalEvents: Boolean) {
        if (i < 1 || i >= s.size) return

        // 1. Check pending order fill (strictly on bars >= entryBarMin, i.e., AFTER break bar)
        val pend = pending
        if (pend != null && i >= pend.entryBarMin) {
            val ratio = pend.entryMode.fibRatio
            if (ratio == null) {
                // Break Close: fill at next bar open
                finalizeTrade(pend, s.o[i], i, s.t[i], config)
                pending = null
            } else {
                // Fib Retest: limit order waits for price to trade into fib level before SL or expiry
                val limitPrice = pend.fib.at(ratio)
                val slBreached = if (pend.dir == 1) s.l[i] <= pend.sl else s.h[i] >= pend.sl
                val touched = if (pend.dir == 1) s.l[i] <= limitPrice else s.h[i] >= limitPrice
                when {
                    i > pend.expireBar || (slBreached && !touched) -> {
                        pending = null
                    }
                    touched -> {
                        finalizeTrade(pend, limitPrice, i, s.t[i], config)
                        pending = null
                    }
                }
            }
        }

        // 2. Lifecycle touches: STRICTLY on bars AFTER entryBar (i > tr.entryBar)
        // A wick on or before the entry bar NEVER counts.
        for (tr in trades) {
            if (!tr.ok || tr.status != "ACTIVE" || i <= tr.entryBar) continue

            fun checkHit(lvl: Double, name: String) {
                if (tr.status != "ACTIVE") return
                val isSl = name == "SL"
                val touched = if (tr.dir == 1) {
                    if (isSl) s.l[i] <= lvl else s.h[i] >= lvl
                } else {
                    if (isSl) s.h[i] >= lvl else s.l[i] <= lvl
                }
                if (touched) {
                    tr.hits.add(TradeHit(name, s.t[i], i))
                    tr.status = "${name}HIT"
                    events.add(EngineEvent(i, if (isSl) EngineEventType.SL else EngineEventType.TP, tr.dir))
                    tr.closed = true
                }
            }

            // Conservative SL priority when both occur in same bar
            checkHit(tr.sl, "SL")
            if (tr.status == "ACTIVE") checkHit(tr.tp1, "TP1")
            if (tr.status == "ACTIVE") checkHit(tr.tp2, "TP2")
            if (tr.status == "ACTIVE") checkHit(tr.tp3, "TP3")
            if (tr.status == "ACTIVE" && i > tr.expireBar) {
                tr.status = "EXPIRED"
                tr.closed = true
            }
            if (tr.closed && !tr.journaled) {
                tr.journaled = true
                if (recordJournalEvents) {
                    val rVal = when (tr.status) {
                        "SLHIT" -> -1.0
                        "TP1HIT" -> max(config.tp1, config.minRR)
                        "TP2HIT" -> config.tp2
                        "TP3HIT" -> config.tp3
                        else -> 0.0
                    }
                    newlyClosed.add(ClosedEngineTradeInfo(tr, rVal))
                }
            }
        }

        // 3. Kill setups on VOID-EXTREME, opposite close, or timeout
        for (st in setups) {
            if (st.used || st.dead) continue
            val isVoidedExt = st.src == "EXT" && (
                (st.dir == 1 && s.voidB[i]) || (st.dir == -1 && s.voidS[i])
            )
            if (isVoidedExt) {
                st.dead = true
                st.voided = true
                events.add(EngineEvent(i, EngineEventType.VOID, st.dir))
                continue
            }
            if ((st.dir == 1 && s.c[i] < st.lo) || (st.dir == -1 && s.c[i] > st.hi)) {
                st.dead = true
            }
            if (i - st.bar > config.cooldownBars + 15) {
                st.dead = true
            }
        }

        // 4. Breakout detection on closed bar i
        val atrI = s.atr[i]
        var brk: OcsSetup? = null
        for (st in setups) {
            if (st.used || st.dead || brk != null) continue
            if (st.bar >= i - 1) continue
            val lvl = when (config.breakTrigger) {
                BreakTrigger.WICK -> if (st.dir == 1) st.hi else st.lo
                BreakTrigger.BODY -> if (st.dir == 1) st.bodyHi else st.bodyLo
            }
            val beyond = if (st.dir == 1) s.c[i] > lvl else s.c[i] < lvl
            val dirC = if (st.dir == 1) s.c[i] > s.o[i] else s.c[i] < s.o[i]
            val rng = s.h[i] - s.l[i]
            val clv = if (rng > 0.0) (s.c[i] - s.l[i]) / rng else 0.5
            val strength = if (st.dir == 1) clv else 1.0 - clv
            val body = abs(s.c[i] - s.o[i])
            val sbody = abs(st.bodyHi - st.bodyLo)
            if (beyond && dirC && strength >= config.closeStrength && body >= sbody && atrI.isFinite() && body > atrI * 0.5) {
                brk = st
            }
        }

        if (brk != null && atrI.isFinite()) {
            brk.used = true
            val breakBodyEdge = if (brk.dir == 1) max(s.o[i], s.c[i]) else min(s.o[i], s.c[i])
            val setupWick = if (brk.dir == 1) brk.lo else brk.hi
            val fib = computeFib(brk.dir, breakBodyEdge, setupWick)
            val sl = if (brk.dir == 1) {
                setupWick - config.slBufferAtr * atrI
            } else {
                setupWick + config.slBufferAtr * atrI
            }
            pending = PendingOrder(
                dir = brk.dir,
                sl = sl,
                breakBar = i,
                entryBarMin = i + 1,
                src = brk.src,
                fib = fib,
                entryMode = config.entryMode,
                expireBar = i + 20
            )
            if (brk.dir == 1) lastBuy = i else lastSell = i
            events.add(EngineEvent(i, EngineEventType.BREAK, brk.dir))
        }

        // 5. Create new setups ONLY when chart TF == active exec TF AND CHOP <= chopMax
        val chopI = s.chop[i]
        val chopOk = !(chopI.isFinite() && chopI > config.chopMax)
        val pairOk = config.isPairAligned()
        if (pairOk && chopOk && i > 20) {
            fun makeSetup(dir: Int, src: String) {
                val cdOk = if (dir == 1) (i - lastBuy >= config.cooldownBars) else (i - lastSell >= config.cooldownBars)
                if (!cdOk) return
                if (setups.any { !it.used && !it.dead && it.dir == dir }) return
                val b = i - 1
                setups.add(
                    OcsSetup(
                        dir = dir,
                        src = src,
                        bar = b,
                        hi = s.h[b],
                        lo = s.l[b],
                        bodyHi = max(s.o[b], s.c[b]),
                        bodyLo = min(s.o[b], s.c[b])
                    )
                )
                events.add(EngineEvent(i, EngineEventType.SETUP, dir))
            }

            if (s.reB[i - 1]) makeSetup(1, "RE")
            if (s.reS[i - 1]) makeSetup(-1, "RE")

            val e50Prev = s.e50[i - 1]
            val e50Prev2 = s.e50[i - 2]
            if (e50Prev.isFinite() && e50Prev2.isFinite()) {
                val pbB = s.l[i - 1] <= e50Prev && s.c[i - 1] > e50Prev && s.c[i - 2] > e50Prev2
                val pbS = s.h[i - 1] >= e50Prev && s.c[i - 1] < e50Prev && s.c[i - 2] < e50Prev2
                if (pbB) makeSetup(1, "PB")
                if (pbS) makeSetup(-1, "PB")
            }

            if (s.extB[i - 1]) makeSetup(1, "EXT")
            if (s.extS[i - 1]) makeSetup(-1, "EXT")
        }

        if (setups.size > 40) {
            repeat(setups.size - 40) { setups.removeAt(0) }
        }
        if (trades.size > 60) {
            repeat(trades.size - 60) { trades.removeAt(0) }
        }
    }

    fun consumeEvents(): List<EngineEvent> {
        val copy = events.toList()
        events.clear()
        return copy
    }

    fun consumeClosedTrades(): List<ClosedEngineTradeInfo> {
        val copy = newlyClosed.toList()
        newlyClosed.clear()
        return copy
    }
}

object PanelBuilder {
    /** Single source of truth ensuring Radar AKTIF and OCS main->exec always match. */
    fun resolvePairing(config: EngineConfig): PairingInfo {
        val mainTf = config.mainTimeframe()
        val execTf = config.activeExecTimeframe()
        return PairingInfo(
            mainTf = mainTf,
            execTf = execTf,
            chartTf = config.tf,
            aligned = config.tf == execTf,
            autoPair = config.autoPair
        )
    }

    fun lastSignal(core: CoreSignals, win: Int, mode: String): LastSignalInfo? {
        val n = core.size
        val lower = max(0, n - win)
        for (i in (n - 1) downTo lower) {
            if (mode == "A" && core.csakDir[i] != 0) {
                return LastSignalInfo(core.csakDir[i], n - 1 - i, "CSAK")
            }
            if (mode == "B" && core.bGate[i] != 0) {
                val txt = if (core.csmDir[i] != 0) "CSM" else "CSAK>EMA"
                return LastSignalInfo(core.bGate[i], n - 1 - i, txt)
            }
        }
        return null
    }

    fun buildSwPanel(mtf: Map<Timeframe, CoreSignals>, config: EngineConfig): SwPanelState {
        val rows = listOf(Timeframe.D1, Timeframe.H4, Timeframe.H1, Timeframe.M15).map { tf ->
            val core = mtf[tf]
            if (core == null || core.size == 0) {
                SwRow(tf.label, 0, "—", 0)
            } else {
                val tr = core.trend[core.size - 1]
                when (tf) {
                    Timeframe.D1 -> {
                        val txt = "Bias " + when (tr) { 1 -> "Buy"; -1 -> "Sell"; else -> "—" }
                        SwRow(tf.label, tr, txt, tr)
                    }
                    Timeframe.H1 -> {
                        val s = lastSignal(core, config.swValidBars, "A")
                        if (s != null) SwRow(tf.label, tr, "${s.label} ${if (s.dir == 1) "Buy" else "Sell"} ${s.age}b", s.dir)
                        else SwRow(tf.label, tr, "Netral", 0)
                    }
                    Timeframe.M15 -> {
                        val s = lastSignal(core, config.swValidBars, "B")
                        if (s != null) SwRow(tf.label, tr, "${s.label} ${if (s.dir == 1) "Buy" else "Sell"} ${s.age}b", s.dir)
                        else SwRow(tf.label, tr, "Netral", 0)
                    }
                    else -> {
                        val s = lastSignal(core, config.swValidBars, "A")
                        if (s != null) SwRow(tf.label, tr, "${s.label} ${if (s.dir == 1) "Buy" else "Sell"} ${s.age}b", s.dir)
                        else SwRow(tf.label, tr, "Netral", 0)
                    }
                }
            }
        }

        val h4 = mtf[Timeframe.H4]?.let { if (it.size > 0) it.trend[it.size - 1] else 0 } ?: 0
        val h1 = mtf[Timeframe.H1]?.let { lastSignal(it, config.swValidBars, "A") }
        val m15 = mtf[Timeframe.M15]?.let { lastSignal(it, config.swValidBars, "B") }
        val d1 = mtf[Timeframe.D1]?.let { if (it.size > 0) it.trend[it.size - 1] else 0 } ?: 0

        val conf = if (h1 != null && m15 != null && h1.dir == m15.dir && h4 == h1.dir && (!config.gateD1 || d1 == h1.dir)) {
            h1.dir
        } else 0

        val d1Gate = if (config.gateD1) " | +D1" else ""
        val gate = "Gate: H1=CSAK/${config.swValidBars}b | M15=CSM/CSAK>EMA50/${config.swValidBars}b | +EMA50$d1Gate"
        return SwPanelState(rows, conf, gate)
    }

    fun buildOcsPanel(
        chartCore: CoreSignals,
        mtf: Map<Timeframe, CoreSignals>,
        engine: OcsEngine,
        config: EngineConfig
    ): OcsPanelState {
        val pairing = resolvePairing(config)
        val mainCore = mtf[pairing.mainTf]
        val mainTrend = if (mainCore != null && mainCore.size > 0) mainCore.trend[mainCore.size - 1] else 0

        val i = (chartCore.size - 1).coerceAtLeast(0)
        val chopVal = if (chartCore.size > 0 && chartCore.chop[i].isFinite()) chartCore.chop[i] else 50.0
        val isChoppy = chopVal > config.chopMax

        val active = engine.setups.filter { !it.used && !it.dead }
        val sb = active.firstOrNull { it.dir == 1 }
        val ss = active.firstOrNull { it.dir == -1 }
        val lastTr = engine.trades.lastOrNull()

        val pairTxt = "${pairing.mainTf.label} → ${pairing.execTf.label} " +
            if (pairing.aligned) "(OK)${if (pairing.autoPair) " [auto]" else ""}"
            else "| buka ${pairing.execTf.label}"

        val buyTxt = sb?.let { "Close > ${FormatUtils.num(it.hi)} (${i - it.bar}/15)" } ?: "Tidak ada"
        val sellTxt = ss?.let { "Close < ${FormatUtils.num(it.lo)} (${i - it.bar}/15)" } ?: "Tidak ada"

        val lastEntryText = lastTr?.let {
            "${if (it.dir == 1) "BUY" else "SELL"} @ ${FormatUtils.num(it.entry)} ${FormatUtils.tsStr(it.entryTime)}"
        } ?: "—"
        val slTp1Text = lastTr?.let { "${FormatUtils.num(it.sl)} / ${FormatUtils.num(it.tp1)}" } ?: "—"
        val rrText = lastTr?.let {
            if (it.ok) "RR ${FormatUtils.num(it.rrBest)} ≥ ${FormatUtils.num(config.minRR, 1)} OK"
            else "RR ${FormatUtils.num(it.rrBest)} < ${FormatUtils.num(config.minRR, 1)} DITOLAK"
        } ?: "—"

        return OcsPanelState(
            pairing = pairing,
            pairText = pairTxt,
            mainTrend = mainTrend,
            chopValue = chopVal,
            isChoppy = isChoppy,
            entryModeLabel = config.entryMode.label,
            setupBuyText = buyTxt,
            setupBuyActive = sb != null,
            setupSellText = sellTxt,
            setupSellActive = ss != null,
            lastEntryText = lastEntryText,
            lastEntryDir = lastTr?.dir ?: 0,
            lastEntryRejected = lastTr?.let { !it.ok } ?: false,
            slTp1Text = slTp1Text,
            rrVerdictText = rrText,
            rrOk = lastTr?.ok
        )
    }

    fun buildRadar(mtf: Map<Timeframe, CoreSignals>, config: EngineConfig): List<RadarRow> {
        val pairing = resolvePairing(config)
        return Timeframe.pairList.map { (mn, ex) ->
            val core = mtf[mn]
            val tr = if (core != null && core.size > 0) core.trend[core.size - 1] else 0
            RadarRow(
                mainTf = mn,
                execTf = ex,
                pairLabel = "${mn.label}-${ex.label}",
                mainTrend = tr,
                isActive = pairing.aligned && mn == pairing.mainTf && ex == pairing.execTf
            )
        }
    }
}
