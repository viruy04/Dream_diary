package com.example.dreamdiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DreamStatisticsTest {
    private fun dream(mood: Mood?, date: String = "2027-01-03") =
        Dream(1L, "Сон", "", date, 0L, mood, emptyList())

    private fun statistics(dreams: List<Dream>) =
        DreamStatistics(dreams, "2026-12-28", "2027-01-03")

    @Test
    fun emptyDiaryHasZeroTotals() {
        val stats = statistics(emptyList())
        assertEquals(0, stats.total)
        assertEquals(0, stats.weeklyTotal)
        assertTrue(stats.moodCounts.isEmpty())
    }

    @Test
    fun unratedDreamsCountOnlyTowardsTotals() {
        val stats = statistics(listOf(dream(null)))
        assertEquals(1, stats.total)
        assertEquals(1, stats.weeklyTotal)
        assertEquals(0, stats.rated)
        assertTrue(stats.moodCounts.isEmpty())
    }

    @Test
    fun weekIncludesBothBoundariesAndAllEntriesOnSameDay() {
        val stats = statistics(listOf(
            dream(Mood.JOY, "2026-12-27"),
            dream(Mood.CALM, "2026-12-28"),
            dream(Mood.JOY),
            dream(Mood.CALM),
            dream(Mood.JOY, "2027-01-04")
        ))
        assertEquals(5, stats.total)
        assertEquals(3, stats.weeklyTotal)
        assertEquals(3, stats.moodCounts[Mood.JOY])
    }

    @Test
    fun allMoodsAreIncluded() {
        val stats = statistics(Mood.entries.map { dream(it) } + dream(null))
        assertEquals(Mood.entries.size, stats.rated)
        assertEquals(Mood.entries.associateWith { 1 }, stats.moodCounts)
    }
}
