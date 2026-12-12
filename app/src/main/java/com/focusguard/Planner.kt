package com.focusguard

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A to-do for one day (day = yyyy-MM-dd) or a goal for one month (day = yyyy-MM). */
data class Item(val id: Long, val title: String, val day: String, var done: Boolean = false)

/** Something to tick every day from start to end (inclusive). */
data class Habit(
    val id: Long, val title: String, val start: LocalDate, val end: LocalDate,
    val doneDays: MutableSet<LocalDate> = mutableSetOf(),
) {
    fun activeOn(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
    val totalDays get() = ChronoUnit.DAYS.between(start, end).toInt() + 1

    /** Days in a row ticked, ending today (or yesterday, so an unticked today doesn't break it yet). */
    fun streak(today: LocalDate): Int {
        var d = if (today in doneDays) today else today.minusDays(1)
        var n = 0
        while (d in doneDays && !d.isBefore(start)) { n++; d = d.minusDays(1) }
        return n
    }
}

/** Everything the planner shows, stored as one JSON file in the app's private storage. */
class Planner(
    val tasks: MutableList<Item>, val goals: MutableList<Item>, val habits: MutableList<Habit>,
    var updatedAt: Long = 0, // wall-clock ms of the last change, to pick the newer copy when syncing
) {

    /** Today's tasks plus unfinished ones from earlier days, so nothing silently drops off. */
    fun tasksFor(today: LocalDate) = tasks.filter { it.day == today.toString() || (!it.done && it.day < today.toString()) }

    fun goalsFor(month: YearMonth) = goals.filter { it.day == month.toString() }

    fun habitsOn(d: LocalDate) = habits.filter { it.activeOn(d) }

    fun newId() = System.nanoTime()

    /**
     * Union of both copies by id, for the first sync on a device so neither side's data is lost.
     * On the same id, this copy wins for tasks/goals; habits keep the days ticked on either side.
     */
    fun merge(other: Planner): Planner {
        fun items(a: List<Item>, b: List<Item>) = (a + b.filter { o -> a.none { it.id == o.id } }).toMutableList()
        val habits = habits.map { h -> other.habits.find { it.id == h.id }?.let { h.copy(doneDays = (h.doneDays + it.doneDays).toMutableSet()) } ?: h } +
            other.habits.filter { o -> habits.none { it.id == o.id } }
        return Planner(items(tasks, other.tasks), items(goals, other.goals), habits.toMutableList(), maxOf(updatedAt, other.updatedAt))
    }

    /** Saves to the phone; touch = this is a user change (not a copy pulled from the cloud). */
    fun save(c: Context, touch: Boolean = true) {
        if (touch) updatedAt = System.currentTimeMillis()
        val bytes = toJson().toByteArray()
        // AtomicFile: a crash mid-write keeps the old file instead of a half-written one.
        val f = file(c)
        val out = f.startWrite()
        try { out.write(bytes); f.finishWrite(out) } catch (e: Exception) { f.failWrite(out); throw e }
    }

    fun toJson(): String {
        fun items(l: List<Item>) = JSONArray(l.map { JSONObject().put("id", it.id).put("title", it.title).put("day", it.day).put("done", it.done) })
        val json = JSONObject()
            .put("tasks", items(tasks)).put("goals", items(goals))
            .put("habits", JSONArray(habits.map {
                JSONObject().put("id", it.id).put("title", it.title).put("start", it.start.toString())
                    .put("end", it.end.toString()).put("done", JSONArray(it.doneDays.map(LocalDate::toString)))
            }))
            .put("updatedAt", updatedAt)
        return json.toString()
    }

    companion object {
        private fun file(c: Context) = AtomicFile(File(c.filesDir, "planner.json"))

        fun load(c: Context): Planner = try {
            fromJson(String(file(c).readFully()))
        } catch (e: java.io.FileNotFoundException) {
            Planner(mutableListOf(), mutableListOf(), mutableListOf())
        }

        fun fromJson(text: String): Planner {
            val json = JSONObject(text)
            fun items(key: String) = json.optJSONArray(key)?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }
                    .map { Item(it.getLong("id"), it.getString("title"), it.getString("day"), it.getBoolean("done")) }
            }.orEmpty().toMutableList()
            val habits = json.optJSONArray("habits")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { h ->
                    val done = h.getJSONArray("done")
                    Habit(h.getLong("id"), h.getString("title"), LocalDate.parse(h.getString("start")),
                        LocalDate.parse(h.getString("end")), (0 until done.length()).map { LocalDate.parse(done.getString(it)) }.toMutableSet())
                }
            }.orEmpty().toMutableList()
            return Planner(items("tasks"), items("goals"), habits, json.optLong("updatedAt"))
        }
    }
}
