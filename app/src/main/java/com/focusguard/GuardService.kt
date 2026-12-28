package com.focusguard

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class GuardService : AccessibilityService() {
    private var lastBlock = 0L
    private var lastTextScan = 0L
    private var skippedPkg: String? = null
    // Reads the screen once more after a skipped change, which may have been the last one.
    private val rescan = Runnable {
        val root = rootInActiveWindow ?: return@Runnable
        val pkg = root.packageName?.toString() ?: return@Runnable
        // Only the app whose change was skipped: switching away must not get an unticked app read.
        if (pkg == skippedPkg) scanText(pkg)?.let { block(it) }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor() // in order: last change wins
    @Volatile private var words: Set<String> = Detector.DEFAULT_WORDS
    @Volatile private var blockedApps: Set<String> = emptySet() // installed apps named after a blocked word

    @Volatile private var timers: Map<String, Int> = emptyMap() // package -> minutes a day
    @Volatile private var timedOnly: Set<String> = emptySet() // has a limit but isn't watched: its screen is never read
    private var timing: String? = null // the app on screen whose time is being counted
    private var lastTick = 0L
    private val tick = Runnable { countTime() }

    // Held in a field: SharedPreferences keeps listeners weakly.
    private val watchListListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyWatchList() }

    // A newly installed app may be named after a blocked word (e.g. Tango).
    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = applyWatchList()
    }

    override fun onServiceConnected() {
        running = true
        WatchList.prefs(this).edit().remove(Revive.REVIVING).apply()
        ReviveJob.schedule(this)
        WatchList.prefs(this).registerOnSharedPreferenceChangeListener(watchListListener)
        registerReceiver(installReceiver, IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") })
        applyWatchList()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        WatchList.prefs(this).unregisterOnSharedPreferenceChangeListener(watchListListener)
        runCatching { unregisterReceiver(installReceiver) }
        worker.shutdownNow()
        super.onDestroy()
    }

    /** The system then only wakes this service for the chosen apps; every other app costs nothing. */
    private fun applyWatchList() = worker.execute {
        val w = WatchList.words(this)
        // Labels load slowly, hence the worker thread.
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val named = packageManager.queryIntentActivities(launcher, 0)
            .filter { it.activityInfo.packageName != packageName && Detector.isAdult(it.activityInfo.packageName + " " + it.loadLabel(packageManager), w) }
            .map { it.activityInfo.packageName }.toSet()
        words = w
        blockedApps = named
        // Settings and the uninstaller are always watched, so turning us off or uninstalling hits the pause screen.
        // System UI is watched only for the super power saving tile.
        val system = Detector.GUARD_PKGS + Detector.SYSTEM_UI
        fun allowed(pkgs: Set<String>) = if (BuildConfig.GUARDED) pkgs + system else pkgs - system
        val watched = allowed(WatchList.get(this@GuardService) + named)
        val limits = WatchList.timers(this)
        timedOnly = limits.keys - watched
        timers = limits
        serviceInfo = serviceInfo.apply { packageNames = allowed(watched + limits.keys).toTypedArray() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        // The Play build must never get in the way of turning it off or uninstalling it, not even through a limit or word.
        if (!BuildConfig.GUARDED && (pkg in Detector.GUARD_PKGS || pkg == Detector.SYSTEM_UI)) return
        if (pkg == Detector.SYSTEM_UI) return closeSuperSaverTile()
        val now = SystemClock.uptimeMillis()
        if (now - lastBlock < COOLDOWN_MS) return
        // Only the app on screen: one in the background or in a small window sends events too.
        if (pkg in timers && pkg != timing && rootInActiveWindow?.packageName?.toString() == pkg) {
            if (isTimeUp(pkg)) return block(BlockActivity.REASON_TIME)
            timing = pkg
            lastTick = now
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, TICK_MS)
        }
        if (pkg in timedOnly) return

        val reason = when {
            pkg in blockedApps -> BlockActivity.REASON_ADULT
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                Detector.isShortVideoFeed(pkg) { feedIds(event.source) } -> BlockActivity.REASON_SCROLL
            // Text scan walks the whole screen, so throttle it.
            Detector.shouldScan(event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, now, lastTextScan) ->
                scanText(pkg)
            else -> {
                skippedPkg = pkg
                handler.removeCallbacks(rescan)
                handler.postDelayed(rescan, Detector.SCAN_INTERVAL_MS)
                null
            }
        } ?: return

        block(reason)
    }

    private fun isTimeUp(pkg: String): Boolean {
        val minutes = timers[pkg] ?: return false
        return WatchList.usedMs(this, pkg) >= minutes * 60_000L
    }

    /** Runs only while an app with a limit is on screen; the app's next event starts it again. */
    private fun countTime() {
        val pkg = timing ?: return
        val shown = rootInActiveWindow?.packageName?.toString() // null for a moment while a screen loads
        if (pkg !in timers || (shown != null && shown != pkg) || !getSystemService(PowerManager::class.java).isInteractive) {
            timing = null
            return
        }
        val now = SystemClock.uptimeMillis()
        if (shown != null) WatchList.addUsage(this, pkg, now - lastTick)
        lastTick = now
        if (shown != null && isTimeUp(pkg)) block(BlockActivity.REASON_TIME) else handler.postDelayed(tick, TICK_MS)
    }

    private fun scanText(pkg: String): String? {
        lastTextScan = SystemClock.uptimeMillis()
        val text = collect(rootInActiveWindow).second
        return when {
            pkg in Detector.GUARD_PKGS ->
                if (Detector.isTamper(text) && !WatchList.isUnlocked(this)) BlockActivity.REASON_GUARD else null
            Detector.isAdult(text, words) -> BlockActivity.REASON_ADULT
            else -> null
        }
    }

    /** Closes quick settings when the super power saving tile is on screen. */
    // shortcut: a tap faster than the event (up to 500 ms) still gets through, and the tile's page is closed with it.
    private fun closeSuperSaverTile() {
        if (WatchList.isUnlocked(this)) return
        val root = rootInActiveWindow ?: return
        // The status bar sends events all the time; only the open shade is the active window.
        if (root.packageName?.toString() != Detector.SYSTEM_UI) return
        val stack = ArrayDeque(listOf(root))
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val n = stack.removeLast()
            val tile = n.isVisibleToUser && listOfNotNull(n.text, n.contentDescription)
                .any { Detector.isSuperSaverTile(it.toString()) }
            if (tile) {
                performGlobalAction(
                    if (Build.VERSION.SDK_INT >= 31) GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE else GLOBAL_ACTION_BACK)
                return
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
    }

    private fun block(reason: String) {
        lastBlock = SystemClock.uptimeMillis()
        handler.removeCallbacks(rescan)
        handler.removeCallbacks(tick)
        timing = null
        // Back closes the video player (Home from a playing video makes it picture-in-picture).
        // No Home here: Android blocks starting activities for ~5 s after Home, so the quote screen
        // covers the app instead and sends you home itself.
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({
            startActivity(
                Intent(this, BlockActivity::class.java)
                    .putExtra(BlockActivity.EXTRA_REASON, reason)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }, BACK_DELAY_MS)
    }

    /**
     * Ids of the scrolled view, what is inside it, and what it sits inside (Reels' "clips_viewer" wraps the pager).
     * Not its siblings: Snapchat's nav bar has a "spotlight" tab on every screen.
     */
    private fun feedIds(source: AccessibilityNodeInfo?): List<String> {
        source ?: return collect(rootInActiveWindow).first
        val ids = collect(source).first.toMutableList()
        var p = source.parent
        while (p != null) { p.viewIdResourceName?.let { ids += it }; p = p.parent }
        return ids
    }

    /** Walks the window tree (bounded) and returns (view ids, visible text). */
    private fun collect(root: AccessibilityNodeInfo?): Pair<List<String>, String> {
        val ids = mutableListOf<String>()
        val text = StringBuilder()
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        root?.let { stack.add(it) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val n = stack.removeLast()
            n.viewIdResourceName?.let { if (n.isVisibleToUser) ids += it } // Snapchat preloads Spotlight off screen
            n.text?.let { text.append(it).append(' ') }
            n.contentDescription?.let { text.append(it).append(' ') }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return ids to text.toString()
    }

    override fun onInterrupt() {}

    companion object {
        /** True while Android has the service connected; a killed process starts again as false. */
        @Volatile var running = false

        private const val COOLDOWN_MS = 2_000L
        private const val TICK_MS = 5_000L
        private const val BACK_DELAY_MS = 300L
        private const val MAX_NODES = 800
    }
}
