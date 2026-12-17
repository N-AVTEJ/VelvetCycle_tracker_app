package com.example

import com.example.constants.Translations
import com.example.utils.InsightsEngine
import com.example.utils.StreakHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakHelperUnitTest {

    @Test
    fun computeUpdatedStreak_incrementsConsecutiveDaysAndResetsSilentlyAfterGap() {
        val day1 = LocalDate.of(2026, 12, 1)
        val day2 = LocalDate.of(2026, 12, 2)
        val day3 = LocalDate.of(2026, 12, 3)
        val day6 = LocalDate.of(2026, 12, 6)

        // First log sets streak = 1
        val r1 = StreakHelper.computeUpdatedStreak(null, 0, 0, day1)
        assertEquals(1, r1.currentStreak)
        assertEquals(1, r1.longestStreak)
        assertEquals("2026-12-01", r1.updatedLastLogDate)

        // Same day re-save keeps streak unchanged
        val r1Same = StreakHelper.computeUpdatedStreak(r1.updatedLastLogDate, r1.currentStreak, r1.longestStreak, day1)
        assertEquals(1, r1Same.currentStreak)
        assertEquals(1, r1Same.longestStreak)

        // Next day increments
        val r2 = StreakHelper.computeUpdatedStreak(r1.updatedLastLogDate, r1.currentStreak, r1.longestStreak, day2)
        assertEquals(2, r2.currentStreak)
        assertEquals(2, r2.longestStreak)

        val r3 = StreakHelper.computeUpdatedStreak(r2.updatedLastLogDate, r2.currentStreak, r2.longestStreak, day3)
        assertEquals(3, r3.currentStreak)
        assertEquals(3, r3.longestStreak)

        // Gap > 1 day silently resets current streak to 1 while preserving longest streak
        val r6 = StreakHelper.computeUpdatedStreak(r3.updatedLastLogDate, r3.currentStreak, r3.longestStreak, day6)
        assertEquals(1, r6.currentStreak)
        assertEquals(3, r6.longestStreak)
    }

    @Test
    fun resolveActiveStreak_keepsTodayOrYesterdayAndSilentlyZeroesOlder() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(5, StreakHelper.resolveActiveStreak("2026-12-10", 5, today))
        assertEquals(5, StreakHelper.resolveActiveStreak("2026-12-09", 5, today))
        assertEquals(0, StreakHelper.resolveActiveStreak("2026-12-08", 5, today))
        assertEquals(0, StreakHelper.resolveActiveStreak(null, 5, today))
    }

    @Test
    fun findNextUnshownMilestone_supportsAllMilestonesWithoutRepeating() {
        assertNull(StreakHelper.findNextUnshownMilestone(2, emptySet()))
        assertEquals(3, StreakHelper.findNextUnshownMilestone(3, emptySet()))
        assertNull(StreakHelper.findNextUnshownMilestone(3, setOf(3)))

        assertEquals(7, StreakHelper.findNextUnshownMilestone(7, setOf(3)))
        assertEquals(14, StreakHelper.findNextUnshownMilestone(14, setOf(3, 7)))
        assertEquals(30, StreakHelper.findNextUnshownMilestone(30, setOf(3, 7, 14)))
        assertNull(StreakHelper.findNextUnshownMilestone(35, setOf(3, 7, 14, 30)))
    }

    @Test
    fun milestoneMessages_matchExactCopyAndContainNoCycleOrSymptomReferences() {
        assertEquals("Nice! 3 days logged in a row 🌸", Translations.t("streak_milestone_3", "English"))
        assertEquals("A full week of logging! Your insights are getting sharper 💕", Translations.t("streak_milestone_7", "English"))
        assertEquals("2 weeks strong! You're building a great health habit 🌿", Translations.t("streak_milestone_14", "English"))
        assertEquals("A full month! You really know your body now ✨", Translations.t("streak_milestone_30", "English"))

        val forbiddenPrivacyTerms = listOf("period", "cramps", "bleeding", "menstruation", "ovulation", "luteal", "follicular", "pms")
        for (milestone in StreakHelper.MILESTONES) {
            val key = StreakHelper.milestoneTranslationKey(milestone)!!
            val msg = Translations.t(key, "English").lowercase()
            for (term in forbiddenPrivacyTerms) {
                assertFalse("Milestone $milestone must not mention '$term'", msg.contains(term))
            }
        }
    }

    @Test
    fun streakStrings_localizedInHindiAndTelugu() {
        val keys = listOf(
            "streak_badge_label",
            "streak_milestone_3",
            "streak_milestone_7",
            "streak_milestone_14",
            "streak_milestone_30",
            "settings_about_streak"
        )
        for (lang in listOf("हिंदी", "తెలుగు")) {
            for (key in keys) {
                val translated = Translations.t(key, lang)
                assertTrue("$key should not be blank in $lang", translated.isNotBlank())
                assertFalse("$key should not return raw key in $lang", translated == key)
            }
        }
    }

    @Test
    fun doctorSummaryExport_neverIncludesStreakMetadata() {
        val summary = InsightsEngine.buildDoctorSummaryText(
            avgCycleLength = 28,
            avgPeriodDuration = 5,
            topSymptoms = listOf("Cramps" to 3),
            lastThreePeriodDates = listOf(LocalDate.of(2026, 11, 20))
        )
        assertFalse(summary.contains("streak", ignoreCase = true))
        assertFalse(summary.contains("log_streak", ignoreCase = true))
        assertFalse(summary.contains("longest_streak", ignoreCase = true))
    }
}
