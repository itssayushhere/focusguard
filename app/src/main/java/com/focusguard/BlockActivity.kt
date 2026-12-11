package com.focusguard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class BlockActivity : Activity() {
    private lateinit var title: TextView
    private lateinit var quote: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = TextView(this).apply {
            textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        quote = TextView(this).apply {
            textSize = 19f; setTextColor(Color.parseColor("#C8C8D0")); gravity = Gravity.CENTER
            setPadding(0, 64, 0, 96)
        }
        val back = Button(this).apply { text = "Back to focus"; setOnClickListener { finish() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#101018"))
            setPadding(72, 72, 72, 72)
            addView(title); addView(quote); addView(back)
        })
        show(intent)
    }

    // singleTask: a second block while this is open lands here instead of stacking.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        title.text = if (intent.getStringExtra(EXTRA_REASON) == REASON_ADULT)
            "Close it.\nYou are stronger than this urge."
        else
            "Stop watching this brain rot.\nFocus."
        quote.text = Quotes.random()
    }

    companion object {
        const val EXTRA_REASON = "reason"
        const val REASON_SCROLL = "scroll"
        const val REASON_ADULT = "adult"
    }
}
