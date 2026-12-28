package com.focusguard

import android.content.Context
import java.time.LocalDate

/** The apps the user picked to watch, stored in SharedPreferences. */
object WatchList {
    private const val KEY = "watched"

    fun prefs(c: Context) = c.getSharedPreferences("focusguard", Context.MODE_PRIVATE)

    fun get(c: Context): Set<String> = prefs(c).getStringSet(KEY, null) ?: Detector.DEFAULT_WATCHED

    // Copy: SharedPreferences must not hold on to a set we keep changing.
    fun set(c: Context, pkgs: Set<String>) = prefs(c).edit().putStringSet(KEY, pkgs.toSet()).apply()

    // Wall clock: survives a reboot. Changing the phone's clock can cut it short, which only adds friction.
    fun isUnlocked(c: Context) = prefs(c).getLong(UNLOCK_KEY, 0) > System.currentTimeMillis()

    fun unlock(c: Context, ms: Long) = prefs(c).edit().putLong(UNLOCK_KEY, System.currentTimeMillis() + ms).apply()

    /** Words the user added; the built-in ones always apply on top. */
    fun userWords(c: Context): Set<String> = prefs(c).getStringSet(WORDS_KEY, null) ?: emptySet()

    fun words(c: Context): Set<String> = Detector.DEFAULT_WORDS + userWords(c)

    fun setUserWords(c: Context, words: Set<String>) = prefs(c).edit().putStringSet(WORDS_KEY, words.toSet()).apply()

    /** Daily limits in minutes by package; 0 blocks the app all day. Independent of the watched apps, empty by default. */
    fun timers(c: Context): Map<String, Int> = prefs(c).all
        .filterKeys { it.startsWith(TIMER_PREFIX) }
        .map { (k, v) -> k.removePrefix(TIMER_PREFIX) to v as Int }.toMap()

    /** null removes the limit. */
    fun setTimer(c: Context, pkg: String, minutes: Int?) =
        prefs(c).edit().apply { if (minutes == null) remove(TIMER_PREFIX + pkg) else putInt(TIMER_PREFIX + pkg, minutes) }.apply()

    // Own file: it is written every few seconds, and each write to prefs() makes the service rebuild its app list.
    private fun usage(c: Context) = c.getSharedPreferences("usage", Context.MODE_PRIVATE)

    // shortcut: the day comes from the phone's clock, so changing the date resets the count; needs a trusted time source to fix.
    private fun today() = LocalDate.now().toString()

    fun usedMs(c: Context, pkg: String, day: String = today()): Long =
        usage(c).run { if (getString(DAY_KEY, null) == day) getLong(pkg, 0) else 0 }

    fun addUsage(c: Context, pkg: String, ms: Long, day: String = today()) {
        val total = usedMs(c, pkg, day) + ms
        usage(c).edit().apply { if (usage(c).getString(DAY_KEY, null) != day) clear() }
            .putString(DAY_KEY, day).putLong(pkg, total).apply()
    }

    private const val TIMER_PREFIX = "timer:"
    private const val DAY_KEY = "day"
    private const val UNLOCK_KEY = "unlock_until"
    private const val WORDS_KEY = "words"
}
