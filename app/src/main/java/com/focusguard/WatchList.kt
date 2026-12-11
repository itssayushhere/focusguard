package com.focusguard

import android.content.Context

/** The apps the user picked to watch, stored in SharedPreferences. */
object WatchList {
    private const val KEY = "watched"

    fun prefs(c: Context) = c.getSharedPreferences("focusguard", Context.MODE_PRIVATE)

    fun get(c: Context): Set<String> = prefs(c).getStringSet(KEY, null) ?: Detector.DEFAULT_WATCHED

    // Copy: SharedPreferences must not hold on to a set we keep changing.
    fun set(c: Context, pkgs: Set<String>) = prefs(c).edit().putStringSet(KEY, pkgs.toSet()).apply()
}
