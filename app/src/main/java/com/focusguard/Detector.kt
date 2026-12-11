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

    /** viewIds is a lambda so the screen is only walked when the package alone doesn't decide. */
    fun isShortVideoFeed(pkg: String, viewIds: () -> Collection<String>): Boolean =
        pkg in SHORTS_APPS || viewIds().any { id -> SHORTS_VIEW_IDS.any { id.contains(it, ignoreCase = true) } }

    fun isAdult(text: String): Boolean {
        val t = text.lowercase()
        return ADULT_TERMS.any { t.contains(it) }
    }
}
