package com.focusguard

/** Pure rules, no Android types, so they're unit-testable on the JVM. */
object Detector {
    /** Apps where the whole app is an endless short-video feed. */
    private val SHORTS_APPS = setOf(
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill", // TikTok (some regions)
    )

    /** Pre-selected in the app picker until the user changes it. */
    val DEFAULT_WATCHED = SHORTS_APPS + setOf(
        "com.instagram.android", "com.google.android.youtube", "com.snapchat.android",
        "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser",
        "com.opera.browser", "com.brave.browser", "com.microsoft.emmx",
        "com.duckduckgo.mobile.android", "com.kiwibrowser.browser", "com.vivaldi.browser",
        "com.UCMobile.intl", "com.mi.globalbrowser", "com.opera.mini.native",
    )

    // shortcut: matched against view resource ids, which apps rename on updates; refresh this list when detection stops working.
    private val SHORTS_VIEW_IDS = listOf(
        "clips_viewer",       // Instagram Reels
        "reel_recycler",      // YouTube Shorts
        "reel_player",        // YouTube Shorts
        "spotlight",          // Snapchat Spotlight
    )

    // shortcut: keyword/domain matching only (no image recognition); add words here as needed.
    private val ADULT_TERMS = listOf(
        "porn", "xxx", "xvideos", "xnxx", "xhamster", "redtube", "youporn", "brazzers",
        "onlyfans", "chaturbate", "stripchat", "spankbang", "hentai", "rule34", "nsfw",
        "sex video", "nude video", "nudes",
    )

    /** System screens where FocusGuard can be turned off or uninstalled; always watched, whatever the user ticks. */
    // shortcut: AOSP/Google/Samsung/Xiaomi packages and English labels only; add your phone's settings package or translated labels if the guard misses.
    val GUARD_PKGS = setOf(
        "com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller",
        "com.miui.securitycenter",
    )

    private val TAMPER_TERMS = listOf(
        "uninstall", "force stop", "use focusguard", "stop focusguard", "clear storage", "clear data",
        "deactivate", // device admin page, which must be turned off before uninstalling
        "watches for endless short-video", // our accessibility description, shown on its on/off page
    )

    /** True on FocusGuard's own App info, Accessibility on/off page, or uninstall dialog. */
    fun isTamper(text: String): Boolean {
        val t = text.lowercase()
        return "focusguard" in t && TAMPER_TERMS.any { it in t }
    }

    /** viewIds is a lambda so the screen is only walked when the package alone doesn't decide. */
    fun isShortVideoFeed(pkg: String, viewIds: () -> Collection<String>): Boolean =
        pkg in SHORTS_APPS || viewIds().any { id -> SHORTS_VIEW_IDS.any { id.contains(it, ignoreCase = true) } }

    fun isAdult(text: String): Boolean {
        val t = text.lowercase()
        return ADULT_TERMS.any { t.contains(it) }
    }
}
