package com.example.dreamdiary.data

// Серии дней подряд
object Streaks {

    fun longest(sortedDates: List<String>): Int {
        if (sortedDates.isEmpty()) return 0
        val days = sortedDates.map { DateUtils.epochDay(it) }
        var best = 1
        var run = 1
        for (i in 1 until days.size) {
            run = if (days[i] - days[i - 1] == 1L) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }
}
