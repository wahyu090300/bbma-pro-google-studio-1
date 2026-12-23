package com.example.engine

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class Mulberry32(seed: Int) {
    private var a: Int = seed

    fun nextDouble(): Double {
        a = (a + 0x6D2B79F5)
        var t = (a xor (a ushr 15)) * (1 or a)
        t = ((t + ((t xor (t ushr 7)) * (61 or t))) xor t)
        val u = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
        return u.toDouble() / 4294967296.0
    }
}

object FormatUtils {
    private val enUS = DecimalFormatSymbols(Locale.US)
    private val fmt2 = DecimalFormat("#,##0.00", enUS)
    private val fmt1 = DecimalFormat("#,##0.0", enUS)

    const val DEFAULT_BASE_M1_COUNT = 40_000

    val START_UTC_MS: Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.NOVEMBER, 17, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun num(v: Double, decimals: Int = 2): String {
        if (!v.isFinite()) return "—"
        return when (decimals) {
            1 -> fmt1.format(v)
            2 -> fmt2.format(v)
            else -> String.format(Locale.US, "%,.${decimals}f", v)
        }
    }

    fun tsStr(ms: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = ms
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        return String.format(Locale.US, "%02d-%02d %02d:%02d", m, d, h, min)
    }

    fun parseTime(s: String): Long {
        val regex = Regex("""(\d+)-(\d+)\s+(\d+):(\d+)""")
        val match = regex.find(s) ?: return System.currentTimeMillis()
        val (mon, day, hour, min) = match.destructured
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(
                2026,
                (mon.toIntOrNull() ?: 11) - 1,
                day.toIntOrNull() ?: 17,
                hour.toIntOrNull() ?: 0,
                min.toIntOrNull() ?: 0,
                0
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun trendText(t: Int): String = when (t) {
        1 -> "Uptrend"
        -1 -> "Downtrend"
        else -> "Netral"
    }
}

object Indicators {
    fun sma(s: DoubleArray, p: Int): DoubleArray {
        val n = s.size
        val out = DoubleArray(n) { Double.NaN }
        if (p <= 0) return out
        var sum = 0.0
        for (i in 0 until n) {
            sum += s[i]
            if (i >= p) sum -= s[i - p]
            if (i >= p - 1) out[i] = sum / p
        }
        return out
    }

    fun ema(s: DoubleArray, p: Int): DoubleArray {
        val n = s.size
        val out = DoubleArray(n) { Double.NaN }
        if (n == 0 || p <= 0) return out
        val k = 2.0 / (p + 1.0)
        var e = s[0]
        out[0] = e
        for (i in 1 until n) {
            e = s[i] * k + e * (1.0 - k)
            out[i] = e
        }
        return out
    }

    fun lwma(s: DoubleArray, p: Int): DoubleArray {
        val n = s.size
        val out = DoubleArray(n) { Double.NaN }
        if (p <= 0 || n < p) return out
        val den = p * (p + 1.0) / 2.0
        for (i in (p - 1) until n) {
            var num = 0.0
            for (j in 0 until p) {
                num += s[i - j] * (p - j)
            }
            out[i] = num / den
        }
        return out
    }

    data class BollingerBands(val mid: DoubleArray, val u: DoubleArray, val l: DoubleArray)

    fun bb(s: DoubleArray, p: Int, mult: Double): BollingerBands {
        val n = s.size
        val mid = sma(s, p)
        val u = DoubleArray(n) { Double.NaN }
        val l = DoubleArray(n) { Double.NaN }
        for (i in (p - 1) until n) {
            var variance = 0.0
            val m = mid[i]
            for (j in 0 until p) {
                val d = s[i - j] - m
                variance += d * d
            }
            val sd = sqrt(variance / p)
            u[i] = m + mult * sd
            l[i] = m - mult * sd
        }
        return BollingerBands(mid, u, l)
    }

    fun atr(h: DoubleArray, l: DoubleArray, c: DoubleArray, p: Int): DoubleArray {
        val n = c.size
        val out = DoubleArray(n) { Double.NaN }
        if (n == 0 || p <= 0) return out
        val tr = DoubleArray(n)
        tr[0] = h[0] - l[0]
        for (i in 1 until n) {
            tr[i] = max(h[i] - l[i], max(abs(h[i] - c[i - 1]), abs(l[i] - c[i - 1])))
        }
        var acc = 0.0
        for (i in 0 until n) {
            if (i < p) {
                acc += tr[i]
                if (i == p - 1) {
                    acc /= p
                    out[i] = acc
                }
            } else {
                acc = (acc * (p - 1) + tr[i]) / p
                out[i] = acc
            }
        }
        return out
    }

    fun chop(h: DoubleArray, l: DoubleArray, c: DoubleArray, p: Int): DoubleArray {
        val n = c.size
        val out = DoubleArray(n) { Double.NaN }
        if (n <= p || p <= 1) return out
        val tr = DoubleArray(n)
        tr[0] = h[0] - l[0]
        for (i in 1 until n) {
            tr[i] = max(h[i] - l[i], max(abs(h[i] - c[i - 1]), abs(l[i] - c[i - 1])))
        }
        val denom = log10(p.toDouble())
        for (i in p until n) {
            var trSum = 0.0
            var mx = -1e12
            var mn = 1e12
            for (j in 0 until p) {
                val idx = i - j
                trSum += tr[idx]
                if (h[idx] > mx) mx = h[idx]
                if (l[idx] < mn) mn = l[idx]
            }
            val rng = mx - mn
            out[i] = if (rng > 0.0 && trSum > 0.0) 100.0 * log10(trSum / rng) / denom else 50.0
        }
        return out
    }

    fun generateBaseM1(
        seed: Int,
        symbol: MarketSymbol,
        count: Int = FormatUtils.DEFAULT_BASE_M1_COUNT,
        startMs: Long = FormatUtils.START_UTC_MS
    ): MutableList<Candle> {
        val rnd = Mulberry32(seed)
        val out = ArrayList<Candle>(count)
        var px = symbol.basePrice
        var regime = 0
        var regLen = 0
        var drift = 0.0
        for (i in 0 until count) {
            if (regLen <= 0) {
                regLen = 120 + floor(rnd.nextDouble() * 400).toInt()
                val r = rnd.nextDouble()
                regime = when {
                    r < 0.36 -> 1
                    r < 0.72 -> -1
                    else -> 0
                }
                drift = regime * (0.00025 + rnd.nextDouble() * 0.0006)
            }
            regLen--
            val vol = px * (if (regime == 0) 0.0009 else 0.0016) * (0.6 + rnd.nextDouble())
            val o = px
            val c = o * (1.0 + drift + (rnd.nextDouble() - 0.5) * 0.0022)
            val h = max(o, c) + rnd.nextDouble() * vol
            val l = min(o, c) - rnd.nextDouble() * vol
            out.add(Candle(startMs + i * 60_000L, o, h, l, c))
            px = c
        }
        return out
    }

    fun aggregate(src: List<Candle>, tf: Timeframe): List<Candle> {
        val ms = tf.millis
        val out = ArrayList<Candle>((src.size / tf.minutes) + 2)
        var curT = Long.MIN_VALUE
        var curO = 0.0
        var curH = 0.0
        var curL = 0.0
        var curC = 0.0
        for (i in src.indices) {
            val b = src[i]
            val k = (b.t / ms) * ms
            if (curT != k) {
                if (curT != Long.MIN_VALUE) out.add(Candle(curT, curO, curH, curL, curC))
                curT = k
                curO = b.o
                curH = b.h
                curL = b.l
                curC = b.c
            } else {
                if (b.h > curH) curH = b.h
                if (b.l < curL) curL = b.l
                curC = b.c
            }
        }
        if (curT != Long.MIN_VALUE) out.add(Candle(curT, curO, curH, curL, curC))
        return out
    }

    /**
     * Computes indicators and CLOSED-bar non-repainting BBMA signals.
     * Signals use only bars <= i (never future bars), and EXT/CSM/CSAK are edge-detected.
     */
    fun computeCore(bars: List<Candle>): CoreSignals {
        val n = bars.size
        val o = DoubleArray(n)
        val h = DoubleArray(n)
        val l = DoubleArray(n)
        val c = DoubleArray(n)
        val t = LongArray(n)
        for (i in 0 until n) {
            val b = bars[i]
            o[i] = b.o
            h[i] = b.h
            l[i] = b.l
            c[i] = b.c
            t[i] = b.t
        }
        val bands = bb(c, 20, 2.0)
        val m5h = lwma(h, 5)
        val m10h = lwma(h, 10)
        val m5l = lwma(l, 5)
        val m10l = lwma(l, 10)
        val e50 = ema(c, 50)
        val atrArr = atr(h, l, c, 14)
        val chopArr = chop(h, l, c, 14)

        val extB = BooleanArray(n)
        val extS = BooleanArray(n)
        val csmB = BooleanArray(n)
        val csmS = BooleanArray(n)
        val csakB = BooleanArray(n)
        val csakS = BooleanArray(n)
        val reB = BooleanArray(n)
        val reS = BooleanArray(n)
        val mhvB = BooleanArray(n)
        val mhvS = BooleanArray(n)
        val voidB = BooleanArray(n)
        val voidS = BooleanArray(n)
        val trend = IntArray(n)
        val csakDir = IntArray(n)
        val csmDir = IntArray(n)
        val bGate = IntArray(n)

        var pExtB = false
        var pExtS = false
        var pCsmB = false
        var pCsmS = false
        var pCsakB = false
        var pCsakS = false
        var armB = -1
        var armS = -1
        var cdB = -99
        var cdS = -99
        var inB = false
        var inS = false

        for (i in 1 until n) {
            val ci = c[i]
            val hi = h[i]
            val li = l[i]
            val e50i = e50[i]
            val bbUi = bands.u[i]
            val bbMi = bands.mid[i]
            val bbLi = bands.l[i]
            val m5hi = m5h[i]
            val m10hi = m10h[i]
            val m5li = m5l[i]
            val m10li = m10l[i]
            val atri = atrArr[i]

            trend[i] = when {
                e50i.isFinite() && ci > e50i -> 1
                e50i.isFinite() && ci < e50i -> -1
                else -> 0
            }

            val csmD = when {
                bbUi.isFinite() && ci > bbUi -> 1
                bbLi.isFinite() && ci < bbLi -> -1
                else -> 0
            }
            csmDir[i] = csmD

            val csakD = when {
                bbMi.isFinite() && m5hi.isFinite() && m10hi.isFinite() && ci > bbMi && ci > max(m5hi, m10hi) -> 1
                bbMi.isFinite() && m5li.isFinite() && m10li.isFinite() && ci < bbMi && ci < min(m5li, m10li) -> -1
                else -> 0
            }
            csakDir[i] = csakD

            bGate[i] = if (csmD != 0) csmD else when {
                csakD == 1 && e50i.isFinite() && ci > e50i -> 1
                csakD == -1 && e50i.isFinite() && ci < e50i -> -1
                else -> 0
            }

            val extBr = bbUi.isFinite() && m5hi.isFinite() && m10hi.isFinite() && max(m5hi, m10hi) > bbUi
            val extBu = bbLi.isFinite() && m5li.isFinite() && m10li.isFinite() && min(m5li, m10li) < bbLi
            val csmBr = bbUi.isFinite() && ci > bbUi
            val csmBu = bbLi.isFinite() && ci < bbLi
            val csakBr = csakD == 1
            val csakBu = csakD == -1

            // Edge-detect first bar of each run
            extS[i] = extBr && !pExtS
            extB[i] = extBu && !pExtB
            csmB[i] = csmBr && !pCsmB
            csmS[i] = csmBu && !pCsmS
            csakB[i] = csakBr && !pCsakB
            csakS[i] = csakBu && !pCsakS

            // VOID-EXTREME: same-direction BB close break cancels armed EXT/MHV
            if (armS >= 0 && csmBr) {
                voidS[i] = true
                armS = -1
            }
            if (armB >= 0 && csmBu) {
                voidB[i] = true
                armB = -1
            }
            if (extS[i]) armS = i
            if (extB[i]) armB = i

            // MHV: after EXT, fails to break BB again + closes near mid/MA
            if (armS >= 0 && i > armS && i - armS <= 10 && bbUi.isFinite() && atri.isFinite() &&
                hi < bbUi &&
                min(abs(ci - bbMi), min(abs(ci - m5hi), abs(ci - m10hi))) <= atri * 0.5
            ) {
                mhvS[i] = true
                armS = -1
            }
            if (armB >= 0 && i > armB && i - armB <= 10 && bbLi.isFinite() && atri.isFinite() &&
                li > bbLi &&
                min(abs(ci - bbMi), min(abs(ci - m5li), abs(ci - m10li))) <= atri * 0.5
            ) {
                mhvB[i] = true
                armB = -1
            }
            if (armS >= 0 && i - armS > 10) armS = -1
            if (armB >= 0 && i - armB > 10) armB = -1

            // RE: first touch of MA5/10 zone + cooldown 3
            val touchB = if (atri.isFinite() && m5li.isFinite() && m10li.isFinite() && bbMi.isFinite()) {
                val tol = atri * 0.10
                val zbLo = min(m5li, m10li) - tol
                val zbHi = max(m5li, m10li) + tol
                li <= zbHi && ci >= zbLo && ci <= zbHi && ci >= bbMi
            } else false

            val touchS = if (atri.isFinite() && m5hi.isFinite() && m10hi.isFinite() && bbMi.isFinite()) {
                val tol = atri * 0.10
                val zsLo = min(m5hi, m10hi) - tol
                val zsHi = max(m5hi, m10hi) + tol
                hi >= zsLo && ci <= zsHi && ci >= zsLo && ci <= bbMi
            } else false

            if (touchB && !inB && i - cdB >= 3) {
                reB[i] = true
                cdB = i
            }
            inB = touchB
            if (touchS && !inS && i - cdS >= 3) {
                reS[i] = true
                cdS = i
            }
            inS = touchS

            pExtB = extBu
            pExtS = extBr
            pCsmB = csmBr
            pCsmS = csmBu
            pCsakB = csakBr
            pCsakS = csakBu
        }

        return CoreSignals(
            o = o, h = h, l = l, c = c, t = t,
            bbU = bands.u, bbM = bands.mid, bbL = bands.l,
            m5h = m5h, m10h = m10h, m5l = m5l, m10l = m10l,
            e50 = e50, atr = atrArr, chop = chopArr,
            extB = extB, extS = extS,
            csmB = csmB, csmS = csmS,
            csakB = csakB, csakS = csakS,
            reB = reB, reS = reS,
            mhvB = mhvB, mhvS = mhvS,
            voidB = voidB, voidS = voidS,
            trend = trend, csakDir = csakDir, csmDir = csmDir, bGate = bGate
        )
    }
}
