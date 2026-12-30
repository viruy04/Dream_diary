package com.example.dreamdiary.data

data class Profile(
    val name: String,
    val birthDate: String
) {
    val zodiac: ZodiacSign get() = ZodiacSign.fromIso(birthDate)
}

data class Dream(
    val id: Long,
    val title: String,
    val description: String,
    val dreamDate: String,
    val createdAt: Long,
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
