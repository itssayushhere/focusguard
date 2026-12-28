package com.focusguard

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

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

    @Test fun mainScreen() {
        val c = RuntimeEnvironment.getApplication()
        for ((pkg, name) in listOf("com.instagram.android" to "Instagram", "com.example.chess" to "Chess", "com.example.maps" to "Maps")) {
            @Suppress("DEPRECATION")
            shadowOf(c.packageManager).addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                ResolveInfo().apply {
                    nonLocalizedLabel = name
                    activityInfo = ActivityInfo().apply { packageName = pkg; this.name = "Main"; applicationInfo = ApplicationInfo().apply { packageName = pkg } }
                })
        }
        WatchList.setTimer(c, "com.instagram.android", 90)
        WatchList.setTimer(c, "com.example.chess", 20)
        WatchList.addUsage(c, "com.instagram.android", 12 * 60_000)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Thread.sleep(500) // the app list loads on a thread
        shot(a, "main")
        assertTrue(a.window.decorView.isShown)
    }

    @Test fun blockScreens() {
        for (r in listOf(BlockActivity.REASON_SCROLL, BlockActivity.REASON_TIME, BlockActivity.REASON_GUARD)) {
            val i = Intent(RuntimeEnvironment.getApplication(), BlockActivity::class.java).putExtra(BlockActivity.EXTRA_REASON, r)
            shot(Robolectric.buildActivity(BlockActivity::class.java, i).setup().get(), "block-$r")
        }
    }
}
