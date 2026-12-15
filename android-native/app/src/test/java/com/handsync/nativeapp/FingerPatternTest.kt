package com.handsync.nativeapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerPatternTest {

    @Test
    fun curlsBecomeUpDownLetters() {
        assertEquals("UUUUU", FingerPattern.fromCurls(listOf(0, 10, 20, 30, 40)))
        assertEquals("DDDDD", FingerPattern.fromCurls(listOf(180, 170, 160, 150, 140)))
    }

    @Test
    fun halfBentFingersAreUnknown() {
        assertEquals("U?UUU", FingerPattern.fromCurls(listOf(10, 90, 20, 30, 40)))
        assertFalse(FingerPattern.isComplete("U?UUU"))
    }

    @Test
    fun stabilizerNeedsRepeatedFrames() {
        val s = PatternStabilizer(requiredFrames = 3)
        assertEquals("?????", s.offer("DUUUU"))
        assertEquals("?????", s.offer("DUUUU"))
        assertEquals("DUUUU", s.offer("DUUUU"))
    }

    @Test
    fun incompletePatternNeverBecomesStable() {
        val s = PatternStabilizer(requiredFrames = 2)
        repeat(5) { s.offer("U?UUU") }
        assertEquals("?????", s.stable)
    }

    @Test
    fun rosterMatchFindsTheMember() {
        val members = listOf(
            TeamMember("Aya", "7", "DUUUU"),
            TeamMember("Omar", "8", "UUDDU")
        )
        assertEquals("Omar", TeamRoster.match(members, "UUDDU")?.name)
        assertNull(TeamRoster.match(members, "UUUUU"))
    }
}
