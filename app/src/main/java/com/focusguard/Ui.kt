package com.focusguard

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** The ayushmanyadav.in look: near-black ink, neon cyan / amber / pink, cut corners, condensed caps, mono labels. */
object Ui {
    const val INK = 0xFF07060B.toInt()
    const val INK2 = 0xFF100E17.toInt()
    const val INK3 = 0xFF1A1724.toInt()
    const val CYAN = 0xFF19F0FF.toInt()
    const val AMBER = 0xFFF5E50A.toInt()
    const val SIGNAL = 0xFFFF2E88.toInt()
    const val PAPER = 0xFFECEAF4.toInt()
    const val MUTED = 0xFF8B88A0.toInt()
    const val LINE = 0x2919F0FF // cyan at 16%

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private var display: Typeface? = null
    fun display(c: Context) = display ?: c.resources.getFont(R.font.big_shoulders).also { display = it }

    /** Rectangle with the top-right and bottom-left corners cut off, like the site's cards and buttons. */
    class Cut(private val fill: Int, private val stroke: Int = 0, private val cut: Float = 28f) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f }
        override fun draw(canvas: Canvas) {
            val b = bounds
            val l = b.left.toFloat(); val t = b.top.toFloat(); val r = b.right.toFloat(); val btm = b.bottom.toFloat()
            val path = Path().apply {
                moveTo(l, t); lineTo(r - cut, t); lineTo(r, t + cut); lineTo(r, btm)
                lineTo(l + cut, btm); lineTo(l, btm - cut); close()
            }
            paint.style = Paint.Style.FILL; paint.color = fill
            canvas.drawPath(path, paint)
            if (stroke != 0) { paint.style = Paint.Style.STROKE; paint.color = stroke; canvas.drawPath(path, paint) }
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
        @Deprecated("Required override") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Big condensed headline. */
    fun title(c: Context, text: String, sp: Float = 44f) = TextView(c).apply {
        this.text = text.uppercase(); typeface = display(c); textSize = sp; setTextColor(PAPER)
        includeFontPadding = false
    }

    /** Small spaced-out mono label, e.g. "NEURAL OS V2 // CYBERWARE ONLINE". */
    fun label(c: Context, text: String, color: Int = CYAN) = TextView(c).apply {
        this.text = text.uppercase(); typeface = Typeface.MONOSPACE; textSize = 12f; setTextColor(color)
        letterSpacing = 0.18f
    }

    fun body(c: Context, text: String, color: Int = PAPER) = TextView(c).apply {
        this.text = text; textSize = 15f; setTextColor(color); setLineSpacing(0f, 1.2f)
    }

    /** Amber cut-corner button with black mono text; secondary is dark with a cyan edge. */
    fun button(c: Context, text: String, primary: Boolean = true, onClick: () -> Unit) = Button(c).apply {
        this.text = text.uppercase(); typeface = Typeface.MONOSPACE; textSize = 13f; letterSpacing = 0.15f
        setTextColor(if (primary) INK else PAPER)
        background = if (primary) Cut(AMBER) else Cut(INK2, CYAN and 0x66FFFFFF)
        stateListAnimator = null; isAllCaps = true
        setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14))
        setOnClickListener { onClick() }
    }

    fun input(c: Context, hint: String) = EditText(c).apply {
        this.hint = hint; setTextColor(PAPER); setHintTextColor(MUTED); textSize = 15f
        background = Cut(INK3, LINE, 18f); setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        isSingleLine = true
    }

    /** Dark panel with a faint cyan edge, holding a header row and content. */
    fun card(c: Context, heading: String, right: String = "", headingColor: Int = CYAN) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = Cut(INK2, LINE, 36f)
        setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16))
        addView(LinearLayout(c).apply {
            addView(label(c, heading, headingColor), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label(c, right, MUTED))
            setPadding(0, 0, 0, dp(c, 12))
        })
    }

    fun gap(c: Context, h: Int = 16) = View(c).apply { layoutParams = LinearLayout.LayoutParams(1, dp(c, h)) }

    /** A tickable row: square box (cyan when done) + title + optional muted subtitle. */
    fun checkRow(c: Context, title: String, sub: String?, done: Boolean, onToggle: () -> Unit, onLong: (() -> Unit)? = null) =
        LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(c, 10), 0, dp(c, 10))
            val box = TextView(c).apply {
                text = if (done) "✓" else ""; gravity = Gravity.CENTER; setTextColor(INK); textSize = 16f
                background = if (done) Cut(CYAN, 0, 10f) else Cut(INK3, CYAN and 0x88FFFFFF.toInt(), 10f)
            }
            addView(box, LinearLayout.LayoutParams(dp(c, 28), dp(c, 28)).apply { marginEnd = dp(c, 14) })
            addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                addView(body(c, title, if (done) MUTED else PAPER).apply {
                    if (done) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                })
                sub?.let { addView(label(c, it, MUTED).apply { textSize = 11f }) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            isClickable = true
            contentDescription = (if (done) "Done: " else "Not done: ") + title
            setOnClickListener { onToggle() }
            onLong?.let { f -> setOnLongClickListener { f(); true } }
        }

    /** Second tick on an app row: amber with the daily limit when set, an empty outline when not. */
    fun timerTick(c: Context, title: String, minutes: Int?, onClick: () -> Unit) = label(c, minutes?.let { "✓ ${duration(it)}" } ?: "+ Timer", if (minutes != null) INK else MUTED).apply {
        textSize = 11f; letterSpacing = 0.05f; gravity = Gravity.CENTER
        background = if (minutes != null) Cut(AMBER, 0, 10f) else Cut(INK3, AMBER and 0x66FFFFFF, 10f)
        minWidth = dp(c, 84); minHeight = dp(c, 48)
        contentDescription = if (minutes != null) "$title limit: ${duration(minutes)} a day" else "Set a daily limit for $title"
        setOnClickListener { onClick() }
    }

    /** 95 -> "1h 35m". */
    fun duration(minutes: Int) = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }

    /** Dark status bar and padding for the bars (Android 15 draws apps edge to edge). */
    fun edgeToEdge(a: Activity, root: View) {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 35) { a.window.statusBarColor = INK; a.window.navigationBarColor = INK }
        if (Build.VERSION.SDK_INT >= 30) root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
