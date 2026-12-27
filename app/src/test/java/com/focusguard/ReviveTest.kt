package com.focusguard

import android.Manifest
import android.provider.Settings
import android.widget.TextView
import android.view.View
import android.view.ViewGroup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [34])
class ReviveTest {
    private val app = RuntimeEnvironment.getApplication()
    private val other = "com.example.voice/com.example.voice.Service"
    private val mine = "com.focusguard/com.focusguard.GuardService"

    private fun enabled() = Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    private fun enable(value: String) {
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value)
    }
    private fun grant() = shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

    @After fun reset() { GuardService.running = false }

    @Test fun deadServiceIsSwitchedBackOnAndOthersAreKept() {
        grant(); enable("$other:$mine")
        assertTrue(Revive.restartIfDead(app))
        assertEquals("$other:$mine", enabled())
    }

    // Turned off by the user (through the pause screen): leave it off.
    @Test fun serviceTheUserTurnedOffStaysOff() {
        grant(); enable(other)
        assertFalse(Revive.restartIfDead(app))
        assertEquals(other, enabled())
    }

    @Test fun runningServiceIsNotTouched() {
        grant(); enable(mine); GuardService.running = true
        assertFalse(Revive.restartIfDead(app))
    }

    @Test fun withoutThePermissionNothingHappens() {
        enable(mine)
        assertFalse(Revive.restartIfDead(app))
        assertEquals(mine, enabled())
    }

    // Killed between "off" and "on": the next run must finish the job.
    @Test fun interruptedRestartIsFinished() {
        grant(); enable(other)
        WatchList.prefs(app).edit().putBoolean(Revive.REVIVING, true).commit()
        assertTrue(Revive.restartIfDead(app))
        assertEquals("$other:$mine", enabled())
    }

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun enabledButDeadShowsOffline() {
        enable(mine)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val shown = texts(a.window.decorView)
        assertTrue(shown.contains("■ OFFLINE"))
        assertFalse(shown.contains("■ ONLINE"))
    }
}
