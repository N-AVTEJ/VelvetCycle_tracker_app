package com.example

import androidx.compose.ui.graphics.Color
import com.example.constants.Translations
import com.example.ui.theme.PrimaryPink
import com.example.ui.theme.SecondaryPink
import com.example.utils.PastCycleEntry
import com.example.utils.TrendChartHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrendChartUnitTest {

    @Test
    fun `six month cycle length trend builds 6 bars chronologically with exact average and ticks`() {
        val lengths = listOf(28, 27, 29, 28, 30, 28)
        val base = LocalDate.of(2026, 2, 1)
        val cycles = lengths.mapIndexed { idx, len ->
            val start = base.plusMonths(idx.toLong())
            PastCycleEntry(
                startDate = start,
                endDate = start.plusDays(4),
                periodDurationDays = 5,
                cycleLengthDays = len
            )
        }

        val series = TrendChartHelper.buildCycleLengthTrend(
            pastCycles = cycles.reversed(), // unsorted input
            fallbackStartDate = LocalDate.of(2026, 8, 1),
            fallbackCycleLength = 28,
            language = "English"
        )

        assertEquals(6, series.points.size)
        assertFalse(series.isPartial)
        assertEquals(lengths, series.points.map { it.value })
        assertEquals(listOf("Feb", "Mar", "Apr", "May", "Jun", "Jul"), series.points.map { it.monthLabel })
        assertEquals(listOf(35, 30, 25, 20), series.axisTicks)
        assertEquals(28, series.averageRounded)
    }

    @Test
    fun `bar height normalizes cleanly to max 120dp matching y axis ticks`() {
        assertEquals(120f, TrendChartHelper.normalizeHeightDp(35, 15, 35), 0.01f)
        assertEquals(90f, TrendChartHelper.normalizeHeightDp(30, 15, 35), 0.01f)
        assertEquals(60f, TrendChartHelper.normalizeHeightDp(25, 15, 35), 0.01f)
        assertEquals(30f, TrendChartHelper.normalizeHeightDp(20, 15, 35), 0.01f)
    }

    @Test
    fun `fewer than 6 cycles returns partial trend with available data`() {
        val cycles = listOf(
            PastCycleEntry(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5), 5, 28),
            PastCycleEntry(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), 4, 30)
        )

        val cycleSeries = TrendChartHelper.buildCycleLengthTrend(
            pastCycles = cycles,
            fallbackStartDate = LocalDate.of(2026, 7, 1),
            fallbackCycleLength = 28,
            language = "English"
        )
        assertTrue(cycleSeries.isPartial)
        assertEquals(2, cycleSeries.points.size)
        assertEquals(29, cycleSeries.averageRounded)

        val periodSeries = TrendChartHelper.buildPeriodDurationTrend(
            pastCycles = cycles,
            fallbackStartDate = LocalDate.of(2026, 7, 1),
            fallbackPeriodDuration = 5,
            language = "English"
        )
        assertTrue(periodSeries.isPartial)
        assertEquals(listOf(5, 4), periodSeries.points.map { it.value })
        assertEquals(listOf(8, 6, 4, 2), periodSeries.axisTicks)
    }

    @Test
    fun `zero completed cycles still provides non-gated baseline trend bar`() {
        val series = TrendChartHelper.buildCycleLengthTrend(
            pastCycles = emptyList(),
            fallbackStartDate = LocalDate.of(2026, 7, 1),
            fallbackCycleLength = 28,
            language = "English"
        )
        assertTrue(series.isPartial)
        assertEquals(1, series.points.size)
        assertEquals(28, series.points.first().value)
        assertEquals("Jul", series.points.first().monthLabel)
    }

    @Test
    fun `bar colors match exact hex colors specified`() {
        assertEquals(Color(0xFFD4537E), PrimaryPink)
        assertEquals(Color(0xFFF4C0D1), SecondaryPink)
    }

    @Test
    fun `trend chart strings resolve in all supported languages`() {
        for (lang in Translations.languages) {
            val cTitle = Translations.t("trend_cycle_length_title", lang)
            val pTitle = Translations.t("trend_period_duration_title", lang)
            val avgText = Translations.t("trend_average_days", lang, 28)
            val moreText = Translations.t("trend_log_more_cycles", lang)
            assertTrue(cTitle.isNotBlank() && cTitle != "trend_cycle_length_title")
            assertTrue(pTitle.isNotBlank() && pTitle != "trend_period_duration_title")
            assertTrue(avgText.contains("28"))
            assertTrue(moreText.isNotBlank() && moreText != "trend_log_more_cycles")
        }
        assertEquals("Your cycle length over 6 months", Translations.t("trend_cycle_length_title", "English"))
        assertEquals("Average: 28 days", Translations.t("trend_average_days", "English", 28))
        assertEquals("Log more cycles to see full trend", Translations.t("trend_log_more_cycles", "English"))
    }
}
