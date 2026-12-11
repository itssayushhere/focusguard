package com.focusguard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class GuardService : AccessibilityService() {
    private var lastBlock = 0L
    private var lastTextScan = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val now = SystemClock.uptimeMillis()
        if (now - lastBlock < COOLDOWN_MS) return

        val reason = when {
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                Detector.isShortVideoFeed(pkg, collect(rootInActiveWindow).first) -> BlockActivity.REASON_SCROLL
            // Text scan walks the whole screen, so throttle it.
            now - lastTextScan > SCAN_INTERVAL_MS -> {
                lastTextScan = now
                if (Detector.isAdult(collect(rootInActiveWindow).second)) BlockActivity.REASON_ADULT else null
            }
            else -> null
        } ?: return

        lastBlock = now
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_REASON, reason)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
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
            n.viewIdResourceName?.let { ids += it }
            n.text?.let { text.append(it).append(' ') }
            n.contentDescription?.let { text.append(it).append(' ') }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return ids to text.toString()
    }

    override fun onInterrupt() {}

    companion object {
        private const val COOLDOWN_MS = 2_000L
        private const val SCAN_INTERVAL_MS = 1_000L
        private const val MAX_NODES = 800
    }
}
