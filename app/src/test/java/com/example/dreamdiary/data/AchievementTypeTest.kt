package com.example.dreamdiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTypeTest {
    @Test
    fun emptyTableLeavesAllAchievementsLocked() {
        assertTrue(AchievementType.unlockedFrom(emptyMap()).isEmpty())
    }

    @Test
    fun savedDatesMatchTheirCodesAndUnknownCodesDoNotIncreaseCount() {
        val saved = mapOf(
            "moon_archive" to "2026-12-30",
            "unknown" to "2026-12-29",
            "first_sparkle" to "2026-12-21"
        )
        assertEquals(
            mapOf(
                AchievementType.FIRST_SPARKLE to "2026-12-21",
                AchievementType.MOON_ARCHIVE to "2026-12-30"
            ),
            AchievementType.unlockedFrom(saved)
        )
    }

    @Test
    fun everyAchievementHasItsOwnDatabaseCode() {
        val saved = AchievementType.entries.associate { it.code to "2026-12-30" }
        assertEquals(8, saved.size)
        assertEquals(AchievementType.entries.toSet(), AchievementType.unlockedFrom(saved).keys)
    }
}
