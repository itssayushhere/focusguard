package com.focusguard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorTest {
    @Test fun tiktokIsAlwaysShortVideo() =
        assertTrue(Detector.isShortVideoFeed("com.zhiliaoapp.musically") { error("screen should not be walked for TikTok") })

    @Test fun instagramReelsDetectedByViewId() =
        assertTrue(Detector.isShortVideoFeed("com.instagram.android") { listOf("com.instagram.android:id/clips_viewer_view_pager") })

    @Test fun youtubeShortsDetectedByViewId() =
        assertTrue(Detector.isShortVideoFeed("com.google.android.youtube") { listOf("com.google.android.youtube:id/reel_recycler") })

    @Test fun normalInstagramFeedAllowed() =
        assertFalse(Detector.isShortVideoFeed("com.instagram.android") { listOf("com.instagram.android:id/row_feed_photo") })

    @Test fun adultUrlDetected() = assertTrue(Detector.isAdult("https://www.PornHub.com/view"))

    @Test fun normalTextAllowed() = assertFalse(Detector.isAdult("Kotlin coroutines tutorial — Android Developers"))

    @Test fun appInfoUninstallIsTamper() = assertTrue(Detector.isTamper("App info FocusGuard Open Uninstall Force stop"))

    @Test fun accessibilityTogglePageIsTamper() = assertTrue(Detector.isTamper("FocusGuard Use FocusGuard FocusGuard shortcut"))

    @Test fun otherAppInfoIsNotTamper() = assertFalse(Detector.isTamper("App info Chrome Open Uninstall Force stop"))

    @Test fun appsListIsNotTamper() = assertFalse(Detector.isTamper("All apps Chrome FocusGuard Gmail"))

    @Test fun deviceAdminPageIsTamper() = assertTrue(Detector.isTamper("Device admin app FocusGuard Deactivate this device admin app"))

    @Test fun builtInLiveAppNameBlocked() = assertTrue(Detector.isAdult("Tango- Live Stream & Video Chat"))

    @Test fun wordOnlyMatchesAtWordStart() = assertFalse(Detector.isAdult("Track your delivery"))

    @Test fun userWordBlocked() = assertTrue(Detector.isAdult("Some HOT PICS here", setOf("hot pics")))

    @Test fun superPowerSavingSwitchIsTamper() = assertTrue(Detector.isTamper("Power saving Limit apps and Home screen"))

    @Test fun normalBatteryPageIsNotTamper() = assertFalse(Detector.isTamper("Battery Power saving Background usage limits"))

    @Test fun superSaverTileIsRecognised() {
        assertTrue(Detector.isSuperSaverTile("Super power saving mode"))
        assertTrue(Detector.isSuperSaverTile("Super power saving mode, Off"))
    }

    // A notification or message that only mentions the mode must not close the shade.
    @Test fun textMentioningSuperSaverIsNotTheTile() {
        assertFalse(Detector.isSuperSaverTile("Super power saving mode is on"))
        assertFalse(Detector.isSuperSaverTile("Power saving mode"))
        assertFalse(Detector.isSuperSaverTile("try super power saving tonight"))
    }

    // A page that finishes loading within a second of the last scan must still be read.
    @Test fun newScreenIsAlwaysScanned() = assertTrue(Detector.shouldScan(newScreen = true, now = 1_100, lastScan = 1_000))

    @Test fun contentChangesAreThrottled() {
        assertFalse(Detector.shouldScan(newScreen = false, now = 1_100, lastScan = 1_000))
        assertTrue(Detector.shouldScan(newScreen = false, now = 2_100, lastScan = 1_000))
    }
}
