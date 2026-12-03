package com.example.dreamdiary.data

data class Profile(
    val name: String,
    val birthDate: String // yyyy-MM-dd
) {
    val zodiac: ZodiacSign get() = ZodiacSign.fromIso(birthDate)
}

data class Dream(
    val id: Long,
    val title: String,
    val description: String,
    val dreamDate: String, // yyyy-MM-dd
    val createdAt: Long,   // millis для времени записи
    val mood: Mood?,
    val tags: List<String>
) {
    // Поиск по названию, описанию и тегам
    fun matches(query: String): Boolean {
        val q = query.trim().removePrefix("#")
        if (q.isEmpty()) return true
        return title.contains(q, ignoreCase = true) ||
                description.contains(q, ignoreCase = true) ||
                tags.any { it.contains(q, ignoreCase = true) }
    }
}

// Для статистики
data class MoodCount(val mood: Mood, val count: Int)

data class TagCount(val tag: String, val count: Int)