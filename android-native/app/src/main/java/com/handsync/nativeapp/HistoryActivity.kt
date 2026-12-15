package com.handsync.nativeapp

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shows the log of recognised gestures with counts, read from local storage. */
class HistoryActivity : ComponentActivity() {

    companion object {
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
        private const val CARD = 0xFF16232F.toInt()
    }

    private lateinit var store: HistoryStore
    private lateinit var summaryView: TextView
    private lateinit var countsContainer: LinearLayout
    private lateinit var eventsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = HistoryStore(this)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(26))
            setBackgroundColor(BG)
        }
        val scroll = ScrollView(this).apply {
            addView(page)
            setBackgroundColor(BG)
        }
        setContentView(scroll)

        page.addView(TextView(this).apply {
            text = "HANDSYNC AI"
            textSize = 13f
            setTextColor(MUTED)
            letterSpacing = 0.12f
        })
        page.addView(TextView(this).apply {
            text = "History and statistics"
            textSize = 25f
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(12))
        })

        summaryView = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFE9C46A.toInt())
            setPadding(0, 0, 0, dp(16))
        }
        page.addView(summaryView)

        page.addView(sectionLabel("COUNTS"))
        countsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(countsContainer)

        page.addView(sectionLabel("RECENT"))
        eventsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(eventsContainer)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(makeButton("Refresh") { render() })
        buttons.addView(makeButton("Clear history") {
            store.clear()
            render()
        })
        page.addView(buttons, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        page.addView(makeButton("Back to sections") { finish() })

        render()
    }

    private fun render() {
        val events = store.events()
        summaryView.text = when {
            events.isEmpty() -> "Nothing recorded yet. Use gesture recognition, team recognition or learning mode."
            else -> "${events.size} events recorded · ${countsLine(events)}"
        }
        countsContainer.removeAllViews()
        for ((label, count) in HistoryLog.counts(events)) {
            countsContainer.addView(row(GestureLabels.friendlyName(label), count.toString()))
        }
        eventsContainer.removeAllViews()
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        for (event in events.take(12)) {
            eventsContainer.addView(
                row("${GestureLabels.friendlyName(event.label)} · ${event.source}", format.format(Date(event.timestamp)))
            )
        }
    }

    private fun countsLine(events: List<HistoryEvent>): String {
        val counts = HistoryLog.counts(events)
        return if (counts.isEmpty()) "no gestures" else "top: ${GestureLabels.friendlyName(counts[0].first)} ×${counts[0].second}"
    }

    private fun row(left: String, right: String): LinearLayout {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = dp(10).toFloat()
            }
        }
        line.addView(TextView(this).apply {
            text = left
            textSize = 14f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        line.addView(TextView(this).apply {
            text = right
            textSize = 14f
            setTextColor(0xFF4BDCC5.toInt())
        })
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(line)
        }
        return wrapper
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 11f
        setTextColor(MUTED)
        letterSpacing = 0.1f
        setPadding(0, dp(6), 0, dp(8))
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(0xFF1B2A3A.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0xFF2A4157.toInt())
        }
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            0, dp(50), 1f
        ).apply { bottomMargin = dp(10); marginEnd = dp(6) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
