package com.handsync.nativeapp

import android.content.Intent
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

/** Home screen: one entry per section of the project. */
class MainMenuActivity : ComponentActivity() {

    companion object {
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
        private const val CARD = 0xFF1B2A3A.toInt()
        private const val CARD_EDGE = 0xFF2A4157.toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(30))
            setBackgroundColor(BG)
        }
        val scroll = ScrollView(this).apply {
            addView(page)
            setBackgroundColor(BG)
        }
        setContentView(scroll)

        page.addView(TextView(this).apply {
            text = "HANDSYNC AI"
            textSize = 26f
            setTextColor(Color.WHITE)
            letterSpacing = 0.06f
        })
        page.addView(TextView(this).apply {
            text = "Robotic hand control · on-device AI"
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, dp(4), 0, dp(20))
        })

        addSection(
            page,
            "Live hand control",
            "Camera to ESP32 hand mirroring",
            Intent(this, MainActivity::class.java)
        )
        addSection(
            page,
            "Gesture recognition",
            "Open palm, fist, victory, thumbs up",
            Intent(this, GestureActivity::class.java)
        )
        addSection(
            page,
            "Sign language assistant",
            "Finger-spelled letters build words and are spoken aloud",
            Intent(this, SignActivity::class.java)
        )
        addSection(
            page,
            "Team recognition",
            "Each team member's finger pattern shows their name, number and photo",
            Intent(this, TeamActivity::class.java)
        )
        addSection(
            page,
            "Learning mode",
            "Copy the target gesture and get told if you got it right",
            Intent(this, LearningActivity::class.java)
        )
        addSection(
            page,
            "History and statistics",
            "Every recognised gesture, with counts and stats",
            Intent(this, HistoryActivity::class.java)
        )

        page.addView(TextView(this).apply {
            text = "All processing happens on the phone. Nothing is uploaded."
            textSize = 12f
            setTextColor(MUTED)
            setPadding(dp(6), dp(12), dp(6), 0)
        })
    }

    private fun addSection(page: LinearLayout, title: String, subtitle: String, intent: Intent) {
        val button = Button(this).apply {
            text = title
            isAllCaps = false
            textSize = 17f
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), CARD_EDGE)
            }
            setOnClickListener { startActivity(intent) }
        }
        page.addView(button, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        page.addView(TextView(this).apply {
            text = subtitle
            textSize = 12f
            setTextColor(MUTED)
            setPadding(dp(8), dp(6), dp(8), dp(16))
        })
    }

    private fun placeholderIntent(title: String, body: String): Intent =
        Intent(this, PlaceholderActivity::class.java)
            .putExtra(PlaceholderActivity.EXTRA_TITLE, title)
            .putExtra(PlaceholderActivity.EXTRA_BODY, body)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
