package com.handsync.nativeapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignAlphabetTest {

    private val alphabet = SignAlphabet.Alphabet(
        "test", "ar",
        listOf(SignLetter("ا", "DUUUU"), SignLetter("ب", "UDUUU"))
    )

    @Test
    fun letterIsFoundFromPattern() {
        assertEquals("ا", SignAlphabet.letterFor(alphabet, "DUUUU"))
        assertEquals("ب", SignAlphabet.letterFor(alphabet, "UDUUU"))
        assertNull(SignAlphabet.letterFor(alphabet, "DDDDD"))
    }

    @Test
    fun wordBufferBuildsWords() {
        val buffer = WordBuffer()
        buffer.add("س"); buffer.add("ل"); buffer.add("ا"); buffer.add("م")
        assertEquals("سلام", buffer.text())
    }

    @Test
    fun spaceAndBackspaceWork() {
        val buffer = WordBuffer()
        buffer.add("ا"); buffer.space(); buffer.add("ب")
        assertEquals("ا ب", buffer.text())
        buffer.backspace()
        assertEquals("ا ", buffer.raw())
        buffer.space() // no double space
        assertEquals("ا ", buffer.raw())
    }

    @Test
    fun bufferIsCapped() {
        val buffer = WordBuffer(maxLength = 3)
        repeat(10) { buffer.add("ا") }
        assertEquals("ااا", buffer.text())
    }

    @Test
    fun clearEmptiesTheWord() {
        val buffer = WordBuffer()
        buffer.add("ب"); buffer.clear()
        assertEquals("", buffer.text())
    }
}
