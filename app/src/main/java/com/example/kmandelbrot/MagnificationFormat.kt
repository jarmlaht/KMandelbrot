package com.example.kmandelbrot

import java.util.Locale

/** Below this a magnification is shown with one decimal; from it upwards as a whole number. */
private const val WHOLE_NUMBER_THRESHOLD = 10.0

/**
 * [magnification] as text without the unit: below 10 with one decimal, a trailing ".0" dropped
 * (1.0 -> "1", 2.5 -> "2.5"); from 10 upwards rounded to a whole number with ',' thousands separators
 * (1234.4 -> "1,234"). Never uses exponent notation.
 */
fun formatMagnification(magnification: Double): String =
    if (magnification < WHOLE_NUMBER_THRESHOLD) {
        String.format(Locale.ROOT, "%.1f", magnification).removeSuffix(".0")
    } else {
        String.format(Locale.ROOT, "%,.0f", magnification)
    }
