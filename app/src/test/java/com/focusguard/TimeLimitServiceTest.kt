package com.focusguard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAccessibilityService
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Lets a test choose which app is on screen. */
@Implements(AccessibilityService::class)
class ScreenShadow : ShadowAccessibilityService() {
    @Implementation fun getRootInActiveWindow(): AccessibilityNodeInfo? =
        onScreen?.let { AccessibilityNodeInfo.obtain().apply { packageName = it; text = screenText } }
    @Implementation fun getServiceInfo() = info
    @Implementation fun setServiceInfo(i: AccessibilityServiceInfo) { info = i }

    companion object {
        var onScreen: String? = null
        var screenText = ""
        var info = AccessibilityServiceInfo()
    }
}

/** The service counts time only for the app on screen, and closes it when the limit is used up. */
@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ScreenShadow::class])
class TimeLimitServiceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val game = "com.example.game" // not in the watched apps
    private lateinit var service: GuardService

    @Before fun start() {
        ScreenShadow.onScreen = game
        ScreenShadow.screenText = ""
        ScreenShadow.info = AccessibilityServiceInfo()
        WatchList.setTimer(app, game, 1)
        service = Robolectric.buildService(GuardService::class.java).create().get()
        GuardService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        for (i in 1..200) { if (ScreenShadow.info.packageNames != null) break; Thread.sleep(10) } // set on a worker thread
        assertTrue(game in ScreenShadow.info.packageNames)
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS) // past the pause after a block
    }

    private fun event(pkg: String) = service.onAccessibilityEvent(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = pkg })

    private fun pass(seconds: Long) = ShadowLooper.idleMainLooper(seconds, TimeUnit.SECONDS)
    private fun blockReason() = shadowOf(app).nextStartedActivity?.let {
        assertEquals(ComponentName(app, BlockActivity::class.java), it.component)
        it.getStringExtra(BlockActivity.EXTRA_REASON)
    }

    @Test fun closesTheAppWhenTimeIsUpAndAgainOnReopening() {
        event(game)
        pass(50)
        assertNull(blockReason())
        pass(15)
        assertEquals(BlockActivity.REASON_TIME, blockReason())
        event(game)
        pass(1)
        assertEquals(BlockActivity.REASON_TIME, blockReason())
    }

    @Test fun stopsCountingWhenYouLeave() {
        event(game)
        pass(20)
        ScreenShadow.onScreen = "com.example.home"
        pass(300)
        assertEquals(20_000, WatchList.usedMs(app, game))
        // An event from the background must not start it again.
        event(game)
        pass(300)
        assertEquals(20_000, WatchList.usedMs(app, game))
    }

    @Test fun limitAloneDoesNotReadTheScreen() {
        ScreenShadow.screenText = "xvideos"
        event(game)
        pass(2)
        assertNull(blockReason())
    }

    @Test fun zeroClosesTheAppAtOnce() {
        WatchList.setTimer(app, "com.instagram.android", 0)
        ShadowLooper.idleMainLooper()
        for (i in 1..200) { if (WatchList.timers(app).size == 2) break; Thread.sleep(10) }
        Thread.sleep(200)
        ScreenShadow.onScreen = "com.instagram.android"
        event("com.instagram.android")
        pass(1)
        assertEquals(BlockActivity.REASON_TIME, blockReason())
    }
}
