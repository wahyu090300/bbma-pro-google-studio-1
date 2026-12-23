package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CockpitSnapshot
import com.example.engine.CoreSignals
import com.example.engine.EngineConfig
import com.example.engine.FormatUtils
import com.example.ui.theme.BbmaTheme
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CandlestickChartCard(
    snapshot: CockpitSnapshot,
    config: EngineConfig,
    modifier: Modifier = Modifier
) {
    val colors = BbmaTheme.colors
    val density = LocalDensity.current

    var visibleBars by remember { mutableIntStateOf(78) }
    var barOffset by remember { mutableIntStateOf(0) }
    var panRemainderPx by remember { mutableFloatStateOf(0f) }
    var crossPos by remember { mutableStateOf<Offset?>(null) }
    var canvasWidthPx by remember { mutableFloatStateOf(1f) }

    val core = snapshot.core
    val totalBars = core.size
    val clampedBars = visibleBars.coerceIn(28, min(260, max(28, totalBars)))
    val maxOffset = max(0, totalBars - clampedBars)
    val clampedOffset = barOffset.coerceIn(0, maxOffset)
    val endIdx = (totalBars - clampedOffset).coerceIn(min(clampedBars, totalBars), totalBars)
    val startIdx = max(0, endIdx - clampedBars)

    val textPaint = remember(colors.subtle) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.subtle.toArgb()
            typeface = Typeface.MONOSPACE
            textSize = with(density) { 9.5.sp.toPx() }
        }
    }
    val tagPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF07090C).toArgb()
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = with(density) { 7.8.sp.toPx() }
        }
    }
    val lvlPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = with(density) { 8.5.sp.toPx() }
        }
    }

    val priceAxisWidthPx = with(density) { 58.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(listOf(colors.surf, colors.bg2))
            )
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .testTag("candlestick_chart_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(totalBars) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f) {
                            visibleBars = (visibleBars / zoom).roundToInt().coerceIn(28, 260)
                        }
                        if (abs(pan.x) > 0.1f) {
                            panRemainderPx += pan.x
                            val cw = ((size.width - priceAxisWidthPx) / max(1, visibleBars)).coerceAtLeast(3f)
                            val deltaBars = (panRemainderPx / cw).toInt()
                            if (deltaBars != 0) {
                                panRemainderPx -= deltaBars * cw
                                barOffset = (barOffset + deltaBars).coerceIn(0, max(0, totalBars - visibleBars))
                            }
                        }
                    }
                }
                .pointerInput(totalBars, startIdx, endIdx) {
                    detectTapGestures(
                        onTap = { pos ->
                            crossPos = if (crossPos != null && (crossPos!! - pos).getDistance() < 24f) null else pos
                        },
                        onDoubleTap = {
                            barOffset = 0
                            visibleBars = 78
                            crossPos = null
                        },
                        onLongPress = { pos -> crossPos = pos }
                    )
                }
        ) {
            if (totalBars < 2 || endIdx <= startIdx) return@Canvas

            val w = size.width
            val h = size.height
            val padT = 16.dp.toPx()
            val padB = 22.dp.toPx()
            val chartW = w - priceAxisWidthPx
            val count = endIdx - startIdx
            val cw = chartW / count.toFloat()

            var mn = Double.MAX_VALUE
            var mx = -Double.MAX_VALUE
            for (i in startIdx until endIdx) {
                if (core.l[i] < mn) mn = core.l[i]
                if (core.h[i] > mx) mx = core.h[i]
            }
            val rangePad = ((mx - mn) * 0.10).takeIf { it > 0.0 } ?: 1.0
            mn -= rangePad
            mx += rangePad

            fun yOf(v: Double): Float {
                return (padT + (mx - v) / (mx - mn) * (h - padT - padB)).toFloat()
            }

            fun xOf(i: Int): Float {
                return (i - startIdx) * cw + cw * 0.5f
            }

            // Grid lines + price axis
            val gridSteps = 4
            for (g in 0..gridSteps) {
                val v = mn + (mx - mn) * g / gridSteps
                val y = yOf(v)
                drawLine(
                    color = colors.line.copy(alpha = 0.65f),
                    start = Offset(0f, y),
                    end = Offset(chartW, y),
                    strokeWidth = 1f
                )
                drawContext.canvas.nativeCanvas.drawText(
                    FormatUtils.num(v),
                    chartW + 6.dp.toPx(),
                    y + 3.dp.toPx(),
                    textPaint
                )
            }

            // Time axis labels (4 markers)
            val timeStep = max(1, count / 4)
            var ti = startIdx
            while (ti < endIdx) {
                val tx = xOf(ti)
                if (tx < chartW - 50.dp.toPx()) {
                    drawContext.canvas.nativeCanvas.drawText(
                        FormatUtils.tsStr(core.t[ti]),
                        tx,
                        h - 6.dp.toPx(),
                        textPaint
                    )
                }
                ti += timeStep
            }

            // BB subtle fill
            val bbFill = Path()
            var startedFill = false
            for (i in startIdx until endIdx) {
                val u = core.bbU[i]
                if (!u.isFinite()) continue
                val x = xOf(i)
                val y = yOf(u)
                if (!startedFill) {
                    bbFill.moveTo(x, y)
                    startedFill = true
                } else bbFill.lineTo(x, y)
            }
            for (i in (endIdx - 1) downTo startIdx) {
                val lo = core.bbL[i]
                if (!lo.isFinite()) continue
                bbFill.lineTo(xOf(i), yOf(lo))
            }
            if (startedFill) {
                bbFill.close()
                drawPath(bbFill, colors.royal.copy(alpha = 0.06f))
            }

            // Indicators: BB, LWMA5/10 High/Low, EMA50
            drawIndicatorLine(core.bbU, startIdx, endIdx, ::xOf, ::yOf, colors.royal, 1.3.dp.toPx())
            drawIndicatorLine(core.bbM, startIdx, endIdx, ::xOf, ::yOf, colors.royal.copy(alpha = 0.55f), 1.0.dp.toPx())
            drawIndicatorLine(core.bbL, startIdx, endIdx, ::xOf, ::yOf, colors.royal, 1.3.dp.toPx())
            drawIndicatorLine(core.m5h, startIdx, endIdx, ::xOf, ::yOf, colors.bear, 1.1.dp.toPx())
            drawIndicatorLine(core.m10h, startIdx, endIdx, ::xOf, ::yOf, colors.gold2, 1.1.dp.toPx())
            drawIndicatorLine(core.m5l, startIdx, endIdx, ::xOf, ::yOf, colors.magenta, 1.0.dp.toPx())
            drawIndicatorLine(core.m10l, startIdx, endIdx, ::xOf, ::yOf, colors.paper.copy(alpha = 0.85f), 1.0.dp.toPx())
            drawIndicatorLine(core.e50, startIdx, endIdx, ::xOf, ::yOf, colors.info, 1.6.dp.toPx())

            // Candles
            val bodyW = max(1.5f, cw * 0.62f)
            for (i in startIdx until endIdx) {
                val isUp = core.c[i] >= core.o[i]
                val col = if (isUp) colors.bull else colors.bear
                val cx = xOf(i)
                drawLine(
                    color = col,
                    start = Offset(cx, yOf(core.h[i])),
                    end = Offset(cx, yOf(core.l[i])),
                    strokeWidth = 1.dp.toPx()
                )
                val yTop = yOf(max(core.o[i], core.c[i]))
                val yBot = yOf(min(core.o[i], core.c[i]))
                drawRect(
                    color = col,
                    topLeft = Offset(cx - bodyW / 2f, yTop),
                    size = Size(bodyW, max(1.5f, yBot - yTop))
                )
            }

            // OCS Setup zones + Recent Trade SL/TP levels
            if (config.showFibo) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                for (st in snapshot.setups) {
                    if (st.bar < startIdx - 20 || st.bar >= endIdx) continue
                    val baseCol = if (st.dir == 1) colors.bull else colors.bear
                    val alphaStroke = if (st.used || st.dead) 0.28f else 0.7f
                    val x1 = xOf(st.bar) - cw / 2f
                    val x2 = xOf(min(endIdx - 1, st.bar + 15)) + cw / 2f
                    val yHi = yOf(st.hi)
                    val yLo = yOf(st.lo)
                    drawRect(
                        color = baseCol.copy(alpha = alphaStroke),
                        topLeft = Offset(x1, yHi),
                        size = Size(max(4f, x2 - x1), max(2f, yLo - yHi)),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
                    )
                    drawRect(
                        color = baseCol.copy(alpha = 0.12f),
                        topLeft = Offset(x1, yOf(st.bodyHi)),
                        size = Size(max(4f, x2 - x1), max(1f, yOf(st.bodyLo) - yOf(st.bodyHi)))
                    )
                }

                for (tr in snapshot.trades.takeLast(3)) {
                    val i0 = tr.entryBar
                    if (i0 < startIdx - 40 || i0 >= endIdx) continue
                    val x1 = max(0f, xOf(i0))
                    val x2 = chartW

                    fun drawLvl(price: Double, col: Color, txt: String) {
                        val y = yOf(price)
                        if (y < padT || y > h - padB) return
                        drawLine(
                            color = col.copy(alpha = 0.85f),
                            start = Offset(x1, y),
                            end = Offset(x2, y),
                            strokeWidth = 1.dp.toPx()
                        )
                        lvlPaint.color = col.toArgb()
                        val tw = lvlPaint.measureText(txt)
                        drawContext.canvas.nativeCanvas.drawText(
                            txt,
                            max(4f, x2 - tw - 4.dp.toPx()),
                            y - 3.dp.toPx(),
                            lvlPaint
                        )
                    }

                    drawLvl(tr.entry, colors.paper, "ENTRY ${FormatUtils.num(tr.entry)}")
                    drawLvl(tr.sl, colors.bear, "SL ${FormatUtils.num(tr.sl)}")
                    drawLvl(tr.tp1, colors.bull, "TP1 ${FormatUtils.num(tr.tp1)}")
                    drawLvl(tr.tp2, colors.bull.copy(alpha = 0.8f), "TP2 ${FormatUtils.num(tr.tp2)}")
                    drawLvl(tr.tp3, colors.bull.copy(alpha = 0.7f), "TP3 ${FormatUtils.num(tr.tp3)}")

                    for (hit in tr.hits) {
                        val hp = when (hit.name) {
                            "SL" -> tr.sl
                            "TP1" -> tr.tp1
                            "TP2" -> tr.tp2
                            else -> tr.tp3
                        }
                        val hy = yOf(hp)
                        if (hy in padT..(h - padB)) {
                            drawCircle(
                                color = if (hit.name == "SL") colors.bear else colors.bull,
                                radius = 3.5.dp.toPx(),
                                center = Offset(x1 + 8.dp.toPx(), hy)
                            )
                        }
                    }
                }
            }

            // Signal Badges (SW/EXT, SW/CSM, SW/CSAK, SW/RE, SW/MHV, ×)
            if (config.showSignals) {
                val badgePadX = 3.dp.toPx()
                val badgeH = 10.5.dp.toPx()
                for (i in startIdx until endIdx) {
                    val tags = ArrayList<Triple<String, Color, Int>>(3)
                    if (core.extB[i]) tags.add(Triple("SW/EXT", colors.bull, 1))
                    if (core.extS[i]) tags.add(Triple("SW/EXT", colors.bear, -1))
                    if (core.csmB[i]) tags.add(Triple("SW/CSM", colors.bull, 1))
                    if (core.csmS[i]) tags.add(Triple("SW/CSM", colors.bear, -1))
                    if (core.csakB[i]) tags.add(Triple("SW/CSAK", colors.bull, 1))
                    if (core.csakS[i]) tags.add(Triple("SW/CSAK", colors.bear, -1))
                    if (core.reB[i]) tags.add(Triple("SW/RE", colors.bull, 1))
                    if (core.reS[i]) tags.add(Triple("SW/RE", colors.bear, -1))
                    if (core.mhvB[i]) tags.add(Triple("SW/MHV", colors.bull, 1))
                    if (core.mhvS[i]) tags.add(Triple("SW/MHV", colors.bear, -1))
                    if (core.voidB[i] || core.voidS[i]) tags.add(Triple("×", colors.muted, 1))

                    val cx = xOf(i)
                    tags.take(2).forEachIndexed { k, (label, bgCol, dir) ->
                        val tw = tagPaint.measureText(label) + badgePadX * 2f
                        val yBase = if (dir == 1) {
                            yOf(core.l[i]) + 11.dp.toPx() + k * (badgeH + 2.dp.toPx())
                        } else {
                            yOf(core.h[i]) - 6.dp.toPx() - k * (badgeH + 2.dp.toPx())
                        }
                        if (yBase - badgeH >= padT && yBase <= h - padB) {
                            drawRoundRect(
                                color = bgCol.copy(alpha = 0.92f),
                                topLeft = Offset(cx - tw / 2f, yBase - badgeH + 2.dp.toPx()),
                                size = Size(tw, badgeH),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                cx - tw / 2f + badgePadX,
                                yBase,
                                tagPaint
                            )
                        }
                    }
                }
            }

            // Crosshair
            crossPos?.let { pt ->
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                val cx = pt.x.coerceIn(0f, chartW)
                val cy = pt.y.coerceIn(padT, h - padB)
                drawLine(colors.gold.copy(alpha = 0.65f), Offset(cx, padT), Offset(cx, h - padB), 1.dp.toPx(), pathEffect = dash)
                drawLine(colors.gold.copy(alpha = 0.65f), Offset(0f, cy), Offset(chartW, cy), 1.dp.toPx(), pathEffect = dash)
            }

            // Live price marker line on right axis
            val lastPx = core.c[endIdx - 1]
            val lastY = yOf(lastPx).coerceIn(padT, h - padB)
            val isBullLast = core.c[endIdx - 1] >= core.o[endIdx - 1]
            val lastCol = if (isBullLast) colors.bull else colors.bear
            drawLine(
                color = lastCol.copy(alpha = 0.45f),
                start = Offset(0f, lastY),
                end = Offset(chartW, lastY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
            )
            drawRoundRect(
                color = lastCol,
                topLeft = Offset(chartW + 2.dp.toPx(), lastY - 8.dp.toPx()),
                size = Size(priceAxisWidthPx - 4.dp.toPx(), 16.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            )
            tagPaint.color = colors.bg.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                FormatUtils.num(lastPx),
                chartW + 5.dp.toPx(),
                lastY + 3.dp.toPx(),
                tagPaint
            )
        }

        // Top HUD chips
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudChip("${snapshot.symbol.code} ${snapshot.chartTf.label} · ${snapshot.totalChartBars}b")
            HudChip("${snapshot.mainTf.label} → ${snapshot.chartTf.label}${if (config.autoPair) " [auto]" else ""}")
        }

        // Crosshair tooltip card
        crossPos?.let { pt ->
            if (totalBars > 0 && endIdx > startIdx) {
                val barIdx = remember(pt, startIdx, endIdx, canvasWidthPx, priceAxisWidthPx) {
                    val actualChartW = (canvasWidthPx - priceAxisWidthPx).coerceAtLeast(1f)
                    val ratio = (pt.x / actualChartW).coerceIn(0f, 0.999f)
                    (startIdx + floor(ratio * (endIdx - startIdx)).toInt()).coerceIn(startIdx, endIdx - 1)
                }
                CrosshairTooltip(
                    core = core,
                    idx = barIdx,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 36.dp, end = 64.dp)
                )
            }
        }
    }
}

@Composable
private fun HudChip(text: String) {
    val colors = BbmaTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.bg.copy(alpha = 0.80f))
            .border(1.dp, colors.line, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted,
            fontSize = 9.5.sp
        )
    }
}

@Composable
private fun CrosshairTooltip(core: CoreSignals, idx: Int, modifier: Modifier = Modifier) {
    val colors = BbmaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.bg.copy(alpha = 0.94f))
            .border(1.dp, colors.gold, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = FormatUtils.tsStr(core.t[idx]),
            style = MaterialTheme.typography.labelSmall,
            color = colors.gold,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "O ${FormatUtils.num(core.o[idx])}  H ${FormatUtils.num(core.h[idx])}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.paper
        )
        Text(
            text = "L ${FormatUtils.num(core.l[idx])}  C ${FormatUtils.num(core.c[idx])}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.paper
        )
        Text(
            text = "BB ${FormatUtils.num(core.bbU[idx])}/${FormatUtils.num(core.bbL[idx])}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.royal
        )
        Text(
            text = "EMA50 ${FormatUtils.num(core.e50[idx])} · CHOP ${FormatUtils.num(core.chop[idx], 1)}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.info
        )
    }
}

@Composable
fun ChartLegendStrip(modifier: Modifier = Modifier) {
    val colors = BbmaTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot("BB20", colors.royal)
        LegendDot("MA5H", colors.bear)
        LegendDot("MA10H", colors.gold2)
        LegendDot("MA5L", colors.magenta)
        LegendDot("MA10L", colors.paper)
        LegendDot("EMA50", colors.info)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BbmaTheme.colors.muted,
            fontSize = 9.5.sp
        )
    }
}

private fun DrawScope.drawIndicatorLine(
    arr: DoubleArray,
    start: Int,
    end: Int,
    xOf: (Int) -> Float,
    yOf: (Double) -> Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    var started = false
    for (i in start until end) {
        val v = arr[i]
        if (!v.isFinite()) continue
        val x = xOf(i)
        val y = yOf(v)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(path, color = color, style = Stroke(width = strokeWidth))
    }
}
