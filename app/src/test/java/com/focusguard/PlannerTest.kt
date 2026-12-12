package com.focusguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerTest {
    private val d = LocalDate.of(2026, 12, 12)
    private fun habit(vararg doneOffsets: Long) =
        Habit(1, "Gym", d.minusDays(10), d.plusDays(5), doneOffsets.map { d.minusDays(it) }.toMutableSet())

    @Test fun activeOnlyBetweenStartAndEnd() {
        val h = habit()
        assertTrue(h.activeOn(d.minusDays(10))); assertTrue(h.activeOn(d.plusDays(5)))
        assertFalse(h.activeOn(d.minusDays(11))); assertFalse(h.activeOn(d.plusDays(6)))
        assertEquals(16, h.totalDays)
    }

    @Test fun streakCountsBackFromToday() = assertEquals(3, habit(0, 1, 2, 4).streak(d))

    @Test fun untickedTodayKeepsYesterdaysStreak() = assertEquals(2, habit(1, 2).streak(d))

    @Test fun streakStopsAtStartDate() = assertEquals(11, habit(*(0L..12L).toList().toLongArray()).streak(d))

    @Test fun unfinishedOldTasksCarryOver() {
        val p = Planner(mutableListOf(
            Item(1, "old undone", "2026-12-10"), Item(2, "old done", "2026-12-10", done = true),
            Item(3, "today", "2026-12-12"), Item(4, "tomorrow", "2026-12-13"),
        ), mutableListOf(), mutableListOf())
        assertEquals(listOf("old undone", "today"), p.tasksFor(d).map { it.title })
    }

    @Test fun mergeKeepsBothSidesAndAllTickedDays() {
        val local = Planner(mutableListOf(Item(1, "local task", "2026-12-12")), mutableListOf(),
            mutableListOf(Habit(9, "Gym", d, d.plusDays(5), mutableSetOf(d))), updatedAt = 5)
        val cloud = Planner(mutableListOf(Item(1, "old name", "2026-12-12"), Item(2, "cloud task", "2026-12-11")),
            mutableListOf(Item(3, "goal", "2026-12")),
            mutableListOf(Habit(9, "Gym", d, d.plusDays(5), mutableSetOf(d.minusDays(1)))), updatedAt = 7)
        val m = local.merge(cloud)
        assertEquals(listOf("local task", "cloud task"), m.tasks.map { it.title })
        assertEquals(1, m.goals.size)
        assertEquals(setOf(d, d.minusDays(1)), m.habits.single().doneDays)
        assertEquals(7L, m.updatedAt)
    }
}
