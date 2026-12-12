package com.focusguard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class BlockActivity : Activity() {
    private lateinit var title: TextView
    private lateinit var quote: TextView
    private lateinit var reflect: TextView
    private lateinit var phrase: EditText
    private lateinit var giveUp: Button
    private var reason: String? = null
    private var secondsLeft = 0
    private val tick = object : Runnable {
        override fun run() {
            if (--secondsLeft > 0) giveUp.postDelayed(this, 1_000)
            updateGiveUp()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = TextView(this).apply {
            textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        quote = TextView(this).apply {
            textSize = 19f; setTextColor(Color.parseColor("#C8C8D0")); gravity = Gravity.CENTER
            setPadding(0, 64, 0, 64)
        }
        reflect = TextView(this).apply {
            textSize = 16f; setTextColor(Color.parseColor("#E8E8F0"))
            setPadding(0, 0, 0, 48)
            text = "Be honest with yourself for a moment:\n\n" +
                "• Is an urge making this decision for you right now?\n" +
                "• How did you feel the last time you gave in?\n" +
                "• Will you be proud of this tomorrow morning?\n" +
                "• What will you do with the time and energy you get back?\n\n" +
                "You set up FocusGuard on a clear-headed day. Trust that version of you. " +
                "If you still want to go ahead, wait for the timer and type:\n\n\"$PHRASE\""
        }
        val back = Button(this).apply { text = "Back to focus"; setOnClickListener { leave() } }
        phrase = EditText(this).apply {
            hint = "Type the sentence above"
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = updateGiveUp()
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        giveUp = Button(this).apply { setOnClickListener { giveUp() } }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#101018"))
            isFillViewport = true
            addView(LinearLayout(this@BlockActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(72, 72, 72, 72)
                addView(title); addView(quote); addView(reflect); addView(back); addView(phrase); addView(giveUp)
            })
        })
        show(intent)
    }

    // singleTask: a second block while this is open lands here instead of stacking.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    @Deprecated("Still called with targetSdk 35 while predictive back is not opted in.")
    override fun onBackPressed() = leave()

    /** Home, not back into the app that was blocked. Unticking came from our own screen, so it just closes. */
    private fun leave() {
        if (reason != REASON_UNTICK) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

    override fun onDestroy() {
        giveUp.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun show(intent: Intent) {
        reason = intent.getStringExtra(EXTRA_REASON)
        quote.text = Quotes.random()
        val pause = reason == REASON_GUARD || reason == REASON_UNTICK
        title.text = when (reason) {
            REASON_ADULT -> "Close it.\nYou are stronger than this urge."
            REASON_SCROLL -> "Stop watching this brain rot.\nFocus."
            else -> "Wait.\nWhy are you doing this?"
        }
        for (v in listOf(reflect, phrase, giveUp)) v.visibility = if (pause) View.VISIBLE else View.GONE
        giveUp.removeCallbacks(tick)
        if (pause) {
            phrase.text.clear()
            secondsLeft = WAIT_SECONDS
            giveUp.postDelayed(tick, 1_000)
        }
        updateGiveUp()
    }

    private fun updateGiveUp() {
        val typed = phrase.text.toString().trim().equals(PHRASE, ignoreCase = true)
        giveUp.isEnabled = secondsLeft <= 0 && typed
        giveUp.text = when {
            secondsLeft > 0 -> "Think about it… %d:%02d".format(secondsLeft / 60, secondsLeft % 60)
            reason == REASON_UNTICK -> "Stop watching this app"
            else -> "Pause protection for 5 minutes"
        }
    }

    private fun giveUp() {
        if (reason == REASON_UNTICK) {
            intent.getStringExtra(EXTRA_PKG)?.let { WatchList.set(this, WatchList.get(this) - it) }
        } else {
            WatchList.unlock(this, UNLOCK_MS)
        }
        finish()
    }

    companion object {
        const val EXTRA_REASON = "reason"
        const val EXTRA_PKG = "pkg"
        const val REASON_SCROLL = "scroll"
        const val REASON_ADULT = "adult"
        const val REASON_GUARD = "guard"   // trying to turn FocusGuard off or uninstall it
        const val REASON_UNTICK = "untick" // unticking an app in the watch list
        const val PHRASE = "I am sure and I will not regret this"
        private const val WAIT_SECONDS = 90
        private const val UNLOCK_MS = 5 * 60_000L
    }
}
