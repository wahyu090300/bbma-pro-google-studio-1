package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.engine.FormatUtils
import com.example.engine.JournalTrade
import com.example.engine.SavedView
import com.example.ui.theme.BbmaTheme
import com.example.viewmodel.JournalFilterState

@Composable
fun JournalScreen(
    trades: List<JournalTrade>,
    filter: JournalFilterState,
    selectedIds: Set<String>,
    savedViews: List<SavedView>,
    onFilterChange: ((JournalFilterState) -> JournalFilterState) -> Unit,
    onToggleSort: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onBulkDelete: () -> Unit,
    onBulkFollow: () -> Unit,
    onReorderTrade: (Int, Int) -> Unit,
    onSaveView: (String) -> Unit,
    onApplyView: (SavedView) -> Unit,
    onDeleteView: (Int) -> Unit,
    onEditTrade: (JournalTrade?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 82.dp.toPx() }

    var showSaveViewRow by remember { mutableStateOf(false) }
    var viewNameInput by remember { mutableStateOf("") }
    var showViewsMenu by remember { mutableStateOf(false) }

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search & Saved views bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg2)
                    .border(width = 0.5.dp, color = colors.line)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = filter.query,
                        onValueChange = { q -> onFilterChange { it.copy(query = q) } },
                        placeholder = {
                            Text("Cari simbol / setup / catatan…", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (filter.query.isNotEmpty()) {
                                IconButton(onClick = { onFilterChange { it.copy(query = "") } }) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", tint = colors.muted, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.gold,
                            unfocusedBorderColor = colors.line2,
                            focusedTextColor = colors.paper,
                            unfocusedTextColor = colors.paper,
                            cursorColor = colors.gold,
                            focusedContainerColor = colors.surf,
                            unfocusedContainerColor = colors.surf
                        ),
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).testTag("journal_search_input")
                    )

                    Box {
                        IconButton(
                            onClick = { showViewsMenu = true },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.over)
                                .border(1.dp, colors.line2, RoundedCornerShape(8.dp))
                                .testTag("saved_views_menu_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Saved views", tint = colors.gold, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = showViewsMenu, onDismissRequest = { showViewsMenu = false }, containerColor = colors.over) {
                            DropdownMenuItem(
                                text = { Text("+ Simpan view saat ini", color = colors.gold) },
                                onClick = {
                                    showViewsMenu = false
                                    showSaveViewRow = true
                                }
                            )
                            if (savedViews.isEmpty()) {
                                DropdownMenuItem(text = { Text("Belum ada saved views", color = colors.muted) }, onClick = { showViewsMenu = false })
                            } else {
                                savedViews.forEach { sv ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(sv.name, color = colors.paper, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { onDeleteView(sv.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Hapus view", tint = colors.bearSoft, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        },
                                        onClick = {
                                            onApplyView(sv)
                                            showViewsMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showSaveViewRow) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = viewNameInput,
                            onValueChange = { viewNameInput = it },
                            placeholder = { Text("Nama view…", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.gold,
                                unfocusedBorderColor = colors.line2,
                                focusedTextColor = colors.paper,
                                unfocusedTextColor = colors.paper
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            onSaveView(viewNameInput)
                            viewNameInput = ""
                            showSaveViewRow = false
                        }) { Text("Simpan", color = colors.gold, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = { showSaveViewRow = false }) { Text("Batal", color = colors.muted) }
                    }
                }

                // Filter chips row
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CycleFilterChip(
                        label = if (filter.setup.isEmpty()) "Setup: Semua" else "Setup: ${filter.setup}",
                        selected = filter.setup.isNotEmpty(),
                        onClick = {
                            val opts = listOf("", "OCS", "SW", "EXT", "RE")
                            onFilterChange { it.copy(setup = opts[(opts.indexOf(it.setup) + 1) % opts.size]) }
                        }
                    )
                    CycleFilterChip(
                        label = if (filter.dir.isEmpty()) "Arah: Semua" else filter.dir,
                        selected = filter.dir.isNotEmpty(),
                        onClick = {
                            val opts = listOf("", "BUY", "SELL")
                            onFilterChange { it.copy(dir = opts[(opts.indexOf(it.dir) + 1) % opts.size]) }
                        }
                    )
                    CycleFilterChip(
                        label = if (filter.status.isEmpty()) "Status: Semua" else filter.status,
                        selected = filter.status.isNotEmpty(),
                        onClick = {
                            val opts = listOf("", "WIN", "LOSS", "OPEN")
                            onFilterChange { it.copy(status = opts[(opts.indexOf(it.status) + 1) % opts.size]) }
                        }
                    )
                    CycleFilterChip(
                        label = when (filter.followed) { "1" -> "Ikut aturan"; "0" -> "Langgar"; else -> "Disiplin: Semua" },
                        selected = filter.followed.isNotEmpty(),
                        onClick = {
                            val opts = listOf("", "1", "0")
                            onFilterChange { it.copy(followed = opts[(opts.indexOf(it.followed) + 1) % opts.size]) }
                        }
                    )
                }

                // Sort row
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Urut:", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                    val sorts = listOf("time" to "Waktu", "r" to "R", "setup" to "Setup", "status" to "Status", "emotion" to "Emosi", "order" to "Manual")
                    sorts.forEach { (k, label) ->
                        val active = filter.sortKey == k
                        val arrow = if (active) (if (filter.sortDir >= 0) " ↑" else " ↓") else ""
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) colors.gold.copy(alpha = 0.16f) else Color.Transparent)
                                .border(1.dp, if (active) colors.gold else colors.line, RoundedCornerShape(6.dp))
                                .clickable { onToggleSort(k) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("$label$arrow", style = MaterialTheme.typography.labelSmall, color = if (active) colors.gold else colors.muted)
                        }
                    }
                    TextButton(onClick = onSelectAll) {
                        Text(
                            if (selectedIds.size == trades.size && trades.isNotEmpty()) "Batal pilih" else "Pilih semua",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.info
                        )
                    }
                }
            }

            // Bulk action bar
            AnimatedVisibility(visible = selectedIds.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.gold.copy(alpha = 0.12f))
                        .border(1.dp, colors.gold)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${selectedIds.size} dipilih", style = MaterialTheme.typography.labelMedium, color = colors.gold, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onBulkFollow, modifier = Modifier.testTag("bulk_follow_button")) {
                            Text("Ikut aturan", color = colors.bull, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = onBulkDelete, modifier = Modifier.testTag("bulk_delete_button")) {
                            Text("Hapus", color = colors.bearSoft, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = onClearSelection) {
                            Text("Tutup", color = colors.muted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (trades.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = colors.subtle, modifier = Modifier.size(48.dp))
                        Text("Tidak ada trade yang cocok.", style = MaterialTheme.typography.titleMedium, color = colors.muted)
                        Text("Ubah filter pencarian atau tekan + Trade untuk mencatat entry baru.", style = MaterialTheme.typography.bodySmall, color = colors.subtle)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(trades, key = { _, t -> t.id }) { idx, trade ->
                        val isDragging = draggingIndex == idx
                        JournalTradeCard(
                            trade = trade,
                            selected = trade.id in selectedIds,
                            isDragging = isDragging,
                            offsetY = if (isDragging) dragOffsetY else 0f,
                            onToggleSelect = { onToggleSelection(trade.id) },
                            onClick = { onEditTrade(trade) },
                            onDragStart = {
                                draggingIndex = idx
                                dragOffsetY = 0f
                            },
                            onDragDelta = { dy ->
                                dragOffsetY += dy
                                if (dragOffsetY > rowHeightPx && draggingIndex < trades.lastIndex) {
                                    onReorderTrade(draggingIndex, draggingIndex + 1)
                                    draggingIndex++
                                    dragOffsetY -= rowHeightPx
                                } else if (dragOffsetY < -rowHeightPx && draggingIndex > 0) {
                                    onReorderTrade(draggingIndex, draggingIndex - 1)
                                    draggingIndex--
                                    dragOffsetY += rowHeightPx
                                }
                            },
                            onDragEnd = {
                                draggingIndex = -1
                                dragOffsetY = 0f
                            }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onEditTrade(null) },
            containerColor = colors.gold,
            contentColor = colors.onGold,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_trade_fab")
        ) {
            Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_add_trade))
                Text("Trade", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CycleFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = BbmaTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surf,
            labelColor = colors.muted,
            selectedContainerColor = colors.gold.copy(alpha = 0.16f),
            selectedLabelColor = colors.gold
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.line2,
            selectedBorderColor = colors.gold
        )
    )
}

@Composable
private fun JournalTradeCard(
    trade: JournalTrade,
    selected: Boolean,
    isDragging: Boolean,
    offsetY: Float,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val colors = BbmaTheme.colors
    val rColor = when { trade.rResult > 0 -> colors.bull; trade.rResult < 0 -> colors.bearSoft; else -> colors.warn }
    val dirBg = if (trade.dir == "BUY") colors.bullBg else colors.bearBg
    val dirFg = if (trade.dir == "BUY") colors.bull else colors.bearSoft
    val stBg = when (trade.status) { "WIN" -> colors.bullBg; "LOSS" -> colors.bearBg; else -> colors.warnBg }
    val stFg = when (trade.status) { "WIN" -> colors.bull; "LOSS" -> colors.bearSoft; else -> colors.warn }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = offsetY
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
                shadowElevation = if (isDragging) 14f else 0f
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.info.copy(alpha = 0.08f) else colors.surf)
            .border(
                width = if (isDragging) 1.5.dp else 1.dp,
                color = if (isDragging) colors.gold else if (selected) colors.info else colors.line,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("journal_trade_card_${trade.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onToggleSelect() },
            colors = CheckboxDefaults.colors(checkedColor = colors.gold, checkmarkColor = colors.onGold, uncheckedColor = colors.line2)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(trade.symbol, style = MaterialTheme.typography.labelMedium, color = colors.paper, fontWeight = FontWeight.Bold)
                    Text("${trade.tf} · ${trade.setup}", style = MaterialTheme.typography.labelSmall, color = colors.gold)
                    SmallPill(trade.dir, dirBg, dirFg)
                    SmallPill(trade.status, stBg, stFg)
                }
                Text(
                    "${if (trade.rResult > 0) "+" else ""}${FormatUtils.num(trade.rResult)}R",
                    style = MaterialTheme.typography.labelMedium,
                    color = rColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${FormatUtils.tsStr(trade.timeMs)}  E ${FormatUtils.num(trade.entry)}  SL ${FormatUtils.num(trade.sl)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trade.emotion, style = MaterialTheme.typography.labelSmall, color = colors.subtle, fontSize = 9.5.sp)
                    Icon(
                        imageVector = if (trade.followed) Icons.Default.CheckCircle else Icons.Outlined.WarningAmber,
                        contentDescription = if (trade.followed) "Ikut aturan" else "Langgar aturan",
                        tint = if (trade.followed) colors.bull else colors.warn,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (trade.notes.isNotBlank()) {
                Text(trade.notes, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Drag-and-drop grip handle (48dp touch target)
        Box(
            modifier = Modifier
                .size(48.dp)
                .pointerInput(trade.id) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStart() },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount)
                        }
                    )
                }
                .pointerInput(trade.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount.y)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = "Seret untuk ubah urutan",
                tint = if (isDragging) colors.gold else colors.subtle,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SmallPill(text: String, bg: Color, fg: Color) {
    Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold, fontSize = 9.sp)
    }
}
