package com.example

import com.example.constants.Translations
import com.example.utils.CycleHistoryHelper
import com.example.utils.LogData
import com.example.utils.PastCycleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CycleHistoryUnitTest {

    @Test
    fun `logging a new period start builds completed previous cycle and updates history`() {
        val prevStart = LocalDate.of(2026, 7, 4)
        val newStart = LocalDate.of(2026, 8, 1) // 28 days later

        val completed = CycleHistoryHelper.buildCompletedCycle(
            previousStart = prevStart,
            nextStart = newStart,
            defaultPeriodDuration = 5
        )
        assertNotNull(completed)
        completed!!
        assertEquals(prevStart, completed.startDate)
        assertEquals(LocalDate.of(2026, 7, 8), completed.endDate)
        assertEquals(5, completed.periodDurationDays)
        assertEquals(28, completed.cycleLengthDays)

        val formatted = CycleHistoryHelper.formatCycleRowTitle(1, completed, "English")
        assertEquals("Cycle 1: Jul 4 – Jul 8 (5 days) [28 day cycle]", formatted)
    }

    @Test
    fun `cycle history caps strictly at maximum 12 past cycles newest first`() {
        var history = emptyList<PastCycleEntry>()
        val base = LocalDate.of(2025, 1, 1)

        // Add 15 completed cycles
        for (i in 0 until 15) {
            val start = base.plusDays((i * 28).toLong())
            val next = start.plusDays(28)
            val entry = CycleHistoryHelper.buildCompletedCycle(start, next, 5)!!
            history = CycleHistoryHelper.upsertCompletedCycle(history, entry)
        }

        assertEquals(12, history.size)
        // Most recent completed cycle is first
        assertEquals(base.plusDays(14L * 28L), history.first().startDate)
    }

    @Test
    fun `serialize and deserialize cycle_history roundtrip preserves fields`() {
        val entries = listOf(
            PastCycleEntry(
                startDate = LocalDate.of(2026, 7, 4),
                endDate = LocalDate.of(2026, 7, 8),
                periodDurationDays = 5,
                cycleLengthDays = 28
            ),
            PastCycleEntry(
                startDate = LocalDate.of(2026, 6, 6),
                endDate = LocalDate.of(2026, 6, 10),
                periodDurationDays = 5,
                cycleLengthDays = 28
            )
        )

        val json = CycleHistoryHelper.serializeHistory(entries)
        val restored = CycleHistoryHelper.deserializeHistory(json)
        assertEquals(entries, restored)
    }

    @Test
    fun `auto period start detection requires period flow at least 14 days after lastPeriodStart`() {
        val lastStart = LocalDate.of(2026, 7, 1)
        val today = LocalDate.of(2026, 7, 30)

        // Day 3 of current period -> should NOT trigger a new cycle
        assertFalse(
            CycleHistoryHelper.shouldAutoRecordNewPeriodStart(
                lastPeriodStart = lastStart,
                logDate = LocalDate.of(2026, 7, 3),
                flow = "Heavy",
                today = today
            )
        )

        // Day 29 with non-period flow -> should NOT trigger a new cycle
        assertFalse(
            CycleHistoryHelper.shouldAutoRecordNewPeriodStart(
                lastPeriodStart = lastStart,
                logDate = LocalDate.of(2026, 7, 29),
                flow = "None",
                today = today
            )
        )

        // Day 29 with Medium flow -> triggers new cycle
        assertTrue(
            CycleHistoryHelper.shouldAutoRecordNewPeriodStart(
                lastPeriodStart = lastStart,
                logDate = LocalDate.of(2026, 7, 29),
                flow = "Medium",
                today = today
            )
        )
    }

    @Test
    fun `summarizeLogsForCycle aggregates symptoms moods and filters to cycle window`() {
        val cycle = PastCycleEntry(
            startDate = LocalDate.of(2026, 7, 4),
            endDate = LocalDate.of(2026, 7, 8),
            periodDurationDays = 5,
            cycleLengthDays = 28
        )

        val logs = mapOf(
            "2026-07-04" to LogData(mood = "😔", flow = "Heavy", symptoms = listOf("Cramps", "Fatigue"), notes = "Day 1"),
            "2026-07-05" to LogData(mood = "😔", flow = "Medium", symptoms = listOf("Cramps"), notes = "Day 2"),
            "2026-07-18" to LogData(mood = "🙂", flow = "None", symptoms = listOf("Bloating"), notes = "Mid cycle"),
            // Outside cycle (belongs to next cycle starting Aug 1)
            "2026-08-01" to LogData(mood = "😄", flow = "Heavy", symptoms = listOf("Headache"), notes = "Next cycle")
        )

        val summary = CycleHistoryHelper.summarizeLogsForCycle(cycle, logs)
        assertEquals(3, summary.logsInCycle.size)
        assertEquals("Cramps" to 2, summary.symptomCounts.first())
        assertEquals("😔" to 2, summary.moodCounts.first())
        assertFalse(summary.symptomCounts.any { it.first == "Headache" })
    }

    @Test
    fun `resolvePastCyclesForDisplay returns empty when no cycles completed yet`() {
        val resolved = CycleHistoryHelper.resolvePastCyclesForDisplay(
            storedHistory = emptyList(),
            lastPeriodStart = LocalDate.of(2026, 7, 20),
            defaultPeriodDuration = 5,
            allLogs = emptyMap()
        )
        assertTrue(resolved.isEmpty())
    }

    @Test
    fun `past cycle translations exist across all supported languages`() {
        for (lang in Translations.languages) {
            val header = Translations.t("past_cycles_header", lang)
            val empty = Translations.t("past_cycles_empty", lang)
            assertTrue(header.isNotBlank() && header != "past_cycles_header")
            assertTrue(empty.isNotBlank() && empty != "past_cycles_empty")
        }
        assertEquals(
            "Complete your first cycle to see history here",
            Translations.t("past_cycles_empty", "English")
        )
    }
}
