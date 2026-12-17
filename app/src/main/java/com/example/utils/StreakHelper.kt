package com.example.utils

import java.time.LocalDate

/**
 * Pure local logging streak and gentle milestone helper (Phase 25).
 *
 * Privacy & tone guarantees:
 * - Behavioral metadata only — never included in doctor summary or PDF health exports.
 * - 100% local on-device, no analytics or leaderboards.
 * - Milestone messages never mention symptoms or cycle phases (safe for shoulder-surfing).
 * - Never shows negative/guilt messaging when a streak breaks — resets silently.
 */
object StreakHelper {

    const val KEY_LAST_LOG_DATE = "last_log_date"
    const val KEY_LOG_STREAK = "log_streak"
    const val KEY_LONGEST_STREAK = "longest_streak"
    const val KEY_SHOWN_MILESTONES = "shown_milestones"

    val MILESTONES: List<Int> = listOf(3, 7, 14, 30)

    data class StreakUpdateResult(
        val currentStreak: Int,
        val longestStreak: Int,
        val updatedLastLogDate: String
    )

    /**
     * Computes the next streak state when the user saves a log on [today].
     * - Same day log: keeps existing streak (or initializes to 1 if streak was 0).
     * - Yesterday log: increments streak by 1.
     * - Gap > 1 day or first log: resets silently to 1.
     */
    fun computeUpdatedStreak(
        lastLogDateStr: String?,
        currentStreak: Int,
        longestStreak: Int,
        today: LocalDate = LocalDate.now()
    ): StreakUpdateResult {
        val todayStr = today.toString()
        if (lastLogDateStr == todayStr) {
            val safeStreak = if (currentStreak < 1) 1 else currentStreak
            val safeLongest = maxOf(longestStreak, safeStreak)
            return StreakUpdateResult(safeStreak, safeLongest, todayStr)
        }

        val yesterdayStr = today.minusDays(1).toString()
        val nextStreak = if (lastLogDateStr == yesterdayStr && currentStreak >= 1) {
            currentStreak + 1
        } else {
            1
        }
        val nextLongest = maxOf(longestStreak, nextStreak)
        return StreakUpdateResult(nextStreak, nextLongest, todayStr)
    }

    /**
     * Resolves the active streak for display.
     * If the last log was before yesterday, returns 0 silently (broken streak hides badge with no guilt).
     */
    fun resolveActiveStreak(
        lastLogDateStr: String?,
        storedStreak: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (storedStreak <= 0 || lastLogDateStr.isNullOrBlank()) return 0
        val todayStr = today.toString()
        val yesterdayStr = today.minusDays(1).toString()
        return if (lastLogDateStr == todayStr || lastLogDateStr == yesterdayStr) {
            storedStreak
        } else {
            0
        }
    }

    /**
     * Returns the highest milestone (3, 7, 14, 30) reached by [streak] that hasn't been shown yet.
     */
    fun findNextUnshownMilestone(streak: Int, shownMilestones: Set<Int>): Int? {
        if (streak < 3) return null
        return MILESTONES.filter { it <= streak && it !in shownMilestones }.maxOrNull()
    }

    fun milestoneTranslationKey(milestone: Int): String? {
        return when (milestone) {
            3 -> "streak_milestone_3"
            7 -> "streak_milestone_7"
            14 -> "streak_milestone_14"
            30 -> "streak_milestone_30"
            else -> null
        }
    }
}
