package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalJsonStore
import com.example.engine.AnalyticsCalculator
import com.example.engine.AnalyticsSummary
import com.example.engine.Candle
import com.example.engine.CockpitSnapshot
import com.example.engine.CoreSignals
import com.example.engine.EngineConfig
import com.example.engine.FormatUtils
import com.example.engine.Indicators
import com.example.engine.JournalTrade
import com.example.engine.MonteCarloResult
import com.example.engine.Mulberry32
import com.example.engine.OcsEngine
import com.example.engine.PanelBuilder
import com.example.engine.SavedView
import com.example.engine.SoundEngine
import com.example.engine.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class JournalFilterState(
    val query: String = "",
    val setup: String = "",
    val dir: String = "",
    val status: String = "",
    val followed: String = "", // "", "1", "0"
    val sortKey: String = "time",
    val sortDir: Int = -1
)

data class UiMessage(
    val text: String,
    val canUndo: Boolean = false
)

enum class CockpitTab(val label: String) {
    CHART("Chart"),
    MTF("MTF"),
    JOURNAL("Jurnal"),
    ANALYTICS("Analitik")
}

class CockpitViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalJsonStore(application)
    val soundEngine = SoundEngine()

    private var seed = 1337
    private var m1Bars: MutableList<Candle> = mutableListOf()
    private val ocsEngine = OcsEngine()
    private var replayJob: Job? = null

    private val _config = MutableStateFlow(EngineConfig())
    val config: StateFlow<EngineConfig> = _config.asStateFlow()

    private val _seedState = MutableStateFlow(seed)
    val seedState: StateFlow<Int> = _seedState.asStateFlow()

    private val _snapshot = MutableStateFlow<CockpitSnapshot?>(null)
    val snapshot: StateFlow<CockpitSnapshot?> = _snapshot.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _soundOn = MutableStateFlow(true)
    val soundOn: StateFlow<Boolean> = _soundOn.asStateFlow()

    private val _activeTab = MutableStateFlow(CockpitTab.CHART)
    val activeTab: StateFlow<CockpitTab> = _activeTab.asStateFlow()

    private val _filter = MutableStateFlow(JournalFilterState())
    val filter: StateFlow<JournalFilterState> = _filter.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private val _monteCarlo = MutableStateFlow<MonteCarloResult?>(null)
    val monteCarlo: StateFlow<MonteCarloResult?> = _monteCarlo.asStateFlow()

    private val _allTrades = MutableStateFlow<List<JournalTrade>>(emptyList())
    val allTrades: StateFlow<List<JournalTrade>> = _allTrades.asStateFlow()

    private val _savedViews = MutableStateFlow<List<SavedView>>(emptyList())
    val savedViews: StateFlow<List<SavedView>> = _savedViews.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    private val undoStack = ArrayDeque<List<JournalTrade>>()

    val filteredTrades: StateFlow<List<JournalTrade>> =
        combine(_allTrades, _filter) { trades, f ->
            val q = f.query.trim().lowercase()
            val list = trades.filter { j ->
                val matchesQ = q.isEmpty() ||
                    j.symbol.lowercase().contains(q) ||
                    j.setup.lowercase().contains(q) ||
                    j.notes.lowercase().contains(q)
                val matchesSetup = f.setup.isEmpty() || j.setup == f.setup
                val matchesDir = f.dir.isEmpty() || j.dir == f.dir
                val matchesStatus = f.status.isEmpty() || j.status == f.status
                val matchesFollow = f.followed.isEmpty() || (if (j.followed) "1" else "0") == f.followed
                matchesQ && matchesSetup && matchesDir && matchesStatus && matchesFollow
            }
            val comparator = when (f.sortKey) {
                "symbol" -> compareBy<JournalTrade> { it.symbol }
                "tf" -> compareBy { it.tf }
                "setup" -> compareBy { it.setup }
                "dir" -> compareBy { it.dir }
                "entry" -> compareBy { it.entry }
                "sl" -> compareBy { it.sl }
                "r" -> compareBy { it.rResult }
                "status" -> compareBy { it.status }
                "emotion" -> compareBy { it.emotion }
                "followed" -> compareBy { if (it.followed) 1 else 0 }
                "order" -> compareBy { it.displayOrder }
                else -> compareBy { it.timeMs }
            }
            if (f.sortDir >= 0) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val analytics: StateFlow<AnalyticsSummary> = _allTrades
        .combine(_config) { trades, _ -> AnalyticsCalculator.compute(trades) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AnalyticsCalculator.compute(emptyList())
        )

    init {
        viewModelScope.launch {
            val loadedTrades = withContext(Dispatchers.IO) { store.loadTrades() }
            val loadedViews = withContext(Dispatchers.IO) { store.loadSavedViews() }
            val initialTrades = loadedTrades.ifEmpty {
                val seeded = AnalyticsCalculator.generateSeedTrades(_config.value.symbol)
                withContext(Dispatchers.IO) { store.saveTrades(seeded) }
                seeded
            }
            _allTrades.value = initialTrades
            _savedViews.value = loadedViews
            rebuildData(reseedJournal = false)
        }
    }

    fun selectTab(tab: CockpitTab) {
        _activeTab.value = tab
    }

    fun toggleSound() {
        val next = !_soundOn.value
        _soundOn.value = next
        soundEngine.enabled = next
        if (next) soundEngine.playToggle(true)
    }

    fun togglePlay() {
        val next = !_isPlaying.value
        _isPlaying.value = next
        soundEngine.playToggle(next)
        if (next) startReplayLoop() else stopReplayLoop()
    }

    private fun startReplayLoop() {
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            var acc = 0.0
            var lastTick = System.nanoTime()
            while (isActive && _isPlaying.value) {
                delay(120L)
                val now = System.nanoTime()
                val dt = (now - lastTick) / 1_000_000_000.0
                lastTick = now
                acc += dt * _config.value.speedBarsPerSec
                val k = floor(acc).toInt()
                if (k > 0) {
                    acc -= k
                    advanceM1(k)
                }
            }
        }
    }

    private fun stopReplayLoop() {
        replayJob?.cancel()
        replayJob = null
    }

    fun stepForward() {
        soundEngine.playStep()
        val k = _config.value.tf.minutes
        viewModelScope.launch { advanceM1(k) }
    }

    private suspend fun advanceM1(k: Int) {
        if (m1Bars.isEmpty()) return
        val cfg = _config.value
        val curSeed = seed
        val (snap, closedEvents, soundEvents) = withContext(Dispatchers.Default) {
            val rnd = Mulberry32(curSeed + m1Bars.size)
            repeat(k) {
                val last = m1Bars.last()
                val px = last.c
                val vol = px * 0.0012 * (0.6 + rnd.nextDouble())
                val drift = sin(m1Bars.size / 900.0) * 0.0004
                val o = px
                val c = o * (1.0 + drift + (rnd.nextDouble() - 0.5) * 0.0022)
                m1Bars.add(
                    Candle(
                        t = last.t + 60_000L,
                        o = o,
                        h = max(o, c) + rnd.nextDouble() * vol,
                        l = min(o, c) - rnd.nextDouble() * vol,
                        c = c
                    )
                )
            }
            val beforeCount = _snapshot.value?.totalChartBars ?: 0
            val chartBars = Indicators.aggregate(m1Bars, cfg.tf)
            val chartCore = Indicators.computeCore(chartBars)
            val mtf = buildMtfCores(m1Bars)
            if (chartBars.size > beforeCount) {
                val startIdx = max(21, beforeCount)
                for (i in startIdx until chartCore.size) {
                    ocsEngine.step(chartCore, i, cfg, recordJournalEvents = true)
                }
            }
            val evs = ocsEngine.consumeEvents()
            val closed = ocsEngine.consumeClosedTrades()
            val built = buildSnapshot(cfg, m1Bars, chartCore, mtf)
            Triple(built, closed, evs)
        }
        _snapshot.value = snap
        for (ev in soundEvents) {
            soundEngine.playEvent(ev.type)
        }
        if (closedEvents.isNotEmpty()) {
            val appended = closedEvents.map { info ->
                val tr = info.trade
                val r = info.rResult
                val status = when {
                    r > 0 -> "WIN"
                    r < 0 -> "LOSS"
                    else -> "OPEN"
                }
                val exit = when (tr.status) {
                    "SLHIT" -> tr.sl
                    "TP1HIT" -> tr.tp1
                    "TP2HIT" -> tr.tp2
                    "TP3HIT" -> tr.tp3
                    else -> tr.entry
                }
                JournalTrade(
                    id = "E${tr.id}",
                    timeMs = tr.entryTime,
                    symbol = cfg.symbol.code,
                    tf = cfg.tf.label,
                    setup = "OCS",
                    dir = if (tr.dir == 1) "BUY" else "SELL",
                    entry = tr.entry,
                    sl = tr.sl,
                    exitPrice = exit,
                    rResult = r,
                    status = status,
                    emotion = "Tenang",
                    followed = true,
                    notes = "Lifecycle: ${tr.status} (${tr.entryMode.shortLabel})",
                    src = "engine",
                    displayOrder = 0
                )
            }
            updateTradesAndPersist { current -> appended + current }
            val lastInfo = closedEvents.last()
            val label = if (lastInfo.rResult > 0) "WIN" else if (lastInfo.rResult < 0) "LOSS" else "OPEN"
            emitMsg("Trade engine masuk jurnal: $label ${FormatUtils.num(lastInfo.rResult)}R")
        }
    }

    fun updateConfig(structural: Boolean = true, transform: (EngineConfig) -> EngineConfig) {
        val prev = _config.value
        val next = transform(prev)
        _config.value = next
        if (prev.symbol != next.symbol) {
            seed = 1337 + next.symbol.code.length
            _seedState.value = seed
            viewModelScope.launch { rebuildData(reseedJournal = true) }
        } else if (structural) {
            viewModelScope.launch { recomputeOnly() }
        } else {
            viewModelScope.launch { refreshPanelsOnly() }
        }
    }

    fun resetDefaults() {
        seed = 1337
        _seedState.value = seed
        _config.value = EngineConfig(symbol = _config.value.symbol)
        viewModelScope.launch {
            rebuildData(reseedJournal = false)
            emitMsg("Reset ke default")
        }
    }

    fun randomizeSeed() {
        seed = (Math.random() * 1_000_000.0).toInt()
        _seedState.value = seed
        viewModelScope.launch {
            rebuildData(reseedJournal = false)
            emitMsg("Seed baru: $seed")
        }
    }

    private suspend fun rebuildData(reseedJournal: Boolean) {
        val cfg = _config.value
        val curSeed = seed
        val snap = withContext(Dispatchers.Default) {
            val base = Indicators.generateBaseM1(curSeed, cfg.symbol, FormatUtils.DEFAULT_BASE_M1_COUNT)
            m1Bars = base
            val chartBars = Indicators.aggregate(m1Bars, cfg.tf)
            val chartCore = Indicators.computeCore(chartBars)
            val mtf = buildMtfCores(m1Bars)
            ocsEngine.reset()
            for (i in 21 until chartCore.size) {
                ocsEngine.step(chartCore, i, cfg, recordJournalEvents = false)
            }
            ocsEngine.consumeEvents()
            ocsEngine.consumeClosedTrades()
            buildSnapshot(cfg, m1Bars, chartCore, mtf)
        }
        _snapshot.value = snap
        if (reseedJournal) {
            updateTradesAndPersist { current ->
                val userTrades = current.filter { it.src != "seed" }
                userTrades + AnalyticsCalculator.generateSeedTrades(cfg.symbol)
            }
        }
    }

    private suspend fun recomputeOnly() {
        if (m1Bars.isEmpty()) return
        val cfg = _config.value
        val snap = withContext(Dispatchers.Default) {
            val chartBars = Indicators.aggregate(m1Bars, cfg.tf)
            val chartCore = Indicators.computeCore(chartBars)
            val mtf = buildMtfCores(m1Bars)
            ocsEngine.reset()
            for (i in 21 until chartCore.size) {
                ocsEngine.step(chartCore, i, cfg, recordJournalEvents = false)
            }
            ocsEngine.consumeEvents()
            ocsEngine.consumeClosedTrades()
            buildSnapshot(cfg, m1Bars, chartCore, mtf)
        }
        _snapshot.value = snap
    }

    private suspend fun refreshPanelsOnly() {
        val current = _snapshot.value ?: return
        val cfg = _config.value
        val snap = withContext(Dispatchers.Default) {
            val mtf = buildMtfCores(m1Bars)
            buildSnapshot(cfg, m1Bars, current.core, mtf)
        }
        _snapshot.value = snap
    }

    private fun buildMtfCores(source: List<Candle>): Map<Timeframe, CoreSignals> {
        return Timeframe.mtfList.associateWith { tf ->
            Indicators.computeCore(Indicators.aggregate(source, tf))
        }
    }

    private fun buildSnapshot(
        cfg: EngineConfig,
        m1: List<Candle>,
        chartCore: CoreSignals,
        mtf: Map<Timeframe, CoreSignals>
    ): CockpitSnapshot {
        val last = m1.lastOrNull() ?: Candle(
            FormatUtils.START_UTC_MS,
            cfg.symbol.basePrice,
            cfg.symbol.basePrice,
            cfg.symbol.basePrice,
            cfg.symbol.basePrice
        )
        val prev = if (m1.size >= 2) m1[m1.size - 2] else last
        val ch = last.c - prev.c
        val pct = if (prev.c != 0.0) ch / prev.c * 100.0 else 0.0
        return CockpitSnapshot(
            symbol = cfg.symbol,
            chartTf = cfg.tf,
            mainTf = cfg.mainTimeframe(),
            core = chartCore,
            setups = ocsEngine.setups.toList(),
            trades = ocsEngine.trades.toList(),
            life = ocsEngine.life.toList(),
            swPanel = PanelBuilder.buildSwPanel(mtf, cfg),
            ocsPanel = PanelBuilder.buildOcsPanel(chartCore, mtf, ocsEngine, cfg),
            radarRows = PanelBuilder.buildRadar(mtf, cfg),
            lastPrice = last.c,
            priceChange = ch,
            priceChangePct = pct,
            lastTimestampMs = last.t,
            totalChartBars = chartCore.size
        )
    }

    // ---- Journal Operations (SharedPreferences JSON) ----
    private fun updateTradesAndPersist(transform: (List<JournalTrade>) -> List<JournalTrade>) {
        val updated = transform(_allTrades.value)
        _allTrades.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            store.saveTrades(updated)
        }
    }

    private fun updateViewsAndPersist(transform: (List<SavedView>) -> List<SavedView>) {
        val updated = transform(_savedViews.value)
        _savedViews.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            store.saveViews(updated)
        }
    }

    fun updateFilter(transform: (JournalFilterState) -> JournalFilterState) {
        _filter.update(transform)
    }

    fun toggleSort(key: String) {
        _filter.update { f ->
            if (f.sortKey == key) f.copy(sortDir = -f.sortDir)
            else f.copy(sortKey = key, sortDir = 1)
        }
    }

    fun toggleSelection(id: String) {
        _selectedIds.update { set -> if (id in set) set - id else set + id }
    }

    fun selectAllFiltered() {
        val ids = filteredTrades.value.map { it.id }.toSet()
        _selectedIds.value = if (_selectedIds.value == ids) emptySet() else ids
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun saveTrade(
        existingId: String?,
        timeText: String,
        symbol: String,
        tf: String,
        setup: String,
        dir: String,
        entryStr: String,
        slStr: String,
        exitStr: String,
        rStr: String,
        status: String,
        emotion: String,
        followed: Boolean,
        notes: String
    ) {
        val entry = entryStr.toDoubleOrNull() ?: 0.0
        val sl = slStr.toDoubleOrNull() ?: 0.0
        val exit = exitStr.toDoubleOrNull() ?: 0.0
        var r = rStr.toDoubleOrNull()
        if (r == null && entry != 0.0 && sl != 0.0 && exit != 0.0) {
            val risk = abs(entry - sl)
            r = if (risk > 0.0) ((exit - entry) * if (dir == "BUY") 1.0 else -1.0) / risk else 0.0
        }
        val prev = existingId?.let { id -> _allTrades.value.firstOrNull { it.id == id } }
        val item = JournalTrade(
            id = existingId ?: "M${System.currentTimeMillis()}",
            timeMs = FormatUtils.parseTime(timeText),
            symbol = symbol,
            tf = tf,
            setup = setup,
            dir = dir,
            entry = entry,
            sl = sl,
            exitPrice = exit,
            rResult = r ?: 0.0,
            status = status,
            emotion = emotion,
            followed = followed,
            notes = notes,
            src = prev?.src ?: "manual",
            displayOrder = prev?.displayOrder ?: 0
        )
        updateTradesAndPersist { current ->
            if (existingId == null) listOf(item) + current
            else current.map { if (it.id == existingId) item else it }
        }
        emitMsg("Trade disimpan")
    }

    fun deleteTrades(ids: List<String>) {
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val removed = _allTrades.value.filter { it.id in idSet }
        if (removed.isEmpty()) return
        undoStack.addLast(removed)
        _selectedIds.update { it - idSet }
        updateTradesAndPersist { current -> current.filterNot { it.id in idSet } }
        emitMsg("${removed.size} trade dihapus", canUndo = true)
    }

    fun undoLastDelete() {
        val restored = undoStack.removeLastOrNull() ?: return
        updateTradesAndPersist { current ->
            val existingIds = current.map { it.id }.toSet()
            val toAdd = restored.filterNot { it.id in existingIds }
            (toAdd + current).sortedWith(compareBy({ it.displayOrder }, { -it.timeMs }))
        }
        emitMsg("Dikembalikan")
    }

    fun markSelectedFollowed() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        updateTradesAndPersist { current ->
            current.map { if (it.id in ids) it.copy(followed = true) else it }
        }
        emitMsg("Ditandai ikut aturan")
    }

    fun reorderTrade(fromIndex: Int, toIndex: Int) {
        val current = filteredTrades.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        val orderMap = current.mapIndexed { idx, t -> t.id to idx }.toMap()
        _filter.update { it.copy(sortKey = "order", sortDir = 1) }
        updateTradesAndPersist { all ->
            all.map { t -> orderMap[t.id]?.let { newOrd -> t.copy(displayOrder = newOrd) } ?: t }
        }
    }

    fun moveTrade(id: String, up: Boolean) {
        val current = filteredTrades.value
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val target = if (up) idx - 1 else idx + 1
        if (target !in current.indices) return
        reorderTrade(idx, target)
        emitMsg("Urutan diubah")
    }

    fun saveCurrentView(nameRaw: String) {
        val name = nameRaw.trim().ifEmpty { "View ${_savedViews.value.size + 1}" }
        val f = _filter.value
        val nextId = (_savedViews.value.maxOfOrNull { it.id } ?: 0) + 1
        val view = SavedView(
            id = nextId,
            name = name,
            query = f.query,
            setupFilter = f.setup,
            dirFilter = f.dir,
            statusFilter = f.status,
            followFilter = f.followed,
            sortKey = f.sortKey,
            sortDir = f.sortDir
        )
        updateViewsAndPersist { current -> listOf(view) + current }
        emitMsg("View disimpan: $name")
    }

    fun applySavedView(v: SavedView) {
        _filter.value = JournalFilterState(
            query = v.query,
            setup = v.setupFilter,
            dir = v.dirFilter,
            status = v.statusFilter,
            followed = v.followFilter,
            sortKey = v.sortKey,
            sortDir = v.sortDir
        )
    }

    fun deleteSavedView(id: Int) {
        updateViewsAndPersist { current -> current.filterNot { it.id == id } }
    }

    fun runMonteCarlo() {
        soundEngine.playMonteCarlo()
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                AnalyticsCalculator.runMonteCarlo(_allTrades.value)
            }
            _monteCarlo.value = result
            if (result == null) {
                val n = AnalyticsCalculator.closedTrades(_allTrades.value).size
                emitMsg("Butuh ≥20 trade closed (sekarang $n).")
            }
        }
    }

    fun buildCsvContent(): String = AnalyticsCalculator.buildCsv(_allTrades.value)

    fun notifyMessage(text: String) {
        emitMsg(text)
    }

    private fun emitMsg(text: String, canUndo: Boolean = false) {
        _messages.tryEmit(UiMessage(text, canUndo))
    }

    override fun onCleared() {
        super.onCleared()
        stopReplayLoop()
        soundEngine.release()
    }
}
