package com.example.dreamdiary.data

internal class DreamStatistics(dreams: List<Dream>, weekStart: String, today: String) {
    val total = dreams.size
    val moodCounts = dreams.mapNotNull { it.mood }.groupingBy { it }.eachCount()
    val rated = moodCounts.values.sum()
    val weeklyTotal = dreams.count { it.dreamDate in weekStart..today }
}
