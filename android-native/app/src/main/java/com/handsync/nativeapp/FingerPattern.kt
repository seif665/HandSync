package com.handsync.nativeapp

/**
 * Turns five finger curl values (0 = straight, 180 = fully bent) into a five-letter
 * pattern, thumb to pinky: U = up, D = down, ? = in between, so a half-bent finger
 * never counts as a match.
 */
object FingerPattern {

    const val UP_MAX = 60
    const val DOWN_MIN = 120
    const val UNKNOWN = '?'

    fun fromCurls(curls: List<Int>): String {
        if (curls.size < 5) return "?????"
        return curls.take(5).joinToString("") { value ->
            when {
                value <= UP_MAX -> "U"
                value >= DOWN_MIN -> "D"
                else -> UNKNOWN.toString()
            }
        }
    }

    fun isComplete(pattern: String): Boolean = pattern.length == 5 && !pattern.contains(UNKNOWN)
}

/** Requires the same pattern on [requiredFrames] frames in a row before it counts. */
class PatternStabilizer(
    private val requiredFrames: Int = 5
) {
    var stable: String = "?????"
        private set

    private var candidate: String = "?????"
    private var count: Int = 0

    fun offer(pattern: String): String {
        val next = if (FingerPattern.isComplete(pattern)) pattern else "?????"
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
        stable = "?????"
        candidate = "?????"
        count = 0
    }
}
