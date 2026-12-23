package com.example.kmandelbrot

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {

    private val red = 0xFFFF0000.toInt()
    private val yellow = 0xFFFFFF00.toInt()

    private fun green(color: Int): Int = (color shr 8) and 0xFF

    @Test
    fun gradientHas256ColoursFromRedToYellow() {
        val gradient = colorGradient(listOf(red, yellow))

        assertEquals(256, gradient.size)
        assertEquals(red, gradient.first())
        assertEquals(yellow, gradient.last())
    }

    @Test
    fun gradientColoursAreOpaqueWithFullRedNoBlueAndGreenEqualToTheIndex() {
        val gradient = colorGradient(listOf(red, yellow))

        for (index in gradient.indices) {
            assertEquals("colour $index", red or (index shl 8), gradient[index])
        }
    }

    @Test
    fun gradientBetweenOtherColoursStartsAndEndsOnThemWithTheRoundedMidpoint() {
        val start = 0xFF102030.toInt()
        val end = 0xFF3060F0.toInt()

        val gradient = colorGradient(listOf(start, end))

        assertEquals(256, gradient.size)
        assertEquals(start, gradient.first())
        assertEquals(end, gradient.last())
        // At index 128 of 255: red 16 + 32 · 128/255 = 32.06, green 32 + 64 · 128/255 = 64.13,
        // blue 48 + 192 · 128/255 = 144.38.
        assertEquals(0xFF204090.toInt(), gradient[128])
    }

    @Test
    fun gradientWithFallingChannelsRunsFromWhiteToBlack() {
        val gradient = colorGradient(listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()))

        for (index in gradient.indices) {
            val channel = 255 - index
            val expected = 0xFF000000.toInt() or (channel shl 16) or (channel shl 8) or channel
            assertEquals("colour $index", expected, gradient[index])
        }
    }

    @Test
    fun gradientBetweenIdenticalColoursIsThatColour() {
        val color = 0xFF336699.toInt()

        assertTrue(colorGradient(listOf(color, color)).all { it == color })
    }

    @Test
    fun gradientColoursAreOpaqueEvenIfTheGivenColoursAreNot() {
        val gradient = colorGradient(listOf(0x00FF0000, 0x80FFFF00.toInt()))

        assertEquals(red, gradient.first())
        assertEquals(yellow, gradient.last())
    }

    @Test
    fun iterationColorsUsesTheGivenPalette() {
        val blue = 0xFF0000FF.toInt()
        val white = 0xFFFFFFFF.toInt()

        val colors = iterationColors(maxIterations = 100, palette = PaletteColors(listOf(blue, white)))

        assertEquals(COLOR_IN_SET, colors[NOT_ESCAPED])
        assertEquals(blue, colors[1])
        assertEquals(white, colors[100])
    }

    @Test
    fun defaultPaletteIsRedToYellow() {
        assertEquals(PaletteColors(listOf(red, yellow)), PaletteColors())
    }

    @Test
    fun iterationColorsHasOneEntryPerPossibleResult() {
        assertEquals(BASE_ITERATION_LIMIT + 1, iterationColors().size)
    }

    @Test
    fun pointsInTheSetAreBlack() {
        assertEquals(COLOR_IN_SET, iterationColors()[NOT_ESCAPED])
        assertEquals(0xFF000000.toInt(), COLOR_IN_SET)
    }

    @Test
    fun fastestEscapeIsRedAndSlowestEscapeIsYellow() {
        val colors = iterationColors()

        assertEquals(red, colors[1])
        assertEquals(yellow, colors[BASE_ITERATION_LIMIT])
    }

    @Test
    fun coloursFollowTheLogarithmicCurve() {
        val colors = iterationColors()

        // Green equals the gradient index: 255 · ln(n) / ln(256), rounded.
        assertEquals(32, green(colors[2]))
        assertEquals(64, green(colors[4]))
        assertEquals(96, green(colors[8]))
        assertEquals(159, green(colors[32]))
        assertEquals(223, green(colors[128]))
    }

    @Test
    fun coloursNeverGetRedderAsIterationsIncrease() {
        val colors = iterationColors()

        for (iterations in 2..BASE_ITERATION_LIMIT) {
            assertTrue(
                "iterations $iterations",
                green(colors[iterations]) >= green(colors[iterations - 1]),
            )
        }
    }

    @Test
    fun endPointsHoldForTheHighestIterationLimit() {
        val colors = iterationColors(maxIterations = ITERATION_LIMIT_CAP)

        assertEquals(ITERATION_LIMIT_CAP + 1, colors.size)
        assertEquals(COLOR_IN_SET, colors[NOT_ESCAPED])
        assertEquals(red, colors[1])
        assertEquals(yellow, colors[ITERATION_LIMIT_CAP])
    }

    @Test
    fun endPointsHoldForAnotherIterationLimit() {
        val colors = iterationColors(maxIterations = 100)

        assertEquals(101, colors.size)
        assertEquals(COLOR_IN_SET, colors[NOT_ESCAPED])
        assertEquals(red, colors[1])
        assertEquals(yellow, colors[100])
    }

    @Test
    fun gradientThroughThreeStopsStartsAndEndsOnTheOuterStops() {
        val blue = 0xFF0000FF.toInt()

        val gradient = colorGradient(listOf(red, yellow, blue))

        assertEquals(256, gradient.size)
        assertEquals(red, gradient.first())
        assertEquals(blue, gradient.last())
    }

    @Test
    fun gradientThroughThreeStopsPassesTheMiddleStopHalfway() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()

        val gradient = colorGradient(listOf(black, white, black))

        // The middle stop lies between indices 127 and 128, at 254/255 of the way to white from either side.
        assertEquals(0xFFFEFEFE.toInt(), gradient[127])
        assertEquals(0xFFFEFEFE.toInt(), gradient[128])
    }

    @Test
    fun gradientThroughFourStopsHitsEachStopExactly() {
        val blue = 0xFF0000FF.toInt()
        val white = 0xFFFFFFFF.toInt()

        val gradient = colorGradient(listOf(red, yellow, blue, white))

        assertEquals(red, gradient[0])
        assertEquals(yellow, gradient[85])
        assertEquals(blue, gradient[170])
        assertEquals(white, gradient[255])
    }

    @Test
    fun gradientBetweenTwoStopsOfAFourStopGradientIsAnEvenBlend() {
        val gradient = colorGradient(listOf(red, yellow, red, yellow))

        // Index 1 is 3/255 of the way from red to yellow: green 3.
        assertEquals(red or (3 shl 8), gradient[1])
    }

    @Test
    fun paletteNeedsTwoToFourColours() {
        assertThrows(IllegalArgumentException::class.java) { PaletteColors(listOf(red)) }
        assertThrows(IllegalArgumentException::class.java) { PaletteColors(listOf(red, yellow, red, yellow, red)) }
    }

    @Test
    fun iterationColorsRunsFromTheFirstToTheLastOfThreeColours() {
        val blue = 0xFF0000FF.toInt()

        val colors = iterationColors(maxIterations = 100, palette = PaletteColors(listOf(red, yellow, blue)))

        assertEquals(red, colors[1])
        assertEquals(blue, colors[100])
    }

    private fun cyclic(cycleLength: Int): PaletteColors = PaletteColors(cyclic = true, cycleLength = cycleLength)

    @Test
    fun defaultPaletteIsNotCyclicWithCycleLength64() {
        val palette = PaletteColors()

        assertFalse(palette.cyclic)
        assertEquals(64, palette.cycleLength)
    }

    @Test
    fun cycleLengthMustBeInTwoToTenThousand() {
        assertThrows(IllegalArgumentException::class.java) { PaletteColors(cycleLength = 1) }
        assertThrows(IllegalArgumentException::class.java) { PaletteColors(cycleLength = 10_001) }
        assertEquals(2, PaletteColors(cycleLength = 2).cycleLength)
        assertEquals(10_000, PaletteColors(cycleLength = 10_000).cycleLength)
    }

    @Test
    fun parseCycleLengthAcceptsWholeNumbersInRange() {
        assertEquals(2, parseCycleLength("2"))
        assertEquals(64, parseCycleLength("64"))
        assertEquals(10_000, parseCycleLength("10000"))
    }

    @Test
    fun parseCycleLengthRejectsEmptyOutOfRangeAndNonNumericText() {
        assertNull(parseCycleLength(""))
        assertNull(parseCycleLength("1"))
        assertNull(parseCycleLength("10001"))
        assertNull(parseCycleLength("abc"))
    }

    @Test
    fun cyclicPaletteKeepsPointsInTheSetBlack() {
        assertEquals(0xFF000000.toInt(), iterationColors(maxIterations = 1000, palette = cyclic(64))[0])
    }

    @Test
    fun cyclicPaletteStartsWithTheFirstColourAndReachesTheLastHalfwayThroughTheCycle() {
        val colors = iterationColors(maxIterations = 1000, palette = cyclic(64))

        assertEquals(red, colors[1])
        assertEquals(yellow, colors[1 + 32])
    }

    @Test
    fun cyclicPaletteRepeatsEveryCycleLengthIterations() {
        val colors = iterationColors(maxIterations = 1000, palette = cyclic(64))

        for (iterations in 1..1000 - 64) {
            assertEquals("iterations $iterations", colors[iterations], colors[iterations + 64])
        }
    }

    @Test
    fun cyclicPaletteIsMirroredWithinACycle() {
        val colors = iterationColors(maxIterations = 1000, palette = cyclic(64))

        for (step in 1 until 64) {
            assertEquals("step $step", colors[1 + step], colors[1 + 64 - step])
        }
    }

    @Test
    fun cyclicPaletteRisesLinearlyToTheMiddleOfTheCycle() {
        val colors = iterationColors(maxIterations = 1000, palette = cyclic(4))

        assertEquals(listOf(0, 128, 255, 128, 0), (1..5).map { green(colors[it]) })
    }

    @Test
    fun cyclicPaletteOfLengthTwoAlternatesBetweenTheFirstAndLastColour() {
        val colors = iterationColors(maxIterations = 10, palette = cyclic(2))

        assertEquals(listOf(red, yellow, red, yellow), (1..4).map { colors[it] })
    }

    @Test
    fun cyclicColoursDoNotDependOnTheIterationLimit() {
        val small = iterationColors(maxIterations = 256, palette = cyclic(64))
        val large = iterationColors(maxIterations = 10_000, palette = cyclic(64))

        assertArrayEquals(small, large.copyOf(small.size))
    }

    @Test
    fun cycleLengthDoesNotChangeANonCyclicPalette() {
        val default = iterationColors(maxIterations = 1000, palette = PaletteColors())
        val otherLength = iterationColors(maxIterations = 1000, palette = PaletteColors(cycleLength = 7))

        assertArrayEquals(default, otherLength)
    }
}
