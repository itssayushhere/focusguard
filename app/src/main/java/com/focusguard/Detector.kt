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

    /** Built-in blocked words; the user adds their own on top (WatchList.words) but can't remove these. */
    // shortcut: keyword/domain matching only (no image recognition); add words here as needed.
    val DEFAULT_WORDS = setOf(
        "porn", "xxx", "xvideos", "xnxx", "xhamster", "redtube", "youporn", "brazzers",
        "onlyfans", "chaturbate", "stripchat", "spankbang", "hentai", "rule34", "nsfw",
        "sex video", "nude video", "nudes", "hot pics", "hot photos", "sexy pics",
        // Live-stream "video chat" apps and sites; also blocks any installed app with these in its name.
        "tango", "elive", "bigo live", "chamet", "livu", "azar", "hot live", "uplive", "mico live",
    )

    /** System screens where FocusGuard can be turned off or uninstalled; always watched, whatever the user ticks. */
    // shortcut: AOSP/Google/Samsung/Xiaomi packages and English labels only; add your phone's settings package or translated labels if the guard misses.
    val GUARD_PKGS = setOf(
        "com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller",
        "com.miui.securitycenter",
        "com.android.vending", // Play Store's Uninstall button
        "com.google.android.apps.nbu.files", // Files by Google "unused apps" cleaner
        // Battery apps where super/maximum power saving is switched on (it stops the blocker).
        "com.samsung.android.lool", "com.miui.powerkeeper", "com.oplus.battery", "com.coloros.oppoguardelf",
        "com.google.android.flipendo", "com.huawei.systemmanager",
    )

    // Modes that freeze every app but a few, FocusGuard included; turning one on needs the same pause as uninstalling.
    private val SUPER_SAVER_TERMS = listOf(
        "maximum power saving", "ultra power saving", "super power saving", "extreme battery saver",
        "ultra battery saver", "ultra saver", "limit apps and home screen", "extreme power saving",
    )

    private val TAMPER_TERMS = listOf(
        "uninstall", "force stop", "use focusguard", "stop focusguard", "clear storage", "clear data",
        "deactivate", // device admin page, which must be turned off before uninstalling
        "watches for endless short-video", // our accessibility description, shown on its on/off page
    )

    /** True on FocusGuard's own App info, Accessibility on/off page, uninstall dialog, or a super power saving switch. */
    fun isTamper(text: String): Boolean {
        val t = text.lowercase()
        return ("focusguard" in t && TAMPER_TERMS.any { it in t }) || SUPER_SAVER_TERMS.any { it in t }
    }

    const val SYSTEM_UI = "com.android.systemui"

    /**
     * The quick settings tile itself, which switches the mode on in one tap. The whole label must be the mode's name,
     * so a notification or message that only mentions it is left alone.
     */
    fun isSuperSaverTile(label: String): Boolean =
        label.lowercase().substringBefore(',').trim().removeSuffix(" mode") in SUPER_SAVER_TERMS

    /** A new screen is always read; the constant stream of content changes at most once a second. */
    fun shouldScan(newScreen: Boolean, now: Long, lastScan: Long): Boolean = newScreen || now - lastScan > SCAN_INTERVAL_MS

    const val SCAN_INTERVAL_MS = 1_000L

    /** viewIds is a lambda so the screen is only walked when the package alone doesn't decide. */
    fun isShortVideoFeed(pkg: String, viewIds: () -> Collection<String>): Boolean =
        pkg in SHORTS_APPS || viewIds().any { id -> SHORTS_VIEW_IDS.any { id.contains(it, ignoreCase = true) } }

    /** A word counts only at the start of a word: "elive" blocks "eLive" but not "delivery"; "porn" still hits "pornhub". */
    fun isAdult(text: String, words: Collection<String> = DEFAULT_WORDS): Boolean {
        val t = text.lowercase()
        return words.any { w -> Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w.lowercase())).containsMatchIn(t) }
    }
}
