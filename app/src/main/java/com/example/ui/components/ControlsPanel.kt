package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.BreakTrigger
import com.example.engine.EngineConfig
import com.example.engine.EntryMode
import com.example.engine.FormatUtils
import com.example.engine.MarketSymbol
import com.example.engine.Timeframe
import com.example.ui.theme.BbmaTheme
import kotlin.math.roundToInt

/**
 * Shared Engine Controls content rendered either as an inline collapsible card on phones
 * or as an always-visible side panel on expanded/tablet screens.
 */
@Composable
fun EngineControlsContent(
    config: EngineConfig,
    seed: Int,
    onUpdateConfig: (Boolean, (EngineConfig) -> EngineConfig) -> Unit,
    onReset: () -> Unit,
    onRandomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CtrlSection("Pasar & Timeframe")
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
        CtrlToggle("Auto-pair main TF", config.autoPair) { v ->
            onUpdateConfig(true) { it.copy(autoPair = v) }
        }
        if (!config.autoPair) {
            Text("Main TF (manual)", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Timeframe.mtfList.forEach { tf ->
                    OptionPill(
                        label = tf.label,
                        selected = config.manualMainTf == tf,
                        onClick = { onUpdateConfig(true) { it.copy(manualMainTf = tf) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(color = colors.line)
        CtrlSection("Mode Entry & Break OCS")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            EntryMode.entries.forEach { mode ->
                OptionPill(
                    label = mode.shortLabel,
                    selected = config.entryMode == mode,
                    onClick = { onUpdateConfig(true) { it.copy(entryMode = mode) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            BreakTrigger.entries.forEach { bt ->
                OptionPill(
                    label = "Break ${bt.label}",
                    selected = config.breakTrigger == bt,
                    onClick = { onUpdateConfig(true) { it.copy(breakTrigger = bt) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(color = colors.line)
        CtrlSection("Geometri Risk / Reward")
        CtrlSlider("Min RR", config.minRR, 0.5, 3.0, FormatUtils.num(config.minRR, 1)) { v ->
            val snapped = (v * 10).roundToInt() / 10.0
            onUpdateConfig(true) { it.copy(minRR = snapped) }
        }
        CtrlStepper("TP1 (R)", FormatUtils.num(config.tp1, 1),
            onMinus = { onUpdateConfig(true) { it.copy(tp1 = ((it.tp1 - 0.1).coerceAtLeast(0.5) * 10).roundToInt() / 10.0) } },
            onPlus = { onUpdateConfig(true) { it.copy(tp1 = ((it.tp1 + 0.1).coerceAtMost(6.0) * 10).roundToInt() / 10.0) } }
        )
        CtrlStepper("TP2 (R)", FormatUtils.num(config.tp2, 1),
            onMinus = { onUpdateConfig(true) { it.copy(tp2 = ((it.tp2 - 0.1).coerceAtLeast(0.8) * 10).roundToInt() / 10.0) } },
            onPlus = { onUpdateConfig(true) { it.copy(tp2 = ((it.tp2 + 0.1).coerceAtMost(8.0) * 10).roundToInt() / 10.0) } }
        )
        CtrlStepper("TP3 (R)", FormatUtils.num(config.tp3, 1),
            onMinus = { onUpdateConfig(true) { it.copy(tp3 = ((it.tp3 - 0.1).coerceAtLeast(0.5) * 10).roundToInt() / 10.0) } },
            onPlus = { onUpdateConfig(true) { it.copy(tp3 = ((it.tp3 + 0.1).coerceAtMost(10.0) * 10).roundToInt() / 10.0) } }
        )
        CtrlSlider("Buffer SL (×ATR)", config.slBufferAtr, 0.0, 0.5, FormatUtils.num(config.slBufferAtr, 2)) { v ->
            val snapped = (v * 20).roundToInt() / 20.0
            onUpdateConfig(true) { it.copy(slBufferAtr = snapped) }
        }

        HorizontalDivider(color = colors.line)
        CtrlSection("Filter & State")
        CtrlSlider("Chop batas atas", config.chopMax, 30.0, 100.0, FormatUtils.num(config.chopMax, 1)) { v ->
            val snapped = (v * 10).roundToInt() / 10.0
            onUpdateConfig(true) { it.copy(chopMax = snapped) }
        }
        CtrlSlider("Kekuatan close", config.closeStrength, 0.5, 1.0, FormatUtils.num(config.closeStrength, 2)) { v ->
            val snapped = (v * 20).roundToInt() / 20.0
            onUpdateConfig(true) { it.copy(closeStrength = snapped) }
        }
        CtrlStepper("Cooldown OCS", "${config.cooldownBars}",
            onMinus = { onUpdateConfig(true) { it.copy(cooldownBars = (it.cooldownBars - 1).coerceAtLeast(1)) } },
            onPlus = { onUpdateConfig(true) { it.copy(cooldownBars = (it.cooldownBars + 1).coerceAtMost(40)) } }
        )
        CtrlStepper("Validitas SW (bar)", "${config.swValidBars}",
            onMinus = { onUpdateConfig(true) { it.copy(swValidBars = (it.swValidBars - 1).coerceAtLeast(1)) } },
            onPlus = { onUpdateConfig(true) { it.copy(swValidBars = (it.swValidBars + 1).coerceAtMost(24)) } }
        )
        CtrlToggle("Gate D1 (veto bias)", config.gateD1) { v ->
            onUpdateConfig(false) { it.copy(gateD1 = v) }
        }

        HorizontalDivider(color = colors.line)
        CtrlSection("Tampilan")
        CtrlToggle("Sinyal BBMA", config.showSignals) { v -> onUpdateConfig(false) { it.copy(showSignals = v) } }
        CtrlToggle("Fibo + SL/TP", config.showFibo) { v -> onUpdateConfig(false) { it.copy(showFibo = v) } }
        CtrlToggle("Panel SW", config.showSW) { v -> onUpdateConfig(false) { it.copy(showSW = v) } }
        CtrlToggle("Panel OCS", config.showOCS) { v -> onUpdateConfig(false) { it.copy(showOCS = v) } }
        CtrlToggle("Radar 4-pairing", config.showRadar) { v -> onUpdateConfig(false) { it.copy(showRadar = v) } }
        CtrlToggle("Tabel Lifecycle", config.showLife) { v -> onUpdateConfig(false) { it.copy(showLife = v) } }

        HorizontalDivider(color = colors.line)
        CtrlSection("Replay & Seed (#$seed)")
        CtrlSlider("Kecepatan (bar/s)", config.speedBarsPerSec.toDouble(), 1.0, 30.0, "${config.speedBarsPerSec}") { v ->
            onUpdateConfig(false) { it.copy(speedBarsPerSec = v.roundToInt().coerceIn(1, 30)) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.weight(1f).height(48.dp).testTag("reset_engine_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onRandomize,
                modifier = Modifier.weight(1f).height(48.dp).testTag("randomize_seed_button")
            ) {
                Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Random", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CtrlSection(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = BbmaTheme.colors.gold,
        letterSpacing = 1.2.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun CtrlToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = BbmaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.paper)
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
fun CtrlSlider(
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
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.paper)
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
private fun CtrlStepper(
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
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.paper)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinus) {
                Icon(Icons.Default.Remove, contentDescription = "Kurangi $label", tint = colors.gold, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .width(52.dp)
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
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.gold else colors.muted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            fontSize = 10.sp
        )
    }
}
