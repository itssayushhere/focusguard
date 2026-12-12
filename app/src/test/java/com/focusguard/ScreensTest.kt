package com.focusguard

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.Button
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate

/** Opens each screen (catches crashes) and, with -Dscreens.dir=..., saves a PNG of it to look at. */
@RunWith(org.robolectric.RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensTest {
    private fun shot(a: Activity, name: String) {
        ShadowLooper.idleMainLooper()
        val root = a.window.decorView
        val w = root.width.takeIf { it > 0 } ?: 1233
        // Measure the scroll content's full height so the whole page is in the picture.
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = maxOf(root.measuredHeight, 2673)
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val dir = System.getProperty("screens.dir") ?: return
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tab(a: Activity, label: String) {
        fun find(v: View): Button? = when {
            v is Button && v.text.toString() == label -> v
            v is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
        find(a.window.decorView)!!.performClick()
    }

    @Test fun mainTabs() {
        val c = RuntimeEnvironment.getApplication()
        val d = LocalDate.now()
        Planner(
            mutableListOf(Item(1, "Ship the portfolio contact form", d.toString(), done = true), Item(2, "Read 20 pages", d.toString()),
                Item(3, "Call the bank", d.minusDays(1).toString())),
            mutableListOf(Item(4, "Run 50 km this month", java.time.YearMonth.now().toString()), Item(5, "Finish the FocusGuard app", java.time.YearMonth.now().toString(), true)),
            mutableListOf(Habit(6, "Gym", d.minusDays(6), d.plusDays(20), (1L..5L).map { d.minusDays(it) }.toMutableSet()),
                Habit(7, "No porn", d.minusDays(3), d.plusDays(26), (0L..3L).map { d.minusDays(it) }.toMutableSet())),
        ).save(c)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        tab(a, "TODAY"); shot(a, "1-today")
        tab(a, "MONTH"); shot(a, "2-month")
        tab(a, "FOCUS"); shot(a, "3-guard")
        assertTrue(a.window.decorView.isShown)
    }

    @Test fun blockScreens() {
        for (r in listOf(BlockActivity.REASON_SCROLL, BlockActivity.REASON_GUARD)) {
            val i = Intent(RuntimeEnvironment.getApplication(), BlockActivity::class.java).putExtra(BlockActivity.EXTRA_REASON, r)
            shot(Robolectric.buildActivity(BlockActivity::class.java, i).setup().get(), "block-$r")
        }
    }
}
