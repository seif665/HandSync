package com.handsync.nativeapp

import android.content.Context

data class HistoryEvent(val timestamp: Long, val source: String, val label: String)

/**
 * Pure list logic for the history log, kept free of Android calls so it can be unit tested.
 * Stored as one line per event: timestamp|source|label
 */
object HistoryLog {

    const val MAX_EVENTS = 300
    private const val SEP = "|"

    fun record(events: List<HistoryEvent>, event: HistoryEvent): List<HistoryEvent> =
        (listOf(event) + events).take(MAX_EVENTS)

    fun counts(events: List<HistoryEvent>): List<Pair<String, Int>> =
        events.groupingBy { it.label }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

    fun encode(events: List<HistoryEvent>): String =
        events.joinToString("\n") { "${it.timestamp}$SEP${it.source}$SEP${it.label}" }

    fun decode(text: String): List<HistoryEvent> {
        if (text.isBlank()) return emptyList()
        return text.split("\n").mapNotNull { line ->
            val parts = line.split(SEP)
            if (parts.size != 3) return@mapNotNull null
            val time = parts[0].toLongOrNull() ?: return@mapNotNull null
            HistoryEvent(time, parts[1], parts[2])
        }
    }
}

/** Saves the log on the phone, so it survives closing the app. */
class HistoryStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("handsync_history", Context.MODE_PRIVATE)

    fun events(): List<HistoryEvent> = HistoryLog.decode(prefs.getString(KEY, "") ?: "")

    fun record(label: String, source: String) {
        if (label.isBlank() || label == GestureLabels.NONE) return
        val updated = HistoryLog.record(events(), HistoryEvent(System.currentTimeMillis(), source, label))
        prefs.edit().putString(KEY, HistoryLog.encode(updated)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "events"
    }
}
