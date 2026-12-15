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

/** Stand-in screen for a section that is not built yet. */
class PlaceholderActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TITLE = "section_title"
        const val EXTRA_BODY = "section_body"
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Section"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "This section is coming next."

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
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
            text = title
            textSize = 26f
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(14))
        })
        page.addView(TextView(this).apply {
            text = body
            textSize = 15f
            setTextColor(0xFFC9D6E2.toInt())
            setLineSpacing(dp(6).toFloat(), 1f)
        })
        page.addView(TextView(this).apply {
            text = "Not implemented yet."
            textSize = 13f
            setTextColor(0xFFE9C46A.toInt())
            setPadding(0, dp(20), 0, dp(20))
        })

        val back = Button(this).apply {
            text = "Back to sections"
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xFF1B2A3A.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0xFF2A4157.toInt())
            }
            setOnClickListener { finish() }
        }
        page.addView(back, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(54)
        ))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
