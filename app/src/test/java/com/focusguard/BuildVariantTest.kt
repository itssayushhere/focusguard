package com.focusguard

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The full build guards its own off switch; the Play build must never touch it (Google Play policy). */
@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ScreenShadow::class])
class BuildVariantTest {
    private val app = RuntimeEnvironment.getApplication()
    private val settings = "com.android.settings"

    @Test fun onlyTheFullBuildGuardsSettings() {
        // Even a used-up limit on Settings must not close it in the Play build.
        if (!BuildConfig.GUARDED) WatchList.setTimer(app, settings, 0)
        ScreenShadow.onScreen = settings
        ScreenShadow.screenText = "App info FocusGuard Uninstall Force stop"
        ScreenShadow.info = AccessibilityServiceInfo()
        val service = Robolectric.buildService(GuardService::class.java).create().get()
        GuardService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        for (i in 1..200) { if (ScreenShadow.info.packageNames != null) break; Thread.sleep(10) }
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS)
        service.onAccessibilityEvent(
            AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = settings })
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        val reason = shadowOf(app).nextStartedActivity?.getStringExtra(BlockActivity.EXTRA_REASON)
        if (BuildConfig.GUARDED) assertEquals(BlockActivity.REASON_GUARD, reason) else assertNull(reason)
        assertEquals(BuildConfig.GUARDED, settings in ScreenShadow.info.packageNames)
        assertEquals(BuildConfig.GUARDED, Detector.SYSTEM_UI in ScreenShadow.info.packageNames)
    }

    @Test fun playBuildAsksForNoPermissionsAndHasNoDeviceAdmin() {
        if (BuildConfig.GUARDED) return
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_RECEIVERS)
        assertEquals(emptyList<String>(), info.requestedPermissions.orEmpty().toList())
        assertEquals(emptyList<String>(), info.receivers.orEmpty().map { it.name })
    }
}
