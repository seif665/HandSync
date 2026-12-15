package com.handsync.nativeapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryLogTest {

    private fun event(time: Long, label: String, source: String = "Gesture recognition") =
        HistoryEvent(time, source, label)

    @Test
    fun newestEventComesFirst() {
        val list = HistoryLog.record(emptyList(), event(1, "Open_Palm"))
        val list2 = HistoryLog.record(list, event(2, "Closed_Fist"))
        assertEquals("Closed_Fist", list2.first().label)
        assertEquals(2, list2.size)
    }

    @Test
    fun logIsCappedAtTheMaximum() {
        var list = emptyList<HistoryEvent>()
        repeat(HistoryLog.MAX_EVENTS + 25) { list = HistoryLog.record(list, event(it.toLong(), "Victory")) }
        assertEquals(HistoryLog.MAX_EVENTS, list.size)
        assertEquals((HistoryLog.MAX_EVENTS + 24).toLong(), list.first().timestamp)
    }

    @Test
    fun countsAreSortedByFrequency() {
        val events = listOf(
            event(1, "Victory"), event(2, "Victory"), event(3, "Open_Palm"), event(4, "Victory"), event(5, "Closed_Fist")
        )
        val counts = HistoryLog.counts(events)
        assertEquals("Victory" to 3, counts[0])
        assertEquals(3, counts.size)
    }

    @Test
    fun encodeAndDecodeRoundTrip() {
        val events = listOf(event(1000, "Open_Palm", "Gesture recognition"), event(2000, "Member 3", "Team recognition"))
        val decoded = HistoryLog.decode(HistoryLog.encode(events))
        assertEquals(events, decoded)
    }

    @Test
    fun badLinesAreSkipped() {
        val text = "1000|Gesture recognition|Open_Palm\nnot a line\n2000|Learning mode|Victory"
        val decoded = HistoryLog.decode(text)
        assertEquals(2, decoded.size)
        assertTrue(decoded.any { it.label == "Victory" })
    }

    @Test
    fun emptyTextGivesEmptyList() {
        assertTrue(HistoryLog.decode("").isEmpty())
    }
}
