package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.CockpitSnapshot
import com.example.engine.EngineConfig
import com.example.engine.FormatUtils
import com.example.engine.Timeframe
import com.example.ui.theme.BbmaTheme

@Composable
fun MtfPanelsScreen(
    snapshot: CockpitSnapshot,
    config: EngineConfig,
    onSwitchTimeframe: (Timeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (config.showSW) {
            item {
                CockpitPanelCard(title = "SW / BBMA MTF", tag = "swing") {
                    PanelTableHeader(listOf("TF" to 0.7f, "Tren EMA50" to 1.2f, "Sinyal (umur)" to 1.6f))
                    snapshot.swPanel.rows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(row.tfLabel, style = MaterialTheme.typography.labelMedium, color = colors.paper, modifier = Modifier.weight(0.7f))
                            StatusCell(FormatUtils.trendText(row.trend), row.trend, Modifier.weight(1.2f))
                            Spacer(modifier = Modifier.width(6.dp))
                            StatusCell(row.signalText, row.signalDir, Modifier.weight(1.6f))
                        }
                        if (idx < snapshot.swPanel.rows.lastIndex) HorizontalDivider(color = colors.line)
                    }

                    val (verdictText, vBg, vFg) = when (snapshot.swPanel.confluenceDir) {
                        1 -> Triple("SW/ KONFLUENSI BUY", colors.bullBg, colors.bull)
                        -1 -> Triple("SW/ KONFLUENSI SELL", colors.bearBg, colors.bearSoft)
                        else -> Triple("SW/ Konfluensi: belum ada", colors.neutralBg, colors.muted)
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().background(vBg).padding(vertical = 8.dp, horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(verdictText, style = MaterialTheme.typography.labelLarge, color = vFg, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    }
                    Text(
                        text = snapshot.swPanel.gateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                        modifier = Modifier.fillMaxWidth().border(0.5.dp, colors.line).padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (config.showOCS) {
            item {
                val o = snapshot.ocsPanel
                CockpitPanelCard(title = "OCS / Panel", tag = "scalp") {
                    OcsKvRow(
                        "Main → Eksekusi",
                        o.pairText,
                        if (o.pairing.aligned) colors.bull else colors.warn,
                        if (o.pairing.aligned) colors.bullBg else colors.warnBg
                    )
                    OcsKvRow("Mode Entry", o.entryModeLabel, colors.gold, colors.gold.copy(alpha = 0.14f))
                    OcsKvRow(
                        "Tren filter (${o.pairing.mainTf.label})",
                        FormatUtils.trendText(o.mainTrend),
                        trendFg(o.mainTrend),
                        trendBg(o.mainTrend)
                    )
                    OcsKvRow(
                        "Chop",
                        "${FormatUtils.num(o.chopValue, 1)} ${if (o.isChoppy) "CHOP" else "OK"}",
                        if (o.isChoppy) colors.bearSoft else colors.bull,
                        if (o.isChoppy) colors.bearBg else colors.bullBg
                    )
                    OcsKvRow("Setup Buy", o.setupBuyText, if (o.setupBuyActive) colors.bull else colors.muted, if (o.setupBuyActive) colors.bullBg else colors.neutralBg)
                    OcsKvRow("Setup Sell", o.setupSellText, if (o.setupSellActive) colors.bearSoft else colors.muted, if (o.setupSellActive) colors.bearBg else colors.neutralBg)
                    OcsKvRow(
                        "Entry terakhir",
                        o.lastEntryText,
                        if (o.lastEntryRejected) colors.muted else trendFg(o.lastEntryDir),
                        if (o.lastEntryRejected) colors.neutralBg else trendBg(o.lastEntryDir)
                    )
                    OcsKvRow("SL / TP1", o.slTp1Text, colors.paper, Color.Transparent)
                    OcsKvRow(
                        "Verdict RR",
                        o.rrVerdictText,
                        when (o.rrOk) { true -> colors.bull; false -> colors.muted; null -> colors.muted },
                        when (o.rrOk) { true -> colors.bullBg; false -> colors.neutralBg; null -> colors.neutralBg },
                        isLast = true
                    )
                }
            }
        }

        if (config.showRadar) {
            item {
                CockpitPanelCard(title = "Radar 4-Pairing", tag = "peta") {
                    PanelTableHeader(listOf("Pairing" to 1.0f, "Tren Main" to 1.2f, "Status" to 1.1f))
                    snapshot.radarRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchTimeframe(row.execTf) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("radar_pair_${row.execTf.label.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(row.pairLabel, style = MaterialTheme.typography.labelMedium, color = colors.paper, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.0f))
                            StatusCell(FormatUtils.trendText(row.mainTrend), row.mainTrend, Modifier.weight(1.2f))
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (row.isActive) colors.bullBg else colors.neutralBg)
                                    .border(1.dp, if (row.isActive) colors.bull.copy(alpha = 0.5f) else colors.line, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (row.isActive) "AKTIF" else "buka ${row.execTf.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.isActive) colors.bull else colors.info,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (idx < snapshot.radarRows.lastIndex) HorizontalDivider(color = colors.line)
                    }
                }
            }
        }

        if (config.showLife) {
            item {
                CockpitPanelCard(title = "OCS / Lifecycle", tag = "hakim waktu") {
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier.background(colors.over).padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LifeCell("#", 48.dp, colors.muted, true)
                            LifeCell("WAKTU", 88.dp, colors.muted, true)
                            LifeCell("MODE", 56.dp, colors.muted, true)
                            LifeCell("ARAH", 54.dp, colors.muted, true)
                            LifeCell("ENTRY", 78.dp, colors.muted, true)
                            LifeCell("SL", 78.dp, colors.muted, true)
                            LifeCell("TP1", 78.dp, colors.muted, true)
                            LifeCell("TP2", 78.dp, colors.muted, true)
                            LifeCell("TP3", 78.dp, colors.muted, true)
                            LifeCell("STATUS", 160.dp, colors.muted, true)
                        }
                        if (snapshot.life.isEmpty()) {
                            Box(modifier = Modifier.width(718.dp).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada sinyal lifecycle", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                            }
                        } else {
                            snapshot.life.forEachIndexed { idx, t ->
                                val statusText = when {
                                    !t.ok -> "RR<MIN (${FormatUtils.num(t.rrBest, 1)})"
                                    t.hits.isNotEmpty() -> t.hits.joinToString(" › ") { "${it.name}HIT ${FormatUtils.tsStr(it.t)}" }
                                    else -> t.status
                                }
                                val stColor = when {
                                    !t.ok -> colors.muted
                                    t.status == "SLHIT" || t.status == "EXPIRED" -> colors.bearSoft
                                    t.status == "ACTIVE" -> colors.warn
                                    else -> colors.bull
                                }
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LifeCell("#${t.id}", 48.dp, if (t.ok) colors.gold else colors.muted)
                                    LifeCell(FormatUtils.tsStr(t.entryTime), 88.dp, if (t.ok) colors.paper else colors.muted)
                                    LifeCell(t.entryMode.shortLabel, 56.dp, colors.info)
                                    LifeCell(if (t.dir == 1) "BUY" else "SELL", 54.dp, if (!t.ok) colors.muted else if (t.dir == 1) colors.bull else colors.bearSoft, true)
                                    LifeCell(FormatUtils.num(t.entry), 78.dp, if (t.ok) colors.paper else colors.muted)
                                    LifeCell(FormatUtils.num(t.sl), 78.dp, if (t.ok) colors.bearSoft else colors.muted)
                                    LifeCell(FormatUtils.num(t.tp1), 78.dp, if (t.ok) colors.bull else colors.muted)
                                    LifeCell(FormatUtils.num(t.tp2), 78.dp, if (t.ok) colors.bull else colors.muted)
                                    LifeCell(FormatUtils.num(t.tp3), 78.dp, if (t.ok) colors.bull else colors.muted)
                                    LifeCell(statusText, 160.dp, stColor, true)
                                }
                                if (idx < snapshot.life.lastIndex) HorizontalDivider(color = colors.line)
                            }
                        }
                    }
                }
            }
        }

        if (!config.showSW && !config.showOCS && !config.showRadar && !config.showLife) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surf).border(1.dp, colors.line, RoundedCornerShape(12.dp)).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Semua panel MTF disembunyikan. Aktifkan melalui Kontrol Engine.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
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
fun CockpitPanelCard(
    title: String,
    tag: String? = null,
    headerGold: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = BbmaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(colors.surf, colors.bg2)))
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (headerGold) Brush.horizontalGradient(listOf(colors.surf2, colors.over))
                    else Brush.horizontalGradient(listOf(colors.royal, colors.royalDark))
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title.uppercase(), style = MaterialTheme.typography.titleSmall, color = if (headerGold) colors.gold else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (tag != null) Text(tag, style = MaterialTheme.typography.labelSmall, color = if (headerGold) colors.muted else Color.White.copy(alpha = 0.85f))
        }
        content()
    }
}

@Composable
private fun PanelTableHeader(cols: List<Pair<String, Float>>) {
    val colors = BbmaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().background(colors.over.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cols.forEach { (label, weight) ->
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(weight), maxLines = 1)
        }
    }
}

@Composable
private fun StatusCell(text: String, dir: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(5.dp)).background(trendBg(dir)).padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = trendFg(dir), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun OcsKvRow(key: String, value: String, valFg: Color, valBg: Color, isLast: Boolean = false) {
    val colors = BbmaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(key, style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(0.95f))
        Box(
            modifier = Modifier.weight(1.3f).clip(RoundedCornerShape(5.dp)).background(valBg).padding(horizontal = 7.dp, vertical = 4.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(value, style = MaterialTheme.typography.labelSmall, color = valFg, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
        }
    }
    if (!isLast) HorizontalDivider(color = colors.line)
}

@Composable
private fun LifeCell(text: String, width: Dp, color: Color, bold: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(width).padding(end = 6.dp)
    )
}

@Composable
private fun trendFg(dir: Int): Color = when (dir) {
    1 -> BbmaTheme.colors.bull
    -1 -> BbmaTheme.colors.bearSoft
    else -> BbmaTheme.colors.muted
}

@Composable
private fun trendBg(dir: Int): Color = when (dir) {
    1 -> BbmaTheme.colors.bullBg
    -1 -> BbmaTheme.colors.bearBg
    else -> BbmaTheme.colors.neutralBg
}
