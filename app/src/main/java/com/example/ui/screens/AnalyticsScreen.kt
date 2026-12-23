package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.AnalyticsSummary
import com.example.engine.BreakdownRow
import com.example.engine.FormatUtils
import com.example.engine.MonteCarloResult
import com.example.ui.theme.BbmaTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    analytics: AnalyticsSummary,
    monteCarlo: MonteCarloResult?,
    onRunMonteCarlo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Cards grid (3 rows x 2 cols)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        title = "Trades",
                        value = "${analytics.totalClosed}",
                        subtitle = "closed",
                        accent = colors.gold,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Win rate",
                        value = "${FormatUtils.num(analytics.winRate, 1)}%",
                        subtitle = "breakeven ${FormatUtils.num(analytics.breakevenRate, 1)}%",
                        accent = if (analytics.winRate >= analytics.breakevenRate) colors.bull else colors.bear,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        title = "Expectancy",
                        value = "${FormatUtils.num(analytics.expectancyR)}R",
                        subtitle = "per trade",
                        accent = if (analytics.expectancyR > 0) colors.bull else colors.bear,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Profit factor",
                        value = FormatUtils.num(analytics.profitFactor),
                        subtitle = "gross+ / gross−",
                        accent = if (analytics.profitFactor > 1.0) colors.bull else colors.bear,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        title = "Max DD",
                        value = "${FormatUtils.num(analytics.maxDrawdownR)}R",
                        subtitle = "peak-to-trough",
                        accent = colors.bear,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Avg win",
                        value = "${FormatUtils.num(analytics.avgWinR)}R",
                        subtitle = "avg loss ${FormatUtils.num(analytics.avgLossR)}R",
                        accent = colors.info,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Equity Curve
        item {
            CockpitPanelCard(title = "Equity Curve", tag = "cumulative R", headerGold = true) {
                EquityCurveCanvas(
                    points = analytics.equityPoints,
                    labels = analytics.equityLabels,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .padding(10.dp)
                )
            }
        }

        // Monte Carlo Runner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.over)
                    .border(1.dp, colors.line2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = onRunMonteCarlo,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.gold,
                            contentColor = colors.onGold
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("monte_carlo_button")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Monte Carlo (1000 run)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (analytics.totalClosed >= 20) "Siap (${analytics.totalClosed})" else "${analytics.totalClosed}/20",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (analytics.totalClosed >= 20) colors.bull else colors.warn
                    )
                }
                val mcText = monteCarlo?.let {
                    "median ${FormatUtils.num(it.medianR, 1)}R · p5 ${FormatUtils.num(it.p5R, 1)}R · p95 ${FormatUtils.num(it.p95R, 1)}R · P(DD≥20R)=${FormatUtils.num(it.probDd20Pct, 1)}%"
                } ?: if (analytics.totalClosed < 20) {
                    "Butuh ≥20 trade closed untuk menjalankan simulasi Monte Carlo."
                } else {
                    "Tekan tombol untuk menjalankan 1000 simulasi × 100 trade."
                }
                Text(
                    text = mcText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.info
                )
            }
        }

        // Breakdown Panels
        item {
            BreakdownCard("Per Setup", analytics.bySetup)
        }
        item {
            BreakdownCard("Per Emosi", analytics.byEmotion)
        }
        item {
            BreakdownCard("Disiplin vs Hasil", analytics.byDiscipline)
        }

        item {
            Text(
                text = stringResource(R.string.disclaimer_footer),
                style = MaterialTheme.typography.bodySmall,
                color = colors.subtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    Row(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.over)
            .border(1.dp, colors.line2, RoundedCornerShape(10.dp))
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(accent)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                letterSpacing = 1.sp
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.labelMedium.fontFamily),
                color = colors.paper,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.subtle,
                fontSize = 9.5.sp
            )
        }
    }
}

@Composable
private fun EquityCurveCanvas(
    points: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    val density = LocalDensity.current
    var focusIdx by remember { mutableStateOf<Int?>(null) }

    val labelPaint = remember(colors.muted) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.muted.toArgb()
            typeface = Typeface.MONOSPACE
            textSize = with(density) { 9.5.sp.toPx() }
        }
    }

    Box(modifier = modifier) {
        if (points.size < 2) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Belum ada data trade closed", style = MaterialTheme.typography.labelMedium, color = colors.muted)
            }
            return@Box
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points.size) {
                    detectTapGestures { pos ->
                        val ratio = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val idx = (ratio * (points.size - 1)).roundToInt()
                        focusIdx = if (focusIdx == idx) null else idx
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val pad = 12.dp.toPx()
            val mn = min(0.0, points.minOrNull() ?: 0.0)
            val mx = max(0.0, points.maxOrNull() ?: 1.0)
            val span = (mx - mn).takeIf { it > 0.0 } ?: 1.0

            fun xOf(i: Int) = pad + i * (w - 2 * pad) / max(1, points.size - 1)
            fun yOf(v: Double) = (h - pad - ((v - mn) / span) * (h - 2 * pad)).toFloat()

            // Zero line
            val yZero = yOf(0.0)
            drawLine(
                color = colors.line2,
                start = Offset(pad, yZero),
                end = Offset(w - pad, yZero),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
            )

            val strokePath = Path()
            points.forEachIndexed { i, v ->
                val x = xOf(i)
                val y = yOf(v)
                if (i == 0) strokePath.moveTo(x, y) else strokePath.lineTo(x, y)
            }

            val areaPath = Path().apply {
                addPath(strokePath)
                lineTo(xOf(points.lastIndex), h - pad)
                lineTo(xOf(0), h - pad)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    listOf(colors.gold.copy(alpha = 0.28f), colors.gold.copy(alpha = 0f))
                )
            )

            drawPath(
                path = strokePath,
                brush = Brush.horizontalGradient(listOf(colors.gold, colors.info, colors.bull)),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )

            drawContext.canvas.nativeCanvas.drawText(
                "max ${FormatUtils.num(mx, 1)}R",
                pad,
                pad + 2.dp.toPx(),
                labelPaint
            )
            drawContext.canvas.nativeCanvas.drawText(
                "min ${FormatUtils.num(mn, 1)}R",
                pad,
                h - 2.dp.toPx(),
                labelPaint
            )

            focusIdx?.let { fi ->
                if (fi in points.indices) {
                    val fx = xOf(fi)
                    val fy = yOf(points[fi])
                    drawLine(colors.gold.copy(alpha = 0.5f), Offset(fx, pad), Offset(fx, h - pad), 1.dp.toPx())
                    drawCircle(colors.gold, radius = 4.5.dp.toPx(), center = Offset(fx, fy))
                }
            }
        }

        focusIdx?.let { fi ->
            if (fi in points.indices) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.bg.copy(alpha = 0.9f))
                        .border(1.dp, colors.gold, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "#$fi ${labels.getOrElse(fi) { "" }}: ${FormatUtils.num(points[fi])}R",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.gold
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(title: String, rows: List<BreakdownRow>) {
    val colors = BbmaTheme.colors
    CockpitPanelCard(title = title, headerGold = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.over.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(1.4f))
            Text("N", style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
            Text("WR", style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
            Text("EXP R", style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
        }
        if (rows.isEmpty()) {
            Text(
                text = "Belum ada data",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(12.dp)
            )
        } else {
            rows.forEachIndexed { idx, r ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(r.label, style = MaterialTheme.typography.labelMedium, color = colors.paper, modifier = Modifier.weight(1.4f))
                    Text("${r.count}", style = MaterialTheme.typography.labelMedium, color = colors.muted, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                    Text(
                        if (r.count == 0) "—" else "${FormatUtils.num(r.winRate, 0)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.paper,
                        modifier = Modifier.weight(0.8f),
                        textAlign = TextAlign.End
                    )
                    Text(
                        if (r.count == 0) "—" else FormatUtils.num(r.expectancyR),
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            r.count == 0 -> colors.muted
                            r.expectancyR > 0 -> colors.bull
                            else -> colors.bearSoft
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(0.9f),
                        textAlign = TextAlign.End
                    )
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = colors.line, thickness = 1.dp)
                }
            }
        }
    }
}
