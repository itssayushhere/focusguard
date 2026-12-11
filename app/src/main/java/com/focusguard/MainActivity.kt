package com.focusguard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        val info = TextView(this).apply {
            text = "FocusGuard sends you home when you start scrolling Reels, Shorts or TikTok, " +
                "and when adult content shows up on screen.\n\nTurn it on under Accessibility → FocusGuard."
            setTextColor(Color.parseColor("#C8C8D0")); textSize = 16f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        val open = Button(this).apply {
            text = "Open accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#101018"))
            setPadding(72, 72, 72, 72)
            addView(status); addView(info); addView(open)
        })
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        status.text = if (enabled) "✅ FocusGuard is ON" else "⚠️ FocusGuard is OFF"
    }
}
