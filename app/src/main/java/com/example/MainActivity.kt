package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.JournalTradeEntity
import com.example.ui.components.CockpitHeader
import com.example.ui.components.EngineControlsSheet
import com.example.ui.components.TradeEditorSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ChartScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MtfPanelsScreen
import com.example.ui.theme.BbmaCockpitTheme
import com.example.ui.theme.BbmaTheme
import com.example.viewmodel.CockpitTab
import com.example.viewmodel.CockpitViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            BbmaCockpitTheme {
                BbmaCockpitApp()
            }
        }
    }
}

private data class NavEntry(
    val tab: CockpitTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navEntries = listOf(
    NavEntry(CockpitTab.CHART, "Chart", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart),
    NavEntry(CockpitTab.MTF, "MTF", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavEntry(CockpitTab.JOURNAL, "Journal", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavEntry(CockpitTab.ANALYTICS, "Analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics)
)

@Composable
fun BbmaCockpitApp(viewModel: CockpitViewModel = viewModel()) {
    val colors = BbmaTheme.colors
    val context = LocalContext.current

    val config by viewModel.config.collectAsStateWithLifecycle()
    val seed by viewModel.seedState.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val soundOn by viewModel.soundOn.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val filteredTrades by viewModel.filteredTrades.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val savedViews by viewModel.savedViews.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val monteCarlo by viewModel.monteCarlo.collectAsStateWithLifecycle()

    var showControlsSheet by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingTrade by remember { mutableStateOf<JournalTradeEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            val res = snackbarHostState.showSnackbar(
                message = msg.text,
                actionLabel = if (msg.canUndo) "Undo" else null,
                duration = if (msg.canUndo) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed && msg.canUndo) {
                viewModel.undoLastDelete()
            }
        }
    }

    // Zero-permission Storage Access Framework CSV export
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = viewModel.buildCsvContent()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                viewModel.notifyMessage("CSV disimpan")
            }.onFailure {
                viewModel.notifyMessage("Gagal mengekspor CSV")
            }
        }
    }

    BackHandler(enabled = activeTab != CockpitTab.CHART) {
        viewModel.selectTab(CockpitTab.CHART)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                // Subtle ambient terminal glow matching the cockpit prototype
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.gold.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.12f, 0f),
                        radius = size.width * 0.9f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.info.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.1f),
                        radius = size.width * 0.8f
                    )
                )
            }
    ) {
        val isExpanded = maxWidth >= 720.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CockpitHeader(
                    snapshot = snapshot,
                    soundOn = soundOn,
                    onToggleSound = viewModel::toggleSound,
                    onOpenControls = { showControlsSheet = true },
                    onExportCsv = { csvLauncher.launch("bbma_journal.csv") },
                    modifier = Modifier.statusBarsPadding()
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = colors.surf,
                        contentColor = colors.paper
                    ) {
                        navEntries.forEach { entry ->
                            val selected = activeTab == entry.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(entry.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.label
                                    )
                                },
                                label = {
                                    Text(entry.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.onGold,
                                    selectedTextColor = colors.gold,
                                    indicatorColor = colors.gold,
                                    unselectedIconColor = colors.muted,
                                    unselectedTextColor = colors.muted
                                ),
                                modifier = Modifier.testTag("nav_${entry.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = colors.surf,
                        contentColor = colors.paper,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navEntries.forEach { entry ->
                            val selected = activeTab == entry.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(entry.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.label
                                    )
                                },
                                label = {
                                    Text(entry.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.onGold,
                                    selectedTextColor = colors.gold,
                                    indicatorColor = colors.gold,
                                    unselectedIconColor = colors.muted,
                                    unselectedTextColor = colors.muted
                                ),
                                modifier = Modifier.testTag("rail_${entry.tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val currentSnapshot = snapshot
                    if (currentSnapshot == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colors.gold)
                                Text(
                                    text = "Memuat engine BBMA…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                    } else {
                        Crossfade(
                            targetState = activeTab,
                            label = "cockpit_tabs",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = if (isExpanded) 1100.dp else 720.dp)
                        ) { tab ->
                            when (tab) {
                                CockpitTab.CHART -> ChartScreen(
                                    snapshot = currentSnapshot,
                                    config = config,
                                    isPlaying = isPlaying,
                                    isExpanded = isExpanded,
                                    onTogglePlay = viewModel::togglePlay,
                                    onStep = viewModel::stepForward,
                                    onUpdateConfig = viewModel::updateConfig,
                                    onOpenControls = { showControlsSheet = true },
                                    onOpenMtf = { viewModel.selectTab(CockpitTab.MTF) }
                                )

                                CockpitTab.MTF -> MtfPanelsScreen(
                                    snapshot = currentSnapshot,
                                    config = config,
                                    onSwitchTimeframe = { tf ->
                                        viewModel.updateConfig(true) { it.copy(tf = tf) }
                                        viewModel.notifyMessage("TF diubah ke ${tf.label}")
                                    }
                                )

                                CockpitTab.JOURNAL -> JournalScreen(
                                    trades = filteredTrades,
                                    filter = filter,
                                    selectedIds = selectedIds,
                                    savedViews = savedViews,
                                    onFilterChange = viewModel::updateFilter,
                                    onToggleSort = viewModel::toggleSort,
                                    onToggleSelection = viewModel::toggleSelection,
                                    onSelectAll = viewModel::selectAllFiltered,
                                    onClearSelection = viewModel::clearSelection,
                                    onBulkDelete = { viewModel.deleteTrades(selectedIds.toList()) },
                                    onBulkFollow = viewModel::markSelectedFollowed,
                                    onMoveTrade = viewModel::moveTrade,
                                    onSaveView = viewModel::saveCurrentView,
                                    onApplyView = viewModel::applySavedView,
                                    onDeleteView = viewModel::deleteSavedView,
                                    onEditTrade = { tr ->
                                        editingTrade = tr
                                        editorOpen = true
                                    }
                                )

                                CockpitTab.ANALYTICS -> AnalyticsScreen(
                                    analytics = analytics,
                                    monteCarlo = monteCarlo,
                                    onRunMonteCarlo = viewModel::runMonteCarlo
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showControlsSheet) {
        EngineControlsSheet(
            config = config,
            seed = seed,
            onUpdateConfig = viewModel::updateConfig,
            onReset = viewModel::resetDefaults,
            onRandomize = viewModel::randomizeSeed,
            onDismiss = { showControlsSheet = false }
        )
    }

    if (editorOpen) {
        TradeEditorSheet(
            existing = editingTrade,
            defaultSymbol = config.symbol.code,
            defaultTf = config.tf.label,
            defaultTimeMs = snapshot?.lastTimestampMs ?: System.currentTimeMillis(),
            onSave = viewModel::saveTrade,
            onDelete = { id -> viewModel.deleteTrades(listOf(id)) },
            onDismiss = { editorOpen = false }
        )
    }
}
