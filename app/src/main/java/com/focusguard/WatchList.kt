package com.focusguard

import android.content.Context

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

    private const val UNLOCK_KEY = "unlock_until"
    private const val WORDS_KEY = "words"
}
