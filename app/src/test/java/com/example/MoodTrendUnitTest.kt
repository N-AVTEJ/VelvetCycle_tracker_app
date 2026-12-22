package com.example

import com.example.constants.Translations
import com.example.utils.InsightsEngine
import com.example.utils.LogData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoodTrendUnitTest {

    @Test
    fun `fewer than 10 logs sets hasMinimumLogs false and emits no insight keys`() {
        val lastPeriodStart = LocalDate.of(2026, 7, 1)
        val logs = (0 until 9).associate { offset ->
            lastPeriodStart.plusDays(offset.toLong()).toString() to LogData(
                mood = "😔",
                flow = if (offset < 5) "Medium" else "None",
                symptoms = emptyList(),
                notes = ""
            )
        }

        val result = InsightsEngine.getMoodTrend(
            allLogsByDate = logs,
            lastPeriodStart = lastPeriodStart,
            cycleLength = 28,
            periodDuration = 5
        )

        assertEquals(9, result.totalLogCount)
        assertFalse(result.hasMinimumLogs)
        assertTrue(result.insightKeys.isEmpty())
    }

    @Test
    fun `ten or more logs computes per-phase mood averages and triggers both static insights`() {
        val lastPeriodStart = LocalDate.of(2026, 7, 1)
        // Cycle 28 days, period 5 days:
        // Days 1..5 (offsets 0..4): menstruation -> 😔 (1.0)
        // Days 6..13 (offsets 5..12): follicular -> 🙂 (3.0)
        // Day 14 (offset 13): ovulation -> 😄 (4.0)
        // Days 15..28 (offsets 14..27): luteal -> 😐 (2.0)
        val logs = linkedMapOf<String, LogData>()
        for (offset in 0..3) {
            logs[lastPeriodStart.plusDays(offset.toLong()).toString()] = LogData("😔", "Medium", emptyList(), "")
        }
        for (offset in 6..9) {
            logs[lastPeriodStart.plusDays(offset.toLong()).toString()] = LogData("🙂", "None", emptyList(), "")
        }
        logs[lastPeriodStart.plusDays(13).toString()] = LogData("😄", "None", emptyList(), "")
        for (offset in 16..18) {
            logs[lastPeriodStart.plusDays(offset.toLong()).toString()] = LogData("😐", "None", emptyList(), "")
        }

        val result = InsightsEngine.getMoodTrend(
            allLogsByDate = logs,
            lastPeriodStart = lastPeriodStart,
            cycleLength = 28,
            periodDuration = 5
        )

        assertEquals(12, result.totalLogCount)
        assertTrue(result.hasMinimumLogs)
        assertEquals(listOf("menstruation", "follicular", "ovulation", "luteal"), result.phases.map { it.phase })

        val mens = result.phases[0]
        val foll = result.phases[1]
        val ovul = result.phases[2]
        val luteal = result.phases[3]

        assertEquals(1.0, mens.averageScore!!, 0.01)
        assertEquals("😔", mens.closestEmoji)

        assertEquals(3.0, foll.averageScore!!, 0.01)
        assertEquals("🙂", foll.closestEmoji)

        assertEquals(4.0, ovul.averageScore!!, 0.01)
        assertEquals("😄", ovul.closestEmoji)

        assertEquals(2.0, luteal.averageScore!!, 0.01)
        assertEquals("😐", luteal.closestEmoji)

        // Ovulation (4.0) - Luteal (2.0) = 2.0 > 1.0 -> triggers ovulation higher insight
        // Menstruation (1.0) < 2.0 -> triggers menstruation dip insight
        assertTrue(result.insightKeys.contains("mood_insight_ovulation_higher"))
        assertTrue(result.insightKeys.contains("mood_insight_menstruation_dip"))
    }

    @Test
    fun `ovulation minus luteal exactly 1_0 does not trigger significantly better insight`() {
        val lastPeriodStart = LocalDate.of(2026, 7, 1)
        val logs = linkedMapOf<String, LogData>()
        // 5 menstruation logs at 😐 (2.0 -> not < 2.0)
        for (offset in 0..4) {
            logs[lastPeriodStart.plusDays(offset.toLong()).toString()] = LogData("😐", "Medium", emptyList(), "")
        }
        // 1 ovulation log at 😄 (4.0)
        logs[lastPeriodStart.plusDays(13).toString()] = LogData("😄", "None", emptyList(), "")
        // 4 luteal logs at 🙂 (3.0) => diff = 4.0 - 3.0 = 1.0 (not > 1.0)
        for (offset in 15..18) {
            logs[lastPeriodStart.plusDays(offset.toLong()).toString()] = LogData("🙂", "None", emptyList(), "")
        }

        val result = InsightsEngine.getMoodTrend(
            allLogsByDate = logs,
            lastPeriodStart = lastPeriodStart,
            cycleLength = 28,
            periodDuration = 5
        )

        assertTrue(result.hasMinimumLogs)
        assertFalse(result.insightKeys.contains("mood_insight_ovulation_higher"))
        assertFalse(result.insightKeys.contains("mood_insight_menstruation_dip"))
    }

    @Test
    fun `mood pattern strings resolve across all supported languages`() {
        val keys = listOf(
            "mood_pattern_title",
            "mood_pattern_subtitle",
            "mood_pattern_need_more_logs",
            "mood_insight_ovulation_higher",
            "mood_insight_menstruation_dip"
        )
        for (lang in Translations.languages) {
            for (key in keys) {
                val value = Translations.t(key, lang)
                assertTrue("Missing $key for $lang", value.isNotBlank() && value != key)
            }
        }
        assertEquals("Your mood by cycle phase", Translations.t("mood_pattern_title", "English"))
        assertEquals("Based on your logged data", Translations.t("mood_pattern_subtitle", "English"))
        assertEquals(
            "Log daily for 2 weeks to unlock mood insights",
            Translations.t("mood_pattern_need_more_logs", "English")
        )
        assertEquals(
            "You tend to feel significantly better around ovulation. Common pattern.",
            Translations.t("mood_insight_ovulation_higher", "English")
        )
        assertEquals(
            "Your mood dips during period days. Rest and iron-rich food can help.",
            Translations.t("mood_insight_menstruation_dip", "English")
        )
    }
}
