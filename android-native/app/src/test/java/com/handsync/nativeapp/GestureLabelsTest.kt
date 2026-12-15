package com.handsync.nativeapp

import org.junit.Assert.assertEquals
import org.junit.Test

class GestureLabelsTest {

    @Test
    fun friendlyNameMapsKnownLabels() {
        assertEquals("Open palm", GestureLabels.friendlyName("Open_Palm"))
        assertEquals("Fist", GestureLabels.friendlyName("Closed_Fist"))
        assertEquals("Victory", GestureLabels.friendlyName("Victory"))
        assertEquals("Thumbs up", GestureLabels.friendlyName("Thumb_Up"))
    }

    @Test
    fun friendlyNameHandlesMissingOrUnknownLabels() {
        assertEquals("No gesture", GestureLabels.friendlyName(null))
        assertEquals("No gesture", GestureLabels.friendlyName(GestureLabels.NONE))
        assertEquals("Some new label", GestureLabels.friendlyName("Some_new_label"))
    }

    @Test
    fun stabilizerNeedsRepeatedFramesBeforeCommitting() {
        val stabilizer = GestureStabilizer(requiredFrames = 3, minScore = 0.5f)
        assertEquals("None", stabilizer.offer("Open_Palm", 0.9f))
        assertEquals("None", stabilizer.offer("Open_Palm", 0.9f))
        assertEquals("Open_Palm", stabilizer.offer("Open_Palm", 0.9f))
    }

    @Test
    fun singleMisreadFrameDoesNotChangeTheDisplayedGesture() {
        val stabilizer = GestureStabilizer(requiredFrames = 3, minScore = 0.5f)
        repeat(3) { stabilizer.offer("Open_Palm", 0.9f) }
        assertEquals("Open_Palm", stabilizer.offer("Closed_Fist", 0.9f))
        assertEquals("Open_Palm", stabilizer.offer("Open_Palm", 0.9f))
    }

    @Test
    fun lowConfidenceReadingsCountAsNoGesture() {
        val stabilizer = GestureStabilizer(requiredFrames = 2, minScore = 0.6f)
        assertEquals("None", stabilizer.offer("Victory", 0.4f))
        assertEquals("None", stabilizer.offer("Victory", 0.4f))
        assertEquals("None", stabilizer.stable)
    }

    @Test
    fun resetClearsTheDisplayedGesture() {
        val stabilizer = GestureStabilizer(requiredFrames = 2, minScore = 0.5f)
        repeat(2) { stabilizer.offer("Thumb_Up", 0.9f) }
        assertEquals("Thumb_Up", stabilizer.stable)
        stabilizer.reset()
        assertEquals("None", stabilizer.stable)
    }
}
