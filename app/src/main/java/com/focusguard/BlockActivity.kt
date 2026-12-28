package com.focusguard

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.Animatable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class BlockActivity : Activity() {
    private lateinit var kicker: TextView
    private lateinit var title: TextView
    private lateinit var quote: TextView
    private lateinit var reflect: TextView
    private lateinit var phrase: EditText
    private lateinit var giveUp: Button
    private lateinit var logo: ImageView
    private lateinit var picture: ImageView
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
        kicker = Ui.label(this, "")
        title = Ui.title(this, "", 46f).apply { setPadding(0, Ui.dp(context, 8), 0, Ui.dp(context, 8)) }
        quote = Ui.body(this, "", Ui.PAPER).apply {
            textSize = 18f; setPadding(Ui.dp(context, 16), 0, 0, 0)
        }
        reflect = Ui.body(this, "").apply {
            setPadding(0, 0, 0, Ui.dp(context, 24))
            text = "Be honest with yourself for a moment:\n\n" +
                "• Is an urge making this decision for you right now?\n" +
                "• How did you feel the last time you gave in?\n" +
                "• Will you be proud of this tomorrow morning?\n" +
                "• What will you do with the time and energy you get back?\n\n" +
                "You set up FocusGuard on a clear-headed day. Trust that version of you. " +
                "If you still want to go ahead, wait for the timer and type:\n\n\"$PHRASE\""
        }
        val back = Ui.button(this, "Back to focus") { leave() }
        phrase = Ui.input(this, "Type the sentence above").apply {
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = updateGiveUp()
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        giveUp = Ui.button(this, "", primary = false) { giveUp() }
        val c = this
        logo = ImageView(this).apply { setImageResource(R.drawable.ic_logo) }
        picture = ImageView(this).apply {
            tag = "picture"
            adjustViewBounds = true
            setPadding(0, 0, 0, Ui.dp(context, 20))
            // Leaves the message and buttons on the first screen.
            maxHeight = resources.displayMetrics.heightPixels * 35 / 100
        }
        val root = ScrollView(this).apply {
            setBackgroundColor(Ui.INK)
            isFillViewport = true
            addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Ui.dp(c, 24), Ui.dp(c, 32), Ui.dp(c, 24), Ui.dp(c, 32))
                addView(logo, LinearLayout.LayoutParams(Ui.dp(c, 64), Ui.dp(c, 64)))
                addView(picture, LinearLayout.LayoutParams(-1, -2))
                addView(kicker); addView(title)
                addView(View(c).apply { setBackgroundColor(Ui.AMBER) }, LinearLayout.LayoutParams(Ui.dp(c, 72), Ui.dp(c, 4)))
                addView(Ui.gap(c, 28))
                // Quote with a pink bar on its left, like the site's call-outs.
                addView(LinearLayout(c).apply {
                    addView(View(c).apply { setBackgroundColor(Ui.SIGNAL) }, LinearLayout.LayoutParams(Ui.dp(c, 3), -1))
                    addView(quote, LinearLayout.LayoutParams(0, -2, 1f))
                })
                addView(Ui.gap(c, 28))
                addView(reflect); addView(back); addView(Ui.gap(c, 24)); addView(phrase); addView(Ui.gap(c, 10)); addView(giveUp)
            })
        }
        setContentView(root)
        Ui.edgeToEdge(this, root)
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
        quote.text = BlockMedia.message(this)
        val drawable = BlockMedia.pictures(this).shuffled().firstNotNullOfOrNull { BlockMedia.load(it, 1440) }
        picture.setImageDrawable(drawable)
        picture.visibility = if (drawable != null) View.VISIBLE else View.GONE
        logo.visibility = if (drawable != null) View.GONE else View.VISIBLE
        (drawable as? Animatable)?.start()
        val pause = reason == REASON_GUARD || reason == REASON_UNTICK
        title.text = when (reason) {
            REASON_ADULT -> "Close it.\nYou are stronger than this urge."
            REASON_SCROLL -> "Stop watching this brain rot.\nFocus."
            REASON_TIME -> "Time's up.\nYou set this limit for a reason."
            else -> "Wait.\nWhy are you doing this?"
        }.uppercase()
        kicker.text = when (reason) {
            REASON_ADULT -> "SIGNAL BLOCKED // ADULT CONTENT"
            REASON_SCROLL -> "SIGNAL BLOCKED // ENDLESS FEED"
            REASON_TIME -> "LIMIT REACHED // DONE FOR TODAY"
            else -> "OVERRIDE REQUESTED // COOL DOWN"
        }
        for (v in listOf(reflect, phrase, giveUp)) v.visibility = if (pause) View.VISIBLE else View.GONE
        giveUp.removeCallbacks(tick)
        if (pause) {
            phrase.text.clear()
            secondsLeft = if (reason == REASON_GUARD) GUARD_WAIT_SECONDS else WAIT_SECONDS
            giveUp.postDelayed(tick, 1_000)
        }
        updateGiveUp()
    }

    private fun updateGiveUp() {
        val typed = phrase.text.toString().trim().equals(PHRASE, ignoreCase = true)
        giveUp.isEnabled = secondsLeft <= 0 && typed
        giveUp.alpha = if (giveUp.isEnabled) 1f else 0.45f
        giveUp.text = when {
            secondsLeft > 0 -> "Think about it… %d:%02d".format(secondsLeft / 60, secondsLeft % 60)
            reason == REASON_UNTICK -> when {
                intent.hasExtra(EXTRA_WORD) -> "Unblock this word"
                intent.hasExtra(EXTRA_MINUTES) -> "Allow ${Ui.duration(intent.getIntExtra(EXTRA_MINUTES, 0))} a day"
                intent.hasExtra(EXTRA_TIMER) -> "Remove this limit"
                else -> "Stop watching this app"
            }
            else -> "Pause protection for 5 minutes"
        }
    }

    private fun giveUp() {
        if (reason == REASON_UNTICK) {
            intent.getStringExtra(EXTRA_PKG)?.let { WatchList.set(this, WatchList.get(this) - it) }
            intent.getStringExtra(EXTRA_TIMER)?.let {
                WatchList.setTimer(this, it, if (intent.hasExtra(EXTRA_MINUTES)) intent.getIntExtra(EXTRA_MINUTES, 0) else null)
            }
            intent.getStringExtra(EXTRA_WORD)?.let { WatchList.setUserWords(this, WatchList.userWords(this) - it) }
        } else {
            WatchList.unlock(this, UNLOCK_MS)
        }
        finish()
    }

    companion object {
        const val EXTRA_REASON = "reason"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_WORD = "word"
        const val EXTRA_TIMER = "timer"     // package whose daily limit is raised, or removed without EXTRA_MINUTES
        const val EXTRA_MINUTES = "minutes"
        const val REASON_SCROLL = "scroll"
        const val REASON_ADULT = "adult"
        const val REASON_TIME = "time"     // today's limit for the app is used up
        const val REASON_GUARD = "guard"   // trying to turn FocusGuard off or uninstall it
        const val REASON_UNTICK = "untick" // unticking an app in the watch list, removing a blocked word, or loosening a limit
        const val PHRASE = "I am sure and I will not regret this"
        private const val WAIT_SECONDS = 5 * 60
        // Turning off or uninstalling: longer, so there is time to understand what you are about to undo.
        private const val GUARD_WAIT_SECONDS = 10 * 60
        private const val UNLOCK_MS = 5 * 60_000L
    }
}
