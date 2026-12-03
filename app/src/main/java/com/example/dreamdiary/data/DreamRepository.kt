package com.example.dreamdiary.data

import android.content.ContentValues
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class DreamRepository private constructor(context: Context) {

    private val dbHelper = DBHelper(context.applicationContext)

    // Изменяется бд - обнова экрана
    var version by mutableIntStateOf(0)
        private set

    companion object {
        @Volatile
        private var instance: DreamRepository? = null

        // Репозиторий
        fun get(context: Context): DreamRepository =
            instance ?: synchronized(this) {
                instance ?: DreamRepository(context).also { instance = it }
            }
    }

    // Есть ли профиль
    fun hasProfile(): Boolean = getProfile() != null

    // Получение профиля
    fun getProfile(): Profile? {
        val db = dbHelper.readableDatabase
        return db.query(DBHelper.TABLE_PROFILE, null, null, null, null, null, null).use { c ->
            if (c.moveToFirst()) {
                Profile(
                    name = c.getString(c.getColumnIndexOrThrow(DBHelper.COLUMN_PROFILE_NAME)),
                    birthDate = c.getString(c.getColumnIndexOrThrow(DBHelper.COLUMN_BIRTH_DATE))
                )
            } else {
                null
            }
        }
    }

    // Сохраняем или обновляем профиль (он у нас один на все приложение)
    fun saveProfile(name: String, birthIso: String) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(DBHelper.COLUMN_PROFILE_NAME, name.trim())
            put(DBHelper.COLUMN_BIRTH_DATE, birthIso)
        }
        db.delete(DBHelper.TABLE_PROFILE, null, null)
        db.insert(DBHelper.TABLE_PROFILE, null, cv)
        version++
    }

    // Добавление сна с проверкой достижения
    fun addDream(
        title: String,
        description: String,
        mood: Mood?,
        tags: List<String>
    ) {
        val cv = dreamValues(title, description, mood, tags).apply {
            put(DBHelper.COLUMN_DREAM_DATE, DateUtils.todayIso())
            put(DBHelper.COLUMN_CREATED_AT, System.currentTimeMillis())
        }
        dbHelper.writableDatabase.insert(DBHelper.TABLE_DREAMS, null, cv)

        unlockEarnedAchievements()
        version++
    }

    // Изменение сна
    fun updateDream(
        id: Long,
        title: String,
        description: String,
        mood: Mood?,
        tags: List<String>
    ) {
        dbHelper.writableDatabase.update(
            DBHelper.TABLE_DREAMS,
            dreamValues(title, description, mood, tags),
            "${DBHelper.COLUMN_ID} = ?",
            arrayOf(id.toString())
        )

        unlockEarnedAchievements()
        version++
    }

    // Удаление сна
    fun deleteDream(id: Long) {
        dbHelper.writableDatabase.delete(
            DBHelper.TABLE_DREAMS, "${DBHelper.COLUMN_ID} = ?", arrayOf(id.toString())
        )
        version++
    }

    // Поля сна для вставки и обновления
    private fun dreamValues(
        title: String,
        description: String,
        mood: Mood?,
        tags: List<String>
    ) = ContentValues().apply {
        put(DBHelper.COLUMN_TITLE, title.trim())
        put(DBHelper.COLUMN_DESCRIPTION, description.trim())
        put(DBHelper.COLUMN_MOOD, mood?.code)
        put(DBHelper.COLUMN_TAGS, tags.joinToString(","))
    }

    // Получение сна с фильтрацией по поиску и настроению
    fun getDreams(query: String = "", moods: Set<Mood> = emptySet()): List<Dream> {
        val selection = if (moods.isEmpty()) null
        else "${DBHelper.COLUMN_MOOD} in (${moods.joinToString(",") { "?" }})"
        val args = if (moods.isEmpty()) null else moods.map { it.code }.toTypedArray()
        return loadDreams(selection, args, "${DBHelper.COLUMN_DREAM_DATE} desc, ${DBHelper.COLUMN_CREATED_AT} desc")
            .filter { it.matches(query) }
    }

    // Сны за определенный период для календаря
    fun getDreamsInRange(startIso: String, endIso: String): List<Dream> =
        loadDreams(
            "${DBHelper.COLUMN_DREAM_DATE} between ? and ?",
            arrayOf(startIso, endIso),
            "${DBHelper.COLUMN_CREATED_AT} asc"
        )

    // Сны от старых
    fun getDreamsOldestFirst(): List<Dream> =
        loadDreams(null, null, "${DBHelper.COLUMN_CREATED_AT} asc")

    // Подсчет общего количества снов (для профиля)
    fun getDreamsCount(): Int = getDreamsOldestFirst().size

    // Получение сна
    private fun loadDreams(selection: String?, args: Array<String>?, orderBy: String): List<Dream> {
        val result = mutableListOf<Dream>()
        val db = dbHelper.readableDatabase
        db.query(DBHelper.TABLE_DREAMS, null, selection, args, null, null, orderBy).use { c ->
            val idCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_ID)
            val titleCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_TITLE)
            val descCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_DESCRIPTION)
            val dateCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_DREAM_DATE)
            val createdCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_CREATED_AT)
            val moodCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_MOOD)
            val tagsCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_TAGS)
            while (c.moveToNext()) {
                result += Dream(
                    id = c.getLong(idCol),
                    title = c.getString(titleCol),
                    description = c.getString(descCol),
                    dreamDate = c.getString(dateCol),
                    createdAt = c.getLong(createdCol),
                    mood = Mood.fromCode(c.getString(moodCol)),
                    tags = c.getString(tagsCol).split(",").filter { it.isNotEmpty() }
                )
            }
        }
        return result
    }

    // Созвездия по тегам
    fun getConstellationCount(): Int =
        ConstellationLogic.countGroups(getDreamsOldestFirst().map { it.tags })

    // Открытые достижения
    fun getUnlockedAchievementsCount(): Int {
        val unlocked = loadUnlocked()
        return AchievementType.entries.count { unlocked[it.code] != null }
    }

    // Не выполнил ли юзер условия для новых достижений
    private fun unlockEarnedAchievements() {
        val already = loadUnlocked().keys
        val progress = measureProgress()
        val newly = AchievementType.entries.filter { it.code !in already && it.isEarned(progress) }

        val db = dbHelper.writableDatabase
        newly.forEach { type ->
            val cv = ContentValues().apply {
                put(DBHelper.COLUMN_CODE, type.code)
                put(DBHelper.COLUMN_UNLOCKED_AT, DateUtils.todayIso())
            }
            db.insert(DBHelper.TABLE_ACHIEVEMENTS, null, cv)
        }
    }

    // Загружаем уже открытые ачивки из базы
    private fun loadUnlocked(): Map<String, String> {
        val map = HashMap<String, String>()
        val db = dbHelper.readableDatabase
        db.query(DBHelper.TABLE_ACHIEVEMENTS, null, null, null, null, null, null).use { c ->
            val codeCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_CODE)
            val dateCol = c.getColumnIndexOrThrow(DBHelper.COLUMN_UNLOCKED_AT)
            while (c.moveToNext()) map[c.getString(codeCol)] = c.getString(dateCol)
        }
        return map
    }

    // Считаем прогресс для ачивок (сколько снов, с настроением, тегами и т.д.)
    private fun measureProgress(): AchievementProgress {
        val dreams = getDreamsOldestFirst()
        return AchievementProgress(
            dreams = dreams.size,
            dreamsWithMood = dreams.count { it.mood != null },
            dreamsWithTags = dreams.count { it.tags.isNotEmpty() },
            maxTagUses = dreams.flatMap { it.tags }.groupingBy { it }.eachCount().values.maxOrNull() ?: 0,
            longestStreak = Streaks.longest(sortedDates(dreams))
        )
    }

    // Уникальные даты по возрастанию (чтобы стрики считать)
    private fun sortedDates(dreams: List<Dream>): List<String> =
        dreams.map { it.dreamDate }.distinct().sorted()
}