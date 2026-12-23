package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.CockpitSnapshot
import com.example.engine.EngineConfig
import com.example.engine.FormatUtils
import com.example.engine.MarketSymbol
import com.example.engine.Timeframe
import com.example.ui.components.CandlestickChartCard
import com.example.ui.components.ChartLegendStrip
import com.example.ui.components.EngineControlsContent
import com.example.ui.theme.BbmaTheme
import kotlin.math.roundToInt

@Composable
fun ChartScreen(
    snapshot: CockpitSnapshot,
    config: EngineConfig,
    seed: Int,
    isPlaying: Boolean,
    isExpanded: Boolean,
    onTogglePlay: () -> Unit,
    onStep: () -> Unit,
    onUpdateConfig: (Boolean, (EngineConfig) -> EngineConfig) -> Unit,
    onReset: () -> Unit,
    onRandomize: () -> Unit,
    onOpenMtf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    var controlsExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick Market & Timeframe Selector Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MarketSymbol.entries.forEach { sym ->
                    CompactSelectorChip(
                        label = sym.code,
                        active = config.symbol == sym,
                        accent = colors.gold,
                        onClick = { onUpdateConfig(true) { it.copy(symbol = sym) } },
                        testTag = "sym_chip_${sym.code.lowercase()}"
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(colors.line2)
                )
                Timeframe.executionList.forEach { tf ->
                    CompactSelectorChip(
                        label = tf.label,
                        active = config.tf == tf,
                        accent = colors.info,
                        onClick = { onUpdateConfig(true) { it.copy(tf = tf) } },
                        testTag = "tf_chip_${tf.label.lowercase()}"
                    )
                }
            }
        }

        // Candlestick Chart Canvas
        item {
            CandlestickChartCard(
                snapshot = snapshot,
                config = config,
                modifier = Modifier.height(if (isExpanded) 430.dp else 320.dp)
            )
        }

        // Legend & gesture hint
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    ChartLegendStrip()
                }
                Text(
                    text = "Cubit: zoom · Geser: pan · Ketuk: crosshair · Ketuk 2×: reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.subtle,
                    fontSize = 9.5.sp
                )
            }
        }

        // Replay Transport Bar (Play/Pause + Step + Speed Slider)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surf)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onTogglePlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPlaying) colors.over else colors.gold,
                            contentColor = if (isPlaying) colors.gold else colors.onGold
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onStep,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("step_button")
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.paper)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(stringResource(R.string.action_step), color = colors.paper)
                    }

                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${config.speedBarsPerSec} bar/s",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.gold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Kecepatan",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted
                    )
                    Slider(
                        value = config.speedBarsPerSec.toFloat(),
                        onValueChange = { v ->
                            onUpdateConfig(false) { it.copy(speedBarsPerSec = v.roundToInt().coerceIn(1, 30)) }
                        },
                        valueRange = 1f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.gold,
                            activeTrackColor = colors.gold,
                            inactiveTrackColor = colors.line2
                        ),
                        modifier = Modifier.weight(1f).testTag("replay_speed_slider")
                    )
                }
            }
        }

        // Overlay quick toggles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverlayToggleChip(
                    label = "Sinyal BBMA",
                    checked = config.showSignals,
                    onClick = { onUpdateConfig(false) { it.copy(showSignals = !it.showSignals) } },
                    modifier = Modifier.weight(1f)
                )
                OverlayToggleChip(
                    label = "Fibo + SL/TP",
                    checked = config.showFibo,
                    onClick = { onUpdateConfig(false) { it.copy(showFibo = !it.showFibo) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Signal Summary Grid
        item {
            val sw = snapshot.swPanel
            val ocs = snapshot.ocsPanel
            val swColor = when (sw.confluenceDir) {
                1 -> colors.bull
                -1 -> colors.bearSoft
                else -> colors.muted
            }
            val swText = when (sw.confluenceDir) {
                1 -> "KONFLUENSI BUY"
                -1 -> "KONFLUENSI SELL"
                else -> "Belum ada"
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryMiniCard(
                        title = "SW / KONFLUENSI",
                        value = swText,
                        subtitle = "Gate H1/M15 (${config.swValidBars}b)",
                        accent = swColor,
                        onClick = onOpenMtf,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniCard(
                        title = "CHOP (${ocs.pairing.mainTf.label}→${ocs.pairing.execTf.label})",
                        value = "${FormatUtils.num(ocs.chopValue, 1)} ${if (ocs.isChoppy) "CHOP" else "OK"}",
                        subtitle = FormatUtils.trendText(ocs.mainTrend),
                        accent = if (ocs.isChoppy) colors.bearSoft else colors.bull,
                        onClick = onOpenMtf,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryMiniCard(
                        title = "OCS (${ocs.entryModeLabel})",
                        value = when {
                            ocs.setupBuyActive -> "BUY Siap"
                            ocs.setupSellActive -> "SELL Siap"
                            else -> "Menunggu"
                        },
                        subtitle = when {
                            ocs.setupBuyActive -> ocs.setupBuyText
                            ocs.setupSellActive -> ocs.setupSellText
                            else -> if (ocs.pairing.aligned) "Tidak ada setup aktif" else "Buka ${ocs.pairing.execTf.label}!"
                        },
                        accent = when {
                            ocs.setupBuyActive -> colors.bull
                            ocs.setupSellActive -> colors.bearSoft
                            !ocs.pairing.aligned -> colors.warn
                            else -> colors.muted
                        },
                        onClick = onOpenMtf,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniCard(
                        title = "VERDICT RR",
                        value = ocs.rrVerdictText,
                        subtitle = "Min RR ${FormatUtils.num(config.minRR, 1)} · ${snapshot.life.size} life",
                        accent = when (ocs.rrOk) {
                            true -> colors.bull
                            false -> colors.muted
                            null -> colors.gold
                        },
                        onClick = onOpenMtf,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Inline Collapsible Engine Controls Card (phones only; tablets show side panel)
        if (!isExpanded) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surf)
                        .border(1.dp, if (controlsExpanded) colors.gold else colors.line, RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { controlsExpanded = !controlsExpanded }
                            .padding(horizontal = 12.dp)
                            .testTag("inline_controls_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = colors.gold, modifier = Modifier.size(18.dp))
                            Text(
                                text = "KONTROL ENGINE",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.gold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${config.entryMode.shortLabel} · RR ${FormatUtils.num(config.minRR, 1)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted
                            )
                            Icon(
                                imageVector = if (controlsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (controlsExpanded) "Tutup kontrol" else "Buka kontrol",
                                tint = colors.gold
                            )
                        }
                    }

                    AnimatedVisibility(visible = controlsExpanded) {
                        EngineControlsContent(
                            config = config,
                            seed = seed,
                            onUpdateConfig = onUpdateConfig,
                            onReset = onReset,
                            onRandomize = onRandomize,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Footer disclaimer
        item {
            Text(
                text = stringResource(R.string.disclaimer_footer),
                style = MaterialTheme.typography.bodySmall,
                color = colors.subtle,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun CompactSelectorChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = BbmaTheme.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.18f) else colors.surf)
            .border(1.dp, if (active) accent else colors.line2, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else colors.muted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun OverlayToggleChip(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (checked) colors.bullBg else colors.surf)
            .border(1.dp, if (checked) colors.bull else colors.line2, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (checked) colors.bull else colors.muted, fontWeight = FontWeight.SemiBold)
        Text(if (checked) "ON" else "OFF", style = MaterialTheme.typography.labelSmall, color = if (checked) colors.bull else colors.subtle, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SummaryMiniCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surf)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.width(3.dp).height(44.dp).clip(RoundedCornerShape(2.dp)).background(accent))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.subtle, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
