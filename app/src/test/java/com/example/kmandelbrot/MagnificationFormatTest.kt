package com.example.kmandelbrot

import org.junit.Assert.assertEquals
import org.junit.Test

class MagnificationFormatTest {

    @Test
    fun wholeSetViewIsShownWithoutDecimals() {
        assertEquals("1", formatMagnification(1.0))
    }

    @Test
    fun valueBelowTenIsShownWithOneDecimal() {
        assertEquals("2.5", formatMagnification(2.5))
    }

    @Test
    fun valueRoundingUpToTenIsShownAsAWholeNumber() {
        assertEquals("10", formatMagnification(9.96))
    }

    @Test
    fun valueFromTenUpwardsIsRoundedWithThousandsSeparators() {
        assertEquals("1,234", formatMagnification(1234.4))
    }

    @Test
    fun deepestMagnificationIsShownWithoutAnExponent() {
        assertEquals("25,000,000,000", formatMagnification(2.5e10))
    }
}
