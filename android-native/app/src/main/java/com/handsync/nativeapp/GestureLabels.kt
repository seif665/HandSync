package com.handsync.nativeapp

/** Maps MediaPipe gesture labels to display names and stabilises flickering results. */
object GestureLabels {
    const val NONE = "None"

    private val friendly = mapOf(
        "Closed_Fist" to "Fist",
        "Open_Palm" to "Open palm",
        "Pointing_Up" to "Pointing up",
        "Thumb_Down" to "Thumbs down",
        "Thumb_Up" to "Thumbs up",
        "Victory" to "Victory",
        "ILoveYou" to "I love you"
    )

    fun friendlyName(label: String?): String {
        if (label == null || label.isEmpty() || label == NONE) return "No gesture"
        return friendly[label] ?: label.replace('_', ' ')
    }
}

/**
 * Requires a label to repeat for [requiredFrames] consecutive frames before it becomes
 * the displayed gesture, so a single misread frame does not change the screen.
 */
class GestureStabilizer(
    private val requiredFrames: Int = 5,
    private val minScore: Float = 0.5f
) {
    var stable: String = GestureLabels.NONE
        private set

    private var candidate: String = GestureLabels.NONE
    private var count: Int = 0

    fun offer(rawLabel: String?, score: Float): String {
        val next = if (rawLabel.isNullOrEmpty() || score < minScore) GestureLabels.NONE else rawLabel
        if (next == candidate) {
            count++
        } else {
            candidate = next
            count = 1
        }
        if (count >= requiredFrames) stable = candidate
        return stable
    }

    fun reset() {
        stable = GestureLabels.NONE
        candidate = GestureLabels.NONE
        count = 0
    }
}
