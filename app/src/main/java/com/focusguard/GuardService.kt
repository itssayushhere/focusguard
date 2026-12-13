package com.focusguard

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class GuardService : AccessibilityService() {
    private var lastBlock = 0L
    private var lastTextScan = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor() // in order: last change wins
    @Volatile private var words: Set<String> = Detector.DEFAULT_WORDS
    @Volatile private var blockedApps: Set<String> = emptySet() // installed apps named after a blocked word

    // Held in a field: SharedPreferences keeps listeners weakly.
    private val watchListListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyWatchList() }

    // A newly installed app may be named after a blocked word (e.g. Tango).
    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = applyWatchList()
    }

    override fun onServiceConnected() {
        WatchList.prefs(this).registerOnSharedPreferenceChangeListener(watchListListener)
        registerReceiver(installReceiver, IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") })
        AdminReceiver.lockDown(this)
        applyWatchList()
    }

    override fun onDestroy() {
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
        serviceInfo = serviceInfo.apply { packageNames = (WatchList.get(this@GuardService) + Detector.GUARD_PKGS + named).toTypedArray() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val now = SystemClock.uptimeMillis()
        if (now - lastBlock < COOLDOWN_MS) return

        val reason = when {
            pkg in blockedApps -> BlockActivity.REASON_ADULT
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                Detector.isShortVideoFeed(pkg) { feedIds(event.source) } -> BlockActivity.REASON_SCROLL
            // Text scan walks the whole screen, so throttle it.
            now - lastTextScan > SCAN_INTERVAL_MS -> {
                lastTextScan = now
                val text = collect(rootInActiveWindow).second
                when {
                    pkg in Detector.GUARD_PKGS ->
                        if (Detector.isTamper(text) && !WatchList.isUnlocked(this)) BlockActivity.REASON_GUARD else null
                    Detector.isAdult(text, words) -> BlockActivity.REASON_ADULT
                    else -> null
                }
            }
            else -> null
        } ?: return

        lastBlock = now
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
        private const val COOLDOWN_MS = 2_000L
        private const val BACK_DELAY_MS = 300L
        private const val SCAN_INTERVAL_MS = 1_000L
        private const val MAX_NODES = 800
    }
}
