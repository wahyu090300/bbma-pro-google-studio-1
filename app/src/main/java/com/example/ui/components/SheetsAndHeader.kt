package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.JournalTradeEntity
import com.example.engine.CockpitSnapshot
import com.example.engine.EngineConfig
import com.example.engine.FormatUtils
import com.example.engine.MarketSymbol
import com.example.engine.Timeframe
import com.example.ui.theme.BbmaTheme
import kotlin.math.roundToInt

@Composable
fun CockpitHeader(
    snapshot: CockpitSnapshot?,
    soundOn: Boolean,
    onToggleSound: () -> Unit,
    onOpenControls: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(listOf(colors.surf, colors.surf2))
            )
            .border(width = 0.5.dp, color = colors.line)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.ic_bbma_cockpit_fg_1798023859272),
                contentDescription = stringResource(R.string.cd_brand_logo),
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, colors.gold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.paper, fontWeight = FontWeight.ExtraBold)) {
                            append("BBMA ")
                        }
                        withStyle(SpanStyle(color = colors.gold, fontWeight = FontWeight.ExtraBold)) {
                            append("COCKPIT")
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "OA + OCS · MTF Engine",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                    fontSize = 9.5.sp
                )
            }
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier.testTag("sound_toggle_button")
            ) {
                Icon(
                    imageVector = if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = stringResource(R.string.cd_sound_toggle),
                    tint = if (soundOn) colors.bull else colors.muted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenControls,
                modifier = Modifier.testTag("open_controls_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = stringResource(R.string.cd_engine_controls),
                    tint = colors.gold,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onExportCsv,
                modifier = Modifier.testTag("export_csv_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = stringResource(R.string.cd_export_csv),
                    tint = colors.info,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Ticker strip
        if (snapshot != null) {
            val isUp = snapshot.priceChange >= 0.0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = snapshot.symbol.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.gold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = FormatUtils.num(snapshot.lastPrice),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.paper,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${if (isUp) "+" else ""}${FormatUtils.num(snapshot.priceChange)} (${if (isUp) "+" else ""}${FormatUtils.num(snapshot.priceChangePct)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUp) colors.bull else colors.bearSoft
                    )
                }
                Text(
                    text = "${FormatUtils.tsStr(snapshot.lastTimestampMs)} UTC",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                    fontSize = 9.5.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineControlsSheet(
    config: EngineConfig,
    seed: Int,
    onUpdateConfig: (Boolean, (EngineConfig) -> EngineConfig) -> Unit,
    onReset: () -> Unit,
    onRandomize: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = BbmaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surf,
        contentColor = colors.paper
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ENGINE CONTROLS",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.gold,
                    letterSpacing = 1.6.sp
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = colors.muted)
                }
            }

            SectionTitle("Pasar & Timeframe")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MarketSymbol.entries.forEach { sym ->
                    OptionPill(
                        label = sym.code,
                        selected = config.symbol == sym,
                        onClick = { onUpdateConfig(true) { it.copy(symbol = sym) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Timeframe.executionList.forEach { tf ->
                    OptionPill(
                        label = tf.label,
                        selected = config.tf == tf,
                        onClick = { onUpdateConfig(true) { it.copy(tf = tf) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            ToggleRow("Auto-pair main TF", config.autoPair) { v ->
                onUpdateConfig(true) { it.copy(autoPair = v) }
            }

            HorizontalDivider(color = colors.line)
            SectionTitle("Geometri Risk / Reward")
            SliderRow("Min RR", config.minRR, 0.5, 3.0, FormatUtils.num(config.minRR, 1)) { v ->
                val snapped = (v * 10).roundToInt() / 10.0
                onUpdateConfig(true) { it.copy(minRR = snapped) }
            }
            StepperRow("TP1 (R)", FormatUtils.num(config.tp1, 1),
                onMinus = { onUpdateConfig(true) { it.copy(tp1 = ((it.tp1 - 0.1).coerceAtLeast(0.5) * 10).roundToInt() / 10.0) } },
                onPlus = { onUpdateConfig(true) { it.copy(tp1 = ((it.tp1 + 0.1).coerceAtMost(6.0) * 10).roundToInt() / 10.0) } }
            )
            StepperRow("TP2 (R)", FormatUtils.num(config.tp2, 1),
                onMinus = { onUpdateConfig(true) { it.copy(tp2 = ((it.tp2 - 0.1).coerceAtLeast(0.8) * 10).roundToInt() / 10.0) } },
                onPlus = { onUpdateConfig(true) { it.copy(tp2 = ((it.tp2 + 0.1).coerceAtMost(8.0) * 10).roundToInt() / 10.0) } }
            )
            StepperRow("TP3 (R)", FormatUtils.num(config.tp3, 1),
                onMinus = { onUpdateConfig(true) { it.copy(tp3 = ((it.tp3 - 0.1).coerceAtLeast(1.0) * 10).roundToInt() / 10.0) } },
                onPlus = { onUpdateConfig(true) { it.copy(tp3 = ((it.tp3 + 0.1).coerceAtMost(10.0) * 10).roundToInt() / 10.0) } }
            )
            SliderRow("Buffer SL (×ATR)", config.slBufferAtr, 0.0, 0.5, FormatUtils.num(config.slBufferAtr, 2)) { v ->
                val snapped = (v * 20).roundToInt() / 20.0
                onUpdateConfig(true) { it.copy(slBufferAtr = snapped) }
            }

            HorizontalDivider(color = colors.line)
            SectionTitle("Filter & State")
            SliderRow("Chop batas atas", config.chopMax, 30.0, 100.0, FormatUtils.num(config.chopMax, 1)) { v ->
                val snapped = (v * 10).roundToInt() / 10.0
                onUpdateConfig(true) { it.copy(chopMax = snapped) }
            }
            SliderRow("Kekuatan close", config.closeStrength, 0.5, 1.0, FormatUtils.num(config.closeStrength, 2)) { v ->
                val snapped = (v * 20).roundToInt() / 20.0
                onUpdateConfig(true) { it.copy(closeStrength = snapped) }
            }
            StepperRow("Cooldown OCS", "${config.cooldownBars}",
                onMinus = { onUpdateConfig(true) { it.copy(cooldownBars = (it.cooldownBars - 1).coerceAtLeast(1)) } },
                onPlus = { onUpdateConfig(true) { it.copy(cooldownBars = (it.cooldownBars + 1).coerceAtMost(40)) } }
            )
            StepperRow("Validitas SW (bar)", "${config.swValidBars}",
                onMinus = { onUpdateConfig(true) { it.copy(swValidBars = (it.swValidBars - 1).coerceAtLeast(1)) } },
                onPlus = { onUpdateConfig(true) { it.copy(swValidBars = (it.swValidBars + 1).coerceAtMost(24)) } }
            )
            ToggleRow("Gate D1 (veto bias)", config.gateD1) { v ->
                onUpdateConfig(false) { it.copy(gateD1 = v) }
            }

            HorizontalDivider(color = colors.line)
            SectionTitle("Tampilan")
            ToggleRow("Sinyal BBMA", config.showSignals) { v -> onUpdateConfig(false) { it.copy(showSignals = v) } }
            ToggleRow("Fibo + SL/TP", config.showFibo) { v -> onUpdateConfig(false) { it.copy(showFibo = v) } }
            ToggleRow("Panel SW", config.showSW) { v -> onUpdateConfig(false) { it.copy(showSW = v) } }
            ToggleRow("Panel OCS", config.showOCS) { v -> onUpdateConfig(false) { it.copy(showOCS = v) } }
            ToggleRow("Radar 4-pairing", config.showRadar) { v -> onUpdateConfig(false) { it.copy(showRadar = v) } }
            ToggleRow("Tabel Lifecycle", config.showLife) { v -> onUpdateConfig(false) { it.copy(showLife = v) } }

            HorizontalDivider(color = colors.line)
            SectionTitle("Replay & Seed (#$seed)")
            SliderRow("Kecepatan (bar/s)", config.speedBarsPerSec.toDouble(), 1.0, 30.0, "${config.speedBarsPerSec}") { v ->
                onUpdateConfig(false) { it.copy(speedBarsPerSec = v.roundToInt().coerceIn(1, 30)) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f).testTag("reset_engine_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset")
                }
                OutlinedButton(
                    onClick = onRandomize,
                    modifier = Modifier.weight(1f).testTag("randomize_seed_button")
                ) {
                    Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Randomize")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeEditorSheet(
    existing: JournalTradeEntity?,
    defaultSymbol: String,
    defaultTf: String,
    defaultTimeMs: Long,
    onSave: (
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
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = BbmaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var timeText by remember(existing) { mutableStateOf(FormatUtils.tsStr(existing?.timeMs ?: defaultTimeMs)) }
    var symbol by remember(existing) { mutableStateOf(existing?.symbol ?: defaultSymbol) }
    var tf by remember(existing) { mutableStateOf(existing?.tf ?: defaultTf) }
    var setup by remember(existing) { mutableStateOf(existing?.setup ?: "OCS") }
    var dir by remember(existing) { mutableStateOf(existing?.dir ?: "BUY") }
    var entry by remember(existing) { mutableStateOf(existing?.entry?.toString() ?: "") }
    var sl by remember(existing) { mutableStateOf(existing?.sl?.toString() ?: "") }
    var exit by remember(existing) { mutableStateOf(existing?.exitPrice?.toString() ?: "") }
    var rVal by remember(existing) { mutableStateOf(existing?.rResult?.toString() ?: "") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "OPEN") }
    var emotion by remember(existing) { mutableStateOf(existing?.emotion ?: "Tenang") }
    var followed by remember(existing) { mutableStateOf(existing?.followed ?: true) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surf,
        contentColor = colors.paper
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "TRADE BARU" else "EDIT TRADE",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.gold,
                    letterSpacing = 1.4.sp
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = colors.muted)
                }
            }

            EditorField("Waktu (MM-dd HH:mm)", timeText, onValueChange = { timeText = it })

            Text("Simbol", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("XAUUSD", "BTCUSD", "AAPL").forEach { s ->
                    OptionPill(s, symbol == s, { symbol = s }, Modifier.weight(1f))
                }
            }

            Text("Timeframe", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("M1", "M5", "M15", "H1").forEach { t ->
                    OptionPill(t, tf == t, { tf = t }, Modifier.weight(1f))
                }
            }

            Text("Setup", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("OCS", "SW", "EXT", "RE").forEach { s ->
                    OptionPill(s, setup == s, { setup = s }, Modifier.weight(1f))
                }
            }

            Text("Arah & Status", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("BUY", "SELL").forEach { d ->
                    OptionPill(d, dir == d, { dir = d }, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.width(6.dp))
                listOf("WIN", "LOSS", "OPEN").forEach { st ->
                    OptionPill(st, status == st, { status = st }, Modifier.weight(1f))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorField("Entry", entry, { entry = it }, KeyboardType.Decimal, Modifier.weight(1f))
                EditorField("SL", sl, { sl = it }, KeyboardType.Decimal, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorField("Exit / TP", exit, { exit = it }, KeyboardType.Decimal, Modifier.weight(1f))
                EditorField("Result R", rVal, { rVal = it }, KeyboardType.Decimal, Modifier.weight(1f))
            }

            Text("Emosi", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Tenang", "FOMO", "Ragu", "Balas Dendam").forEach { emo ->
                    OptionPill(
                        label = if (emo == "Balas Dendam") "Dendam" else emo,
                        selected = emotion == emo,
                        onClick = { emotion = emo },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            ToggleRow("Ikut aturan?", followed) { followed = it }
            EditorField("Catatan", notes, { notes = it })

            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onSave(existing?.id, timeText, symbol, tf, setup, dir, entry, sl, exit, rVal, status, emotion, followed, notes)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.gold, contentColor = colors.onGold),
                    modifier = Modifier.weight(1f).testTag("save_trade_button")
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
                if (existing != null) {
                    Button(
                        onClick = {
                            onDelete(existing.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.bear, contentColor = colors.paper),
                        modifier = Modifier.testTag("delete_trade_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_delete))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = BbmaTheme.colors.muted,
        letterSpacing = 1.4.sp
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = BbmaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.paper)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.bull,
                checkedTrackColor = colors.bullBg,
                checkedBorderColor = colors.bull,
                uncheckedThumbColor = colors.muted,
                uncheckedTrackColor = colors.over,
                uncheckedBorderColor = colors.line2
            )
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Double,
    minVal: Double,
    maxVal: Double,
    displayValue: String,
    onValueChange: (Double) -> Unit
) {
    val colors = BbmaTheme.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.paper)
            Text(displayValue, style = MaterialTheme.typography.labelMedium, color = colors.gold)
        }
        Slider(
            value = value.toFloat().coerceIn(minVal.toFloat(), maxVal.toFloat()),
            onValueChange = { onValueChange(it.toDouble()) },
            valueRange = minVal.toFloat()..maxVal.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = colors.gold,
                activeTrackColor = colors.gold,
                inactiveTrackColor = colors.line2
            )
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val colors = BbmaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.paper)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinus) {
                Icon(Icons.Default.Remove, contentDescription = "Kurangi $label", tint = colors.gold, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.bg2)
                    .border(1.dp, colors.line2, RoundedCornerShape(6.dp))
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(valueText, style = MaterialTheme.typography.labelMedium, color = colors.gold)
            }
            IconButton(onClick = onPlus) {
                Icon(Icons.Default.Add, contentDescription = "Tambah $label", tint = colors.gold, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.gold.copy(alpha = 0.18f) else colors.bg2)
            .border(1.dp, if (selected) colors.gold else colors.line2, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.gold else colors.muted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun EditorField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.labelMedium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.gold,
            unfocusedBorderColor = colors.line2,
            focusedLabelColor = colors.gold,
            unfocusedLabelColor = colors.muted,
            focusedTextColor = colors.paper,
            unfocusedTextColor = colors.paper,
            focusedContainerColor = colors.bg2,
            unfocusedContainerColor = colors.bg2
        ),
        modifier = modifier.fillMaxWidth()
    )
}
