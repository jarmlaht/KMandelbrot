package com.example.kmandelbrot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteBoxesTest {

    private val blue = 0xFF0000FF.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private val defaultBoxes = listOf(COLOR_RED, COLOR_YELLOW, null, null)
    private val threeColors = listOf(COLOR_RED, COLOR_YELLOW, blue, null)
    private val fourColors = listOf(COLOR_RED, COLOR_YELLOW, blue, white)

    @Test
    fun defaultPaletteFillsTheFirstTwoBoxes() {
        assertEquals(defaultBoxes, paletteBoxes(PaletteColors()))
    }

    @Test
    fun paletteOfFourColoursFillsAllBoxes() {
        assertEquals(fourColors, paletteBoxes(PaletteColors(fourColors.filterNotNull())))
    }

    @Test
    fun paletteIsMadeOfTheFilledBoxesInOrder() {
        assertEquals(PaletteColors(listOf(COLOR_RED, COLOR_YELLOW, blue)), paletteOf(threeColors))
        assertEquals(PaletteColors(), paletteOf(defaultBoxes))
    }

    @Test
    fun firstThreeBoxesCanAlwaysBeSelected() {
        for (index in 0..2) {
            assertTrue("box $index", canSelectBox(defaultBoxes, index))
        }
    }

    @Test
    fun fourthBoxCanBeSelectedOnlyWhenTheThirdHasAColour() {
        assertFalse(canSelectBox(defaultBoxes, 3))
        assertTrue(canSelectBox(threeColors, 3))
    }

    @Test
    fun colourIsSetInTheGivenBoxOnly() {
        assertEquals(listOf(COLOR_RED, blue, null, null), withBoxColor(defaultBoxes, 1, blue))
        assertEquals(threeColors, withBoxColor(defaultBoxes, 2, blue))
    }

    @Test
    fun colourCannotBeSetInABoxThatCannotBeSelected() {
        assertThrows(IllegalArgumentException::class.java) { withBoxColor(defaultBoxes, 3, blue) }
    }

    @Test
    fun firstTwoColoursCannotBeRemoved() {
        assertFalse(canRemoveColor(fourColors, 0))
        assertFalse(canRemoveColor(fourColors, 1))
    }

    @Test
    fun emptyBoxCannotBeEmptied() {
        assertFalse(canRemoveColor(defaultBoxes, 2))
        assertFalse(canRemoveColor(threeColors, 3))
    }

    @Test
    fun filledOptionalBoxesCanBeEmptied() {
        assertTrue(canRemoveColor(fourColors, 2))
        assertTrue(canRemoveColor(fourColors, 3))
    }

    @Test
    fun removingTheFourthColourEmptiesItsBox() {
        assertEquals(threeColors, withColorRemoved(fourColors, 3))
    }

    @Test
    fun removingTheThirdColourMovesTheFourthIntoItsBox() {
        assertEquals(listOf(COLOR_RED, COLOR_YELLOW, white, null), withColorRemoved(fourColors, 2))
    }

    @Test
    fun removingTheOnlyOptionalColourLeavesTheDefaultBoxes() {
        assertEquals(defaultBoxes, withColorRemoved(threeColors, 2))
    }

    @Test
    fun aColourThatCannotBeRemovedIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { withColorRemoved(fourColors, 0) }
    }
}
