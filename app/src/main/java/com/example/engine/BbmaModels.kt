package com.example.engine

enum class MarketSymbol(val code: String, val basePrice: Double, val decimals: Int) {
    XAUUSD("XAUUSD", 3700.0, 2),
    BTCUSD("BTCUSD", 47000.0, 2),
    AAPL("AAPL", 340.0, 2);

    companion object {
        fun fromCode(code: String): MarketSymbol =
            entries.firstOrNull { it.code == code } ?: XAUUSD
    }
}

enum class Timeframe(val minutes: Int, val label: String) {
    M1(1, "M1"),
    M5(5, "M5"),
    M15(15, "M15"),
    H1(60, "H1"),
    H4(240, "H4"),
    D1(1440, "1D");

    val millis: Long get() = minutes * 60_000L

    fun autoPairMain(): Timeframe = when (this) {
        M1 -> M15
        M5 -> H1
        M15 -> H4
        H1 -> D1
        H4 -> D1
        D1 -> D1
    }

    companion object {
        val executionList = listOf(M1, M5, M15, H1)
        val mtfList = listOf(M15, H1, H4, D1)
        val pairList = listOf(D1 to H1, H4 to M15, H1 to M5, M15 to M1)
        fun fromMinutes(m: Int): Timeframe = entries.firstOrNull { it.minutes == m } ?: M15
    }
}

enum class EntryMode(val label: String, val shortLabel: String, val fibRatio: Double?) {
    BREAK_CLOSE("Break Close", "Break", null),
    FIB_382("Fib 38.2%", "38.2%", 0.382),
    FIB_500("Fib 50%", "50%", 0.500),
    FIB_618("Fib 61.8%", "61.8%", 0.618)
}

enum class BreakTrigger(val label: String) {
    WICK("Wick"),
    BODY("Body")
}

data class EngineConfig(
    val symbol: MarketSymbol = MarketSymbol.XAUUSD,
    val tf: Timeframe = Timeframe.M15,
    val autoPair: Boolean = true,
    val entryMode: EntryMode = EntryMode.BREAK_CLOSE,
    val breakTrigger: BreakTrigger = BreakTrigger.WICK,
    val minRR: Double = 1.2,
    val tp1: Double = 1.2,
    val tp2: Double = 2.0,
    val tp3: Double = 3.0,
    val slBufferAtr: Double = 0.10,
    val chopMax: Double = 61.8,
    val closeStrength: Double = 0.60,
    val cooldownBars: Int = 10,
    val swValidBars: Int = 6,
    val gateD1: Boolean = false,
    val showSignals: Boolean = true,
    val showFibo: Boolean = true,
    val showSW: Boolean = true,
    val showOCS: Boolean = true,
    val showRadar: Boolean = true,
    val showLife: Boolean = true,
    val speedBarsPerSec: Int = 4,
    val manualMainTf: Timeframe = Timeframe.H4
) {
    fun mainTimeframe(): Timeframe = if (autoPair) tf.autoPairMain() else manualMainTf

    /** Single source of truth for active execution TF matching the resolved main TF. */
    fun activeExecTimeframe(): Timeframe = when (mainTimeframe()) {
        Timeframe.D1 -> Timeframe.H1
        Timeframe.H4 -> Timeframe.M15
        Timeframe.H1 -> Timeframe.M5
        else -> Timeframe.M1
    }

    fun isPairAligned(): Boolean = tf == activeExecTimeframe()
}

data class PairingInfo(
    val mainTf: Timeframe,
    val execTf: Timeframe,
    val chartTf: Timeframe,
    val aligned: Boolean,
    val autoPair: Boolean
)

data class Candle(
    val t: Long,
    val o: Double,
    val h: Double,
    val l: Double,
    val c: Double
)

class CoreSignals(
    val o: DoubleArray,
    val h: DoubleArray,
    val l: DoubleArray,
    val c: DoubleArray,
    val t: LongArray,
    val bbU: DoubleArray,
    val bbM: DoubleArray,
    val bbL: DoubleArray,
    val m5h: DoubleArray,
    val m10h: DoubleArray,
    val m5l: DoubleArray,
    val m10l: DoubleArray,
    val e50: DoubleArray,
    val atr: DoubleArray,
    val chop: DoubleArray,
    val extB: BooleanArray,
    val extS: BooleanArray,
    val csmB: BooleanArray,
    val csmS: BooleanArray,
    val csakB: BooleanArray,
    val csakS: BooleanArray,
    val reB: BooleanArray,
    val reS: BooleanArray,
    val mhvB: BooleanArray,
    val mhvS: BooleanArray,
    val voidB: BooleanArray,
    val voidS: BooleanArray,
    val trend: IntArray,
    val csakDir: IntArray,
    val csmDir: IntArray,
    val bGate: IntArray
) {
    val size: Int get() = c.size
}

data class OcsSetup(
    val dir: Int,
    val src: String,
    val bar: Int,
    val hi: Double,
    val lo: Double,
    val bodyHi: Double,
    val bodyLo: Double,
    var used: Boolean = false,
    var dead: Boolean = false,
    var voided: Boolean = false
)

data class FibLevels(
    val fib0: Double,
    val fib382: Double,
    val fib50: Double,
    val fib618: Double,
    val fib100: Double
) {
    fun at(ratio: Double): Double = fib0 + (fib100 - fib0) * ratio
}

data class TradeHit(
    val name: String,
    val t: Long,
    val barIndex: Int
)

data class OcsTrade(
    val id: Int,
    val dir: Int,
    val entryBar: Int,
    val entryTime: Long,
    val entry: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val tp3: Double,
    val rrBest: Double,
    val ok: Boolean,
    val fib: FibLevels,
    val entryMode: EntryMode,
    var status: String = if (ok) "ACTIVE" else "RR<MIN",
    val hits: MutableList<TradeHit> = mutableListOf(),
    val setupSrc: String,
    val expireBar: Int,
    var closed: Boolean = !ok,
    var journaled: Boolean = !ok
)

data class PendingOrder(
    val dir: Int,
    val sl: Double,
    val breakBar: Int,
    val entryBarMin: Int,
    val src: String,
    val fib: FibLevels,
    val entryMode: EntryMode,
    val expireBar: Int
)

enum class EngineEventType { OCS, REJECTED, TP, SL, SETUP, BREAK, VOID }

data class EngineEvent(
    val barIndex: Int,
    val type: EngineEventType,
    val dir: Int
)

data class ClosedEngineTradeInfo(
    val trade: OcsTrade,
    val rResult: Double
)

data class LastSignalInfo(
    val dir: Int,
    val age: Int,
    val label: String
)

data class SwRow(
    val tfLabel: String,
    val trend: Int,
    val signalText: String,
    val signalDir: Int
)

data class SwPanelState(
    val rows: List<SwRow>,
    val confluenceDir: Int,
    val gateText: String
)

data class OcsPanelState(
    val pairing: PairingInfo,
    val pairText: String,
    val mainTrend: Int,
    val chopValue: Double,
    val isChoppy: Boolean,
    val entryModeLabel: String,
    val setupBuyText: String,
    val setupBuyActive: Boolean,
    val setupSellText: String,
    val setupSellActive: Boolean,
    val lastEntryText: String,
    val lastEntryDir: Int,
    val lastEntryRejected: Boolean,
    val slTp1Text: String,
    val rrVerdictText: String,
    val rrOk: Boolean?
)

data class RadarRow(
    val mainTf: Timeframe,
    val execTf: Timeframe,
    val pairLabel: String,
    val mainTrend: Int,
    val isActive: Boolean
)

data class CockpitSnapshot(
    val symbol: MarketSymbol,
    val chartTf: Timeframe,
    val mainTf: Timeframe,
    val core: CoreSignals,
    val setups: List<OcsSetup>,
    val trades: List<OcsTrade>,
    val life: List<OcsTrade>,
    val swPanel: SwPanelState,
    val ocsPanel: OcsPanelState,
    val radarRows: List<RadarRow>,
    val lastPrice: Double,
    val priceChange: Double,
    val priceChangePct: Double,
    val lastTimestampMs: Long,
    val totalChartBars: Int
)

data class JournalTrade(
    val id: String,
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

data class SavedView(
    val id: Int,
    val name: String,
    val query: String,
    val setupFilter: String,
    val dirFilter: String,
    val statusFilter: String,
    val followFilter: String,
    val sortKey: String,
    val sortDir: Int
)

data class AnalyticsSummary(
    val totalClosed: Int,
    val winRate: Double,
    val breakevenRate: Double,
    val expectancyR: Double,
    val profitFactor: Double,
    val maxDrawdownR: Double,
    val avgWinR: Double,
    val avgLossR: Double,
    val equityPoints: List<Double>,
    val equityLabels: List<String>,
    val bySetup: List<BreakdownRow>,
    val byEmotion: List<BreakdownRow>,
    val byDiscipline: List<BreakdownRow>
)

data class BreakdownRow(
    val label: String,
    val count: Int,
    val winRate: Double,
    val expectancyR: Double
)

data class MonteCarloResult(
    val medianR: Double,
    val p5R: Double,
    val p95R: Double,
    val probDd20Pct: Double,
    val sampleSize: Int
)
