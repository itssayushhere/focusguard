package com.focusguard

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.NumberPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [34])
class TimerTest {
    private val app = RuntimeEnvironment.getApplication()
    private val insta = "com.instagram.android"

    private fun views(v: View): List<View> =
        listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()

    /** Opens the app list, taps Instagram's timer tick, picks a time and presses a dialog button. */
    private fun edit(hours: Int, minutes: Int, button: Int = AlertDialog.BUTTON_POSITIVE): Intent? {
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            ResolveInfo().apply {
                nonLocalizedLabel = "Instagram"
                activityInfo = ActivityInfo().apply { packageName = insta; name = "Main"; applicationInfo = ApplicationInfo().apply { packageName = insta } }
            })
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        fun tick() = views(a.window.decorView).firstOrNull { it.contentDescription?.contains("limit") == true }
        for (i in 1..100) { ShadowLooper.idleMainLooper(); if (tick() != null) break; Thread.sleep(20) } // apps load on a thread
        tick()!!.performClick()
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        views(dialog.window!!.decorView).filterIsInstance<NumberPicker>().let { (h, m) -> h.value = hours; m.value = minutes }
        dialog.getButton(button).performClick()
        ShadowLooper.idleMainLooper()
        return shadowOf(a).nextStartedActivity
    }

    @Test fun noLimitsByDefault() = assertTrue(WatchList.timers(app).isEmpty())

    @Test fun usageAddsUpAndStartsAgainTheNextDay() {
        WatchList.addUsage(app, insta, 60_000, "2026-01-01")
        WatchList.addUsage(app, insta, 5_000, "2026-01-01")
        assertEquals(65_000, WatchList.usedMs(app, insta, "2026-01-01"))
        assertEquals(0, WatchList.usedMs(app, insta, "2026-01-02"))
        WatchList.addUsage(app, insta, 5_000, "2026-01-02")
        assertEquals(5_000, WatchList.usedMs(app, insta, "2026-01-02"))
    }

    @Test fun settingAndLoweringAreInstantAndLeaveTheWatchTickAlone() {
        val watched = WatchList.get(app)
        assertNull(edit(1, 30))
        assertEquals(mapOf(insta to 90), WatchList.timers(app))
        assertNull(edit(0, 0))
        assertEquals(mapOf(insta to 0), WatchList.timers(app))
        assertEquals(watched, WatchList.get(app))
    }

    /** Runs the pause screen to the end: nothing changes until the wait is over and the sentence is typed. */
    private fun sitThroughPause(pause: Intent, before: Int) {
        val a = Robolectric.buildActivity(BlockActivity::class.java, pause).setup().get()
        val give = views(a.window.decorView).filterIsInstance<Button>().first { it.text.startsWith("Think") }
        views(a.window.decorView).filterIsInstance<EditText>().single().setText(BlockActivity.PHRASE)
        assertFalse(give.isEnabled)
        assertEquals(before, WatchList.timers(app)[insta])
        ShadowLooper.idleMainLooper(5 * 60 + 1, TimeUnit.SECONDS)
        assertTrue(give.isEnabled)
        give.performClick()
    }

    @Test fun raisingNeedsThePause() {
        WatchList.setTimer(app, insta, 30)
        sitThroughPause(edit(0, 45)!!, before = 30)
        assertEquals(45, WatchList.timers(app)[insta])
    }

    @Test fun removingNeedsThePause() {
        WatchList.setTimer(app, insta, 30)
        sitThroughPause(edit(0, 0, AlertDialog.BUTTON_NEUTRAL)!!, before = 30)
        assertTrue(WatchList.timers(app).isEmpty())
    }
}
