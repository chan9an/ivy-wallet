package com.ivy.ui.neo.components

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.roundToInt

/** An amount split for display: "−", "1,24,580" and ".50". */
data class AmountParts(val sign: String, val whole: String, val decimals: String)

/** Pure display math for the Neo components (unit tested; no Compose here). */
object NeoMath {

    /**
     * Formats [amount] with Indian digit grouping (last three digits, then pairs: 1,24,58,000) and
     * two decimals, rounded half-up. [signed] adds "+" for positive amounts; negatives always get "−".
     */
    fun splitAmount(amount: BigDecimal, signed: Boolean = false, decimals: Int = 2): AmountParts {
        val rounded = amount.setScale(decimals, RoundingMode.HALF_UP)
        val sign = when {
            rounded.signum() < 0 -> MINUS
            signed && rounded.signum() > 0 -> "+"
            else -> ""
        }
        val plain = rounded.abs().toPlainString()
        val whole = plain.substringBefore('.')
        val fraction = plain.substringAfter('.', "")
        return AmountParts(
            sign = sign,
            whole = groupIndian(whole),
            decimals = if (decimals > 0) ".$fraction" else "",
        )
    }

    fun groupIndian(digits: String): String {
        if (digits.length <= LAST_GROUP) return digits
        val head = digits.dropLast(LAST_GROUP)
        val tail = digits.takeLast(LAST_GROUP)
        val pairs = head.reversed().chunked(PAIR).joinToString(",").reversed()
        return "$pairs,$tail"
    }

    /**
     * Prefix for amounts: "₹" for INR, "$" for USD; currencies without a symbol keep their code plus a space
     * ("BGN 1,200") so it doesn't run into the digits. Empty for a blank code.
     */
    fun currencySymbol(code: String): String {
        val symbol = runCatching {
            Currency.getInstance(code.trim().uppercase()).getSymbol(Locale("en", "IN"))
        }.getOrDefault(code.trim())
        return if (symbol.isNotEmpty() && symbol.all { it.isLetter() }) "$symbol " else symbol
    }

    // region Dial
    /** Dial angle (degrees, 0 = top, clockwise) of [value]: −135° at the range start, +135° at its end. */
    fun dialAngle(value: Int, range: IntRange): Float {
        if (range.last == range.first) return -DIAL_HALF_SWEEP
        val fraction = (value.coerceIn(range) - range.first).toFloat() / (range.last - range.first)
        return -DIAL_HALF_SWEEP + DIAL_SWEEP * fraction
    }

    /** The value at [angle] (clamped to ±135°), snapped to [step] from `range.first`. */
    fun dialValue(angle: Float, range: IntRange, step: Int): Int {
        val clamped = angle.coerceIn(-DIAL_HALF_SWEEP, DIAL_HALF_SWEEP)
        val raw = range.first + (clamped + DIAL_HALF_SWEEP) / DIAL_SWEEP * (range.last - range.first)
        return snap(raw.roundToInt(), range, step)
    }

    /** Angle of a touch at ([dx], [dy]) from the center, as `atan2(dx, -dy)`: 0° = up, 90° = right. */
    fun touchAngle(dx: Float, dy: Float): Float = (atan2(dx, -dy) * DEGREES_PER_RADIAN).toFloat()

    /** Steps between labelled major ticks: about [TARGET_MAJORS] per arc, rounded to 1/2/5 × 10ⁿ. */
    fun majorEvery(steps: Int): Int {
        val raw = (steps / TARGET_MAJORS).coerceAtLeast(1)
        var magnitude = 1
        while (magnitude * TEN <= raw) magnitude *= TEN
        return NICE_STEPS.map { it * magnitude }.first { it >= raw }
    }

    /** Cap readout size in sp for a readout of [length] characters ("₹40,000" = 7). */
    fun capReadoutSize(length: Int): Int = when {
        length <= SHORT_READOUT -> READOUT_LARGE
        length == SHORT_READOUT + 1 -> READOUT_MEDIUM
        length == SHORT_READOUT + 2 -> READOUT_SMALL
        else -> READOUT_TINY
    }

    fun snap(value: Int, range: IntRange, step: Int): Int {
        val safeStep = step.coerceAtLeast(1)
        val index = ((value.coerceIn(range) - range.first).toDouble() / safeStep).roundToInt()
        val lastIndex = (range.last - range.first) / safeStep
        return range.first + index.coerceIn(0, lastIndex) * safeStep
    }
    // endregion

    // region Motion
    /** The odometer value between [from] and [to] at [progress] (1 = exactly [to]; a spring may overshoot). */
    fun rolled(from: BigDecimal, to: BigDecimal, progress: Float): BigDecimal =
        if (progress >= 1f || from.compareTo(to) == 0) {
            to
        } else {
            from + (to - from) * progress.coerceAtLeast(0f).toBigDecimal()
        }

    /** How long the dot-matrix cascade takes to light [lit] columns. */
    fun cascadeMillis(lit: Int): Int = (lit * com.ivy.ui.neo.NeoMotion.CascadeMsPerColumn)
        .coerceIn(0, com.ivy.ui.neo.NeoMotion.CascadeMaxMs)

    /** Brightness (0..1) of [column] while the cascade front is at [front] columns: it fades in as the front passes. */
    fun cascadeAlpha(column: Int, front: Float): Float = (front - column).coerceIn(0f, 1f)
    // endregion

    // region Dot matrix
    /** Number of lit columns for [fraction] (0..1) of [columns]. */
    fun litColumns(fraction: Float, columns: Int): Int = (fraction.coerceIn(0f, 1f) * columns).roundToInt()

    /**
     * Position (0..1) on the sage → signal heat ramp for column [column] of [columns]: sage until 45 % of the
     * width, full signal from 85 %.
     */
    fun heat(column: Int, columns: Int): Float = heatAt(column.toFloat() / columns.coerceAtLeast(1))

    /** Same ramp for any fraction of a whole, e.g. spend / cap on the dial. */
    fun heatAt(fraction: Float): Float = ((fraction - HEAT_START) / HEAT_SPAN).coerceIn(0f, 1f)

    /** Lit dots in a chart column: one per [unit], at most [rows]. */
    fun litDots(value: BigDecimal, unit: BigDecimal, rows: Int = CHART_ROWS): Int {
        if (unit.signum() <= 0 || value.signum() <= 0) return 0
        return ceil(value.divide(unit, DIVISION_SCALE, RoundingMode.HALF_UP).toDouble()).toInt().coerceAtMost(rows)
    }
    // endregion

    // region Vernier & latch
    /** Nearest index to a continuous scrub [position], within `0 until count`. */
    fun vernierSnap(position: Float, count: Int): Int = position.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))

    /** Horizontal offset of the strip so index [position] sits under the center needle. */
    fun vernierOffset(center: Float, position: Float, spacing: Float): Float = center - position * spacing

    /** Release past [threshold] of the travel settles; otherwise the thumb springs back. */
    fun latchSettles(offset: Float, maxOffset: Float, threshold: Float): Boolean =
        maxOffset > 0f && offset >= maxOffset * threshold

    /** The latch label fades out over the first 70 % of the travel. */
    fun latchLabelAlpha(offset: Float, maxOffset: Float): Float =
        if (maxOffset <= 0f) 1f else (1f - offset / (maxOffset * LABEL_FADE_SPAN)).coerceIn(0f, 1f)
    // endregion

    const val DIAL_HALF_SWEEP = 135f
    const val DIAL_SWEEP = 270f
    const val CHART_ROWS = 15
    private const val TARGET_MAJORS = 9
    private const val SHORT_READOUT = 6
    private const val READOUT_LARGE = 28
    private const val READOUT_MEDIUM = 24
    private const val READOUT_SMALL = 22
    private const val READOUT_TINY = 20
    private const val TEN = 10
    private val NICE_STEPS = listOf(1, 2, 5, TEN)
    private const val HEAT_START = 0.45f
    private const val HEAT_SPAN = 0.4f
    private const val LABEL_FADE_SPAN = 0.7f
    private const val LAST_GROUP = 3
    private const val PAIR = 2
    private const val DIVISION_SCALE = 6
    private const val MINUS = "−"
    private const val DEGREES_PER_RADIAN = 180.0 / PI
}
