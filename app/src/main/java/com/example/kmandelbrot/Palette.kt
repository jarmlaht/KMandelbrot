package com.example.kmandelbrot

import kotlin.math.ln
import kotlin.math.roundToInt

const val PALETTE_SIZE = 256

const val COLOR_IN_SET = 0xFF000000.toInt() // black, ARGB

const val COLOR_RED = 0xFFFF0000.toInt() // ARGB
const val COLOR_YELLOW = 0xFFFFFF00.toInt() // ARGB

private const val OPAQUE_ALPHA = 0xFF000000.toInt()
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BLUE_SHIFT = 0
private const val CHANNEL_MAX = 0xFF

/** A palette has at least this many colours. */
const val MIN_PALETTE_COLORS = 2

/** A palette has at most this many colours. */
const val MAX_PALETTE_COLORS = 4

/** Smallest cycle length of a cyclic palette, in iterations. */
const val MIN_CYCLE_LENGTH = 2

/** Largest cycle length of a cyclic palette, in iterations. */
const val MAX_CYCLE_LENGTH = 10_000

/** Cycle length of a cyclic palette until the user changes it, in iterations. */
const val DEFAULT_CYCLE_LENGTH = 64

private const val LAST_GRADIENT_INDEX = PALETTE_SIZE - 1

/**
 * The colours the palette is built from, as opaque ARGB: from the colour of points far from the set
 * (escape on the first iteration) to the colour at its edge (escape on the last iteration). When [cyclic],
 * the gradient repeats every [cycleLength] iterations instead of being stretched once over 1..limit;
 * [cycleLength] is kept while [cyclic] is off.
 */
data class PaletteColors(
    val colors: List<Int> = listOf(COLOR_RED, COLOR_YELLOW),
    val cyclic: Boolean = false,
    val cycleLength: Int = DEFAULT_CYCLE_LENGTH,
) {
    init {
        require(colors.size in MIN_PALETTE_COLORS..MAX_PALETTE_COLORS) {
            "a palette needs $MIN_PALETTE_COLORS to $MAX_PALETTE_COLORS colours, got ${colors.size}"
        }
        require(cycleLength in MIN_CYCLE_LENGTH..MAX_CYCLE_LENGTH) {
            "cycleLength must be in $MIN_CYCLE_LENGTH..$MAX_CYCLE_LENGTH, was $cycleLength"
        }
    }
}

/** The number in [text] if it is a whole number in [MIN_CYCLE_LENGTH]..[MAX_CYCLE_LENGTH], otherwise null. */
fun parseCycleLength(text: String): Int? = text.toIntOrNull()?.takeIf { it in MIN_CYCLE_LENGTH..MAX_CYCLE_LENGTH }

/**
 * The gradient of [PALETTE_SIZE] opaque ARGB colours through [stops], evenly spaced: the first stop at
 * index 0, the last at the last index. Between two neighbouring stops, red, green and blue each change
 * evenly, rounded to the nearest value.
 */
fun colorGradient(stops: List<Int>): IntArray {
    require(stops.size >= MIN_PALETTE_COLORS) { "a gradient needs at least two stops, got ${stops.size}" }
    return IntArray(PALETTE_SIZE) { index ->
        // Integer arithmetic, so that stops fall exactly on an index where they can: the position along
        // all stops, in units of 1 / LAST_GRADIENT_INDEX of one segment.
        val position = index * (stops.size - 1)
        val segment = minOf(position / LAST_GRADIENT_INDEX, stops.size - 2)
        val offset = position - segment * LAST_GRADIENT_INDEX
        blendedColor(stops[segment], stops[segment + 1], offset)
    }
}

/** The colour at [offset] (0..[LAST_GRADIENT_INDEX]) of the way from [startColor] to [endColor]. */
private fun blendedColor(startColor: Int, endColor: Int, offset: Int): Int {
    val red = blendedChannel(startColor, endColor, RED_SHIFT, offset)
    val green = blendedChannel(startColor, endColor, GREEN_SHIFT, offset)
    val blue = blendedChannel(startColor, endColor, BLUE_SHIFT, offset)
    return OPAQUE_ALPHA or (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or (blue shl BLUE_SHIFT)
}

/** The colour channel at [shift] of the colour at [offset] of the way from [startColor] to [endColor]. */
private fun blendedChannel(startColor: Int, endColor: Int, shift: Int, offset: Int): Int {
    val start = (startColor shr shift) and CHANNEL_MAX
    val end = (endColor shr shift) and CHANNEL_MAX
    // Adding half the divisor rounds to the nearest value instead of down.
    return (start * (LAST_GRADIENT_INDEX - offset) + end * offset + LAST_GRADIENT_INDEX / 2) / LAST_GRADIENT_INDEX
}

/**
 * Lookup table from the result of [escapeIterations] to an ARGB colour, of size [maxIterations] + 1.
 * Index [NOT_ESCAPED] is [COLOR_IN_SET]. Index n (1..[maxIterations]) is the colour at position
 * ln(n) / ln(maxIterations) along the gradient of [palette], so 1 iteration has its first colour and
 * [maxIterations] iterations its last colour. When [PaletteColors.cyclic], index n is instead the colour of
 * a mirrored cycle of [PaletteColors.cycleLength] iterations, see [cyclicGradientIndex], whatever
 * [maxIterations] is.
 */
fun iterationColors(
    maxIterations: Int = BASE_ITERATION_LIMIT,
    palette: PaletteColors = PaletteColors(),
): IntArray {
    require(maxIterations >= 2) { "maxIterations must be at least 2, was $maxIterations" }
    val gradient = colorGradient(palette.colors)
    val logMaxIterations = ln(maxIterations.toDouble())
    return IntArray(maxIterations + 1) { iterations ->
        if (iterations == NOT_ESCAPED) {
            COLOR_IN_SET
        } else if (palette.cyclic) {
            gradient[cyclicGradientIndex(iterations, palette.cycleLength)]
        } else {
            val position = ln(iterations.toDouble()) / logMaxIterations
            gradient[(gradient.lastIndex * position).roundToInt()]
        }
    }
}

/**
 * The gradient index for [iterations] (1 or more) in a mirrored cycle of [cycleLength] iterations: the
 * position in the cycle, ((iterations - 1) mod cycleLength) / cycleLength, runs linearly from the first
 * colour to the last one halfway through the cycle and back, so iteration 1 has the first colour and the
 * cycle has no seam.
 */
private fun cyclicGradientIndex(iterations: Int, cycleLength: Int): Int {
    val step = (iterations - 1) % cycleLength
    // Distance from the start of the cycle, folded at its middle, in units of 1 / (2 * cycleLength).
    val folded = minOf(step, cycleLength - step) * 2
    // Adding half the divisor rounds to the nearest index instead of down.
    return (LAST_GRADIENT_INDEX * folded + cycleLength / 2) / cycleLength
}
