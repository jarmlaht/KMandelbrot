package com.example.kmandelbrot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ImageFileNameTest {

    @Test
    fun emptyOrBlankNameIsEmpty() {
        assertEquals(FileNameError.EMPTY, imageFileNameError(""))
        assertEquals(FileNameError.EMPTY, imageFileNameError("   "))
    }

    @Test
    fun nameWithAnInvalidCharacterIsRejected() {
        for (character in "/\\:*?\"<>|") {
            assertEquals(FileNameError.INVALID_CHARACTER, imageFileNameError("a${character}b"))
        }
    }

    @Test
    fun timestampNameIsValid() {
        assertNull(imageFileNameError("1766400000000"))
    }

    @Test
    fun nameWithSpacesAndPunctuationIsValid() {
        assertNull(imageFileNameError("seahorse valley (2).v1"))
    }

    @Test
    fun pngExtensionIsAdded() {
        assertEquals("1766400000000.png", pngFileName("1766400000000"))
    }

    @Test
    fun surroundingSpacesAreRemoved() {
        assertEquals("spiral.png", pngFileName("  spiral "))
    }

    @Test
    fun typedPngExtensionIsNotAddedTwice() {
        assertEquals("spiral.png", pngFileName("spiral.png"))
        assertEquals("spiral.PNG", pngFileName("spiral.PNG"))
    }

    @Test
    fun invalidNameCannotBeTurnedIntoAFileName() {
        assertThrows(IllegalArgumentException::class.java) { pngFileName("a/b") }
    }
}
